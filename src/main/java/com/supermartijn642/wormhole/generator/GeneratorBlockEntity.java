package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.portal.IPortalGroupEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.block.BlockState;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.ItemHandlerHelper;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Created 12/18/2020 by SuperMartijn642
 */
public abstract class GeneratorBlockEntity extends BaseBlockEntity implements TickableBlockEntity, IEnergyStorage {

    private static final int BLOCKS_PER_TICK = 5;
    /**
     * Ticks before a full generator turns off, so it doesn't flicker when something slowly takes energy from it
     */
    private static final int TURN_OFF_DELAY = 60;
    /**
     * Least number of ticks between sending the energy and burn time to clients
     */
    private static final int SYNC_DELAY = 5;

    private final IItemHandlerModifiable itemHandler = new IItemHandlerModifiable() {
        @Override
        public int getSlots(){
            return 1;
        }

        @Override
        public @Nonnull ItemStack getStackInSlot(int slot){
            return GeneratorBlockEntity.this.getStack();
        }

        @Override
        public void setStackInSlot(int slot, @Nonnull ItemStack stack){
            GeneratorBlockEntity.this.setStack(stack.copy());
        }

        @Override
        public int getSlotLimit(int slot){
            ItemStack stack = GeneratorBlockEntity.this.getStack();
            return stack.isEmpty() ? 64 : stack.getMaxStackSize();
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack){
            return !stack.isEmpty() && GeneratorBlockEntity.this.isItemValid(stack);
        }

        @Override
        public @Nonnull ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate){
            ItemStack current = GeneratorBlockEntity.this.getStack();
            if((!current.isEmpty() && !isSameItemSameTags(current, stack)) || !this.isItemValid(slot, stack))
                return stack;

            int inserted = Math.min(stack.getCount(), stack.getMaxStackSize() - current.getCount());
            if(inserted <= 0)
                return stack;
            if(!simulate)
                GeneratorBlockEntity.this.setStack(ItemHandlerHelper.copyStackWithSize(stack, current.getCount() + inserted));
            return inserted == stack.getCount() ? ItemStack.EMPTY : ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - inserted);
        }

        @Override
        public @Nonnull ItemStack extractItem(int slot, int amount, boolean simulate){
            ItemStack current = GeneratorBlockEntity.this.getStack();
            if(amount <= 0 || current.isEmpty() || GeneratorBlockEntity.this.isItemValid(current))
                return ItemStack.EMPTY;

            int extracted = Math.min(amount, current.getCount());
            ItemStack result = ItemHandlerHelper.copyStackWithSize(current, extracted);
            if(!simulate)
                GeneratorBlockEntity.this.setStack(extracted == current.getCount() ? ItemStack.EMPTY : ItemHandlerHelper.copyStackWithSize(current, current.getCount() - extracted));
            return result;
        }
    };
    private int burnTime = 0, totalBurnTime = 0;
    private int idleTicks = 0;
    private ItemStack stack = ItemStack.EMPTY;
    /**
     * Burn time of a single item in the slot and the item it was determined for
     */
    private int burnTimePerItem = 0;
    private ItemStack burnTimeStack = ItemStack.EMPTY;

    protected int energy;
    protected final int energyCapacity;
    private final int energyRange;
    private final int energyTransferLimit;
    private final LazyOptional<IEnergyStorage> energyCapability = LazyOptional.of(() -> this);
    private final LazyOptional<IItemHandler> itemCapability = LazyOptional.of(() -> this.itemHandler);

    private final Set<BlockPos> portalBlocks = new LinkedHashSet<>();
    private final HashMap<BlockPos,Direction> energyBlocks = new HashMap<>();

    private int searchX, searchY, searchZ;
    private int syncDelay = 0;
    private boolean needsSync = false;

    public GeneratorBlockEntity(BaseBlockEntityType<?> blockEntityType, int energyCapacity, int energyRange, int energyTransferLimit){
        super(blockEntityType);
        this.energyCapacity = energyCapacity;
        this.energyRange = energyRange;
        this.energyTransferLimit = energyTransferLimit;
        this.searchX = this.searchY = this.searchZ = -energyRange;
    }

    @Override
    public void update(){
        if(this.level.isClientSide)
            return;
        this.findBlocksToCharge();
        this.transferEnergy();
        this.burnFuel();
        if(this.syncDelay > 0)
            this.syncDelay--;
        else if(this.needsSync){
            this.needsSync = false;
            this.syncDelay = SYNC_DELAY - 1;
            this.dataChanged();
        }
    }

    /**
     * Should be called when the energy or burn time changed. These change nearly every tick, so they aren't sent to clients right away.
     */
    private void energyChanged(){
        this.needsSync = true;
        this.setChanged();
    }

    private void findBlocksToCharge(){
        for(int i = 0; i < BLOCKS_PER_TICK; i++){
            BlockPos pos = this.worldPosition.offset(this.searchX, this.searchY, this.searchZ);

            if(!pos.equals(this.worldPosition)){
                TileEntity entity = this.level.getBlockEntity(pos);
                if(entity instanceof IPortalGroupEntity && ((IPortalGroupEntity)entity).hasGroup()){
                    if(!this.portalBlocks.contains(pos) || this.energyBlocks.containsKey(pos)){
                        this.portalBlocks.add(pos);
                        this.energyBlocks.remove(pos);
                        this.dataChanged();
                    }
                }else{
                    // Other generators never accept energy
                    Direction inputSide = entity == null || entity instanceof GeneratorBlockEntity ? null : this.findInputSide(pos, entity);
                    if(inputSide != null && this.energyBlocks.get(pos) != inputSide){
                        this.energyBlocks.put(pos, inputSide);
                        this.dataChanged();
                    }else if(inputSide == null && this.energyBlocks.containsKey(pos)){
                        this.energyBlocks.remove(pos);
                        this.dataChanged();
                    }
                    if(this.portalBlocks.contains(pos)){
                        this.portalBlocks.remove(pos);
                        this.dataChanged();
                    }
                }
            }

            this.searchX++;
            if(this.searchX > this.energyRange){
                this.searchX = -this.energyRange;
                this.searchZ++;
                if(this.searchZ > this.energyRange){
                    this.searchZ = -this.energyRange;
                    this.searchY++;
                    if(this.searchY > this.energyRange)
                        this.searchY = -this.energyRange;
                }
            }
        }
    }

    private void transferEnergy(){
        if(this.energy <= 0)
            return;

        int toTransfer = Math.min(this.energyTransferLimit, this.energy);
        Set<BlockPos> toRemove = new HashSet<>();
        Set<PortalGroup> groups = Collections.newSetFromMap(new IdentityHashMap<>());
        for(BlockPos pos : this.portalBlocks){
            TileEntity entity = this.level.getBlockEntity(pos);
            if(entity instanceof IPortalGroupEntity && ((IPortalGroupEntity)entity).hasGroup()){
                PortalGroup group = ((IPortalGroupEntity)entity).getGroup();
                // Most blocks belong to the same portal
                if(toTransfer == 0 || !groups.add(group) || !group.isLoaded())
                    continue;
                int transferred = group.receiveEnergy(toTransfer, false);
                if(transferred > 0){
                    toTransfer -= transferred;
                    this.energy -= transferred;
                    this.energyChanged();
                    if(this.energy == 0)
                        return;
                }
            }else
                toRemove.add(pos);
        }
        if(!toRemove.isEmpty()){
            this.portalBlocks.removeAll(toRemove);
            toRemove.clear();
            this.dataChanged();
        }
        for(Map.Entry<BlockPos,Direction> entry : this.energyBlocks.entrySet()){
            BlockPos pos = entry.getKey();
            TileEntity entity = this.level.getBlockEntity(pos);
            IEnergyStorage storage = entity == null ? null : entity.getCapability(CapabilityEnergy.ENERGY, entry.getValue()).orElse(null);
            if(storage != null){
                if(toTransfer == 0)
                    continue;
                int transferred = storage.receiveEnergy(toTransfer, false);
                if(transferred > 0){
                    toTransfer -= transferred;
                    this.energy -= transferred;
                    this.energyChanged();
                    if(this.energy == 0)
                        return;
                }
            }else
                toRemove.add(pos);
        }
        if(!toRemove.isEmpty()){
            toRemove.forEach(this.energyBlocks::remove);
            this.dataChanged();
        }
    }

    private void burnFuel(){
        // The client can't determine the burn time itself
        if(!isSameItemSameTags(this.stack, this.burnTimeStack)){
            this.burnTimeStack = this.stack.copy();
            this.burnTimePerItem = this.stack.isEmpty() ? 0 : this.getBurnTime(this.stack);
            this.dataChanged();
        }

        // Wait until there is space for all the energy of a tick, so none of it gets lost
        if(this.isFull()){
            if(this.burnTime == 0 || ++this.idleTicks >= TURN_OFF_DELAY)
                this.setLit(false);
            return;
        }
        this.idleTicks = 0;
        if(this.burnTime > 0){
            this.burnTime--;
            this.energy = Math.min(this.energy + this.getEnergyPerTick(), this.energyCapacity);
            if(this.burnTime == 0){
                this.totalBurnTime = 0;
                this.burnItem();
            }
            this.energyChanged();
        }else
            this.burnItem();
        this.setLit(this.burnTime > 0);
    }

    private void burnItem(){
        int burnTime = this.stack.isEmpty() ? 0 : this.getBurnTime(this.stack);
        if(burnTime > 0){
            this.burnTime = this.totalBurnTime = burnTime;
            if(this.stack.getCount() == 1){
                this.stack = this.stack.getContainerItem();
            }else
                this.stack.shrink(1);
            this.dataChanged();
        }
    }

    private static boolean isSameItemSameTags(ItemStack first, ItemStack second){
        // getItem() returns air for any empty stack
        return first.getItem() == second.getItem() && ItemStack.tagMatches(first, second);
    }

    private void setLit(boolean lit){
        BlockState state = this.getBlockState();
        if(state.getValue(GeneratorBlock.LIT) != lit)
            this.level.setBlockAndUpdate(this.worldPosition, state.setValue(GeneratorBlock.LIT, lit));
    }

    /**
     * @return the number of ticks the given item burns for, only called on the server
     */
    protected abstract int getBurnTime(ItemStack stack);

    /**
     * @return whether the given item can be used as fuel
     */
    public abstract boolean isItemValid(ItemStack stack);

    /**
     * @return the energy generated each tick whilst burning an item
     */
    public abstract int getEnergyPerTick();

    public ItemStack getStack(){
        return this.stack;
    }

    public void setStack(ItemStack stack){
        this.stack = stack;
        this.dataChanged();
    }

    /**
     * @return the part of the current item which is left to burn
     */
    public float getProgress(){
        return this.totalBurnTime == 0 ? 0 : (float)this.burnTime / this.totalBurnTime;
    }

    /**
     * @return the number of ticks left for the item being burned
     */
    public int getRemainingBurnTime(){
        return this.burnTime;
    }

    /**
     * @return the number of ticks left for the item being burned and all items in the slot
     */
    public int getTotalRemainingBurnTime(){
        return this.burnTime + this.stack.getCount() * this.burnTimePerItem;
    }

    /**
     * @return whether there is no space for the energy generated in a tick
     */
    public boolean isFull(){
        return this.energy > Math.max(0, this.energyCapacity - this.getEnergyPerTick());
    }

    /**
     * Finds a side of the given block which accepts energy. If no side currently accepts energy, the side already in use is kept.
     * @return the side to insert energy from, or {@code null} if the block doesn't have an energy storage
     */
    private Direction findInputSide(BlockPos pos, TileEntity entity){
        Direction currentSide = this.energyBlocks.get(pos);
        Direction inputSide = null;
        for(Direction side : Direction.values()){
            IEnergyStorage storage = entity.getCapability(CapabilityEnergy.ENERGY, side).orElse(null);
            if(storage == null || !storage.canReceive())
                continue;
            // Simulated, so nothing is actually inserted
            if(storage.receiveEnergy(this.energyTransferLimit, true) > 0)
                return side;
            if(inputSide == null || side == currentSide)
                inputSide = side;
        }
        return inputSide;
    }

    /**
     * @return the number of blocks in each direction within which the generator charges portals and machines
     */
    public int getEnergyRange(){
        return this.energyRange;
    }

    public Set<BlockPos> getChargingPortalBlocks(){
        return this.portalBlocks;
    }

    public Set<BlockPos> getChargingEnergyBlocks(){
        return this.energyBlocks.keySet();
    }

    @Override
    protected CompoundNBT writeData(){
        CompoundNBT data = new CompoundNBT();
        data.putInt("energy", this.energy);
        BlockPos self = this.worldPosition;
        data.putInt("searchX", this.searchX - self.getX());
        data.putInt("searchY", this.searchY - self.getY());
        data.putInt("searchZ", this.searchZ - self.getZ());
        data.putLongArray("portalBlocks", this.portalBlocks.stream().map(pos -> pos.subtract(self)).map(BlockPos::asLong).collect(Collectors.toList()));
        int[] energyBlocks = new int[this.energyBlocks.size() * 4];
        int index = 0;
        for(Map.Entry<BlockPos,Direction> entry : this.energyBlocks.entrySet()){
            energyBlocks[index++] = entry.getKey().getX() - self.getX();
            energyBlocks[index++] = entry.getKey().getY() - self.getY();
            energyBlocks[index++] = entry.getKey().getZ() - self.getZ();
            energyBlocks[index++] = entry.getValue().get3DDataValue();
        }
        data.putIntArray("energyBlocks", energyBlocks);
        data.putInt("burnTime", this.burnTime);
        data.putInt("totalBurnTime", this.totalBurnTime);
        data.putInt("burnTimePerItem", this.burnTimePerItem);
        if(!this.stack.isEmpty())
            data.put("stack", this.stack.save(new CompoundNBT()));
        return data;
    }

    @Override
    protected CompoundNBT writeItemStackData(){
        CompoundNBT data = super.writeItemStackData();
        data.remove("searchX");
        data.remove("searchY");
        data.remove("searchZ");
        data.remove("portalBlocks");
        data.remove("energyBlocks");
        data.remove("burnTimePerItem");
        // The items get dropped when the generator is removed
        data.remove("stack");
        return data;
    }

    /**
     * Drops the fuel, should be called when the generator gets removed.
     */
    public void onBreak(){
        if(this.level == null || this.stack.isEmpty())
            return;
        ItemStack stack = this.stack;
        this.stack = ItemStack.EMPTY;
        InventoryHelper.dropItemStack(this.level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(), stack);
    }

    @Override
    protected void readData(CompoundNBT tag){
        this.energy = tag.contains("energy") ? tag.getInt("energy") : 0;
        BlockPos self = this.worldPosition;
        this.searchX = tag.contains("searchX") ? Math.min(Math.max(tag.getInt("searchX") + self.getX(), -this.energyRange), this.energyRange) : 0;
        this.searchY = tag.contains("searchY") ? Math.min(Math.max(tag.getInt("searchY") + self.getY(), -this.energyRange), this.energyRange) : 0;
        this.searchZ = tag.contains("searchZ") ? Math.min(Math.max(tag.getInt("searchZ") + self.getZ(), -this.energyRange), this.energyRange) : 0;
        this.portalBlocks.clear();
        if(tag.contains("portalBlocks", Constants.NBT.TAG_LONG_ARRAY))
            Arrays.stream(tag.getLongArray("portalBlocks")).mapToObj(BlockPos::of).map(pos -> pos.offset(self)).forEach(this.portalBlocks::add);
        this.energyBlocks.clear();
        int[] energyBlocks = tag.getIntArray("energyBlocks");
        for(int i = 0; i < energyBlocks.length / 4 * 4; )
            this.energyBlocks.put(
                new BlockPos(energyBlocks[i++] + self.getX(), energyBlocks[i++] + self.getY(), energyBlocks[i++] + self.getZ()),
                Direction.from3DDataValue(energyBlocks[i++])
            );
        this.burnTime = tag.contains("burnTime") ? tag.getInt("burnTime") : 0;
        this.totalBurnTime = tag.contains("totalBurnTime") ? tag.getInt("totalBurnTime") : 0;
        this.burnTimePerItem = tag.contains("burnTimePerItem") ? tag.getInt("burnTimePerItem") : 0;
        this.stack = ItemStack.of(tag.getCompound("stack"));
    }

    @Override
    public @Nonnull <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side){
        if(cap == CapabilityEnergy.ENERGY)
            return this.energyCapability.cast();
        if(cap == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY)
            return this.itemCapability.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps(){
        super.invalidateCaps();
        this.energyCapability.invalidate();
        this.itemCapability.invalidate();
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate){
        return 0;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate){
        int extracted = Math.min(Math.min(this.energy, this.energyTransferLimit), maxExtract);
        if(extracted > 0 && !simulate){
            this.energy -= extracted;
            this.energyChanged();
        }
        return Math.max(extracted, 0);
    }

    @Override
    public int getEnergyStored(){
        return this.energy;
    }

    @Override
    public int getMaxEnergyStored(){
        return this.energyCapacity;
    }

    @Override
    public boolean canExtract(){
        return true;
    }

    @Override
    public boolean canReceive(){
        return false;
    }
}
