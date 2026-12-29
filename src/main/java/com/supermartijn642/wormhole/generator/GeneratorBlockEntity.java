package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.portal.IPortalGroupEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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
        public @NotNull ItemStack getStackInSlot(int slot){
            return GeneratorBlockEntity.this.getStack();
        }

        @Override
        public void setStackInSlot(int slot, @NotNull ItemStack stack){
            GeneratorBlockEntity.this.setStack(stack.copy());
        }

        @Override
        public int getSlotLimit(int slot){
            ItemStack stack = GeneratorBlockEntity.this.getStack();
            return stack.isEmpty() ? 64 : stack.getMaxStackSize();
        }

        @Override
        public boolean isItemValid(int slot, @NotNull ItemStack stack){
            return !stack.isEmpty() && GeneratorBlockEntity.this.isItemValid(stack);
        }

        @Override
        public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate){
            ItemStack current = GeneratorBlockEntity.this.getStack();
            if((!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, stack)) || !this.isItemValid(slot, stack))
                return stack;

            int inserted = Math.min(stack.getCount(), stack.getMaxStackSize() - current.getCount());
            if(inserted <= 0)
                return stack;
            if(!simulate)
                GeneratorBlockEntity.this.setStack(stack.copyWithCount(current.getCount() + inserted));
            return inserted == stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
        }

        @Override
        public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate){
            ItemStack current = GeneratorBlockEntity.this.getStack();
            if(amount <= 0 || current.isEmpty() || GeneratorBlockEntity.this.isItemValid(current))
                return ItemStack.EMPTY;

            int extracted = Math.min(amount, current.getCount());
            ItemStack result = current.copyWithCount(extracted);
            if(!simulate)
                GeneratorBlockEntity.this.setStack(extracted == current.getCount() ? ItemStack.EMPTY : current.copyWithCount(current.getCount() - extracted));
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
    /**
     * The range which was used last, {@code -1} if the blocks and search position haven't been checked against the range yet
     */
    private int lastEnergyRange = -1;
    private final LazyOptional<IEnergyStorage> energyCapability = LazyOptional.of(() -> this);
    private final LazyOptional<IItemHandler> itemCapability = LazyOptional.of(() -> this.itemHandler);

    private final Set<BlockPos> portalBlocks = new LinkedHashSet<>();
    private final HashMap<BlockPos,Direction> energyBlocks = new HashMap<>();

    private int searchX, searchY, searchZ;
    private int syncDelay = 0;
    private boolean needsSync = false;

    public GeneratorBlockEntity(BaseBlockEntityType<?> blockEntityType, BlockPos pos, BlockState state){
        super(blockEntityType, pos, state);
        this.searchX = this.searchY = this.searchZ = -this.getEnergyRange();
    }

    @Override
    public void update(){
        if(this.level.isClientSide())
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
        int range = this.getEnergyRange();
        if(range != this.lastEnergyRange){
            this.lastEnergyRange = range;
            this.limitToRange(range);
        }

        for(int i = 0; i < BLOCKS_PER_TICK; i++){
            BlockPos pos = this.worldPosition.offset(this.searchX, this.searchY, this.searchZ);

            if(!pos.equals(this.worldPosition)){
                BlockEntity entity = this.level.getBlockEntity(pos);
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
            if(this.searchX > range){
                this.searchX = -range;
                this.searchZ++;
                if(this.searchZ > range){
                    this.searchZ = -range;
                    this.searchY++;
                    if(this.searchY > range)
                        this.searchY = -range;
                }
            }
        }
    }

    /**
     * Moves the search position inside the range and removes the blocks which are outside of it.
     */
    private void limitToRange(int range){
        this.searchX = Math.min(Math.max(this.searchX, -range), range);
        this.searchY = Math.min(Math.max(this.searchY, -range), range);
        this.searchZ = Math.min(Math.max(this.searchZ, -range), range);
        boolean removedPortals = this.portalBlocks.removeIf(pos -> !this.isInRange(pos, range));
        boolean removedEnergyBlocks = this.energyBlocks.keySet().removeIf(pos -> !this.isInRange(pos, range));
        if(removedPortals || removedEnergyBlocks)
            this.dataChanged();
    }

    private boolean isInRange(BlockPos pos, int range){
        return Math.abs(pos.getX() - this.worldPosition.getX()) <= range
            && Math.abs(pos.getY() - this.worldPosition.getY()) <= range
            && Math.abs(pos.getZ() - this.worldPosition.getZ()) <= range;
    }

    private void transferEnergy(){
        if(this.energy <= 0)
            return;

        int toTransfer = Math.min(this.getEnergyTransferLimit(), this.energy);
        Set<BlockPos> toRemove = new HashSet<>();
        Set<PortalGroup> groups = Collections.newSetFromMap(new IdentityHashMap<>());
        for(BlockPos pos : this.portalBlocks){
            BlockEntity entity = this.level.getBlockEntity(pos);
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
            BlockEntity entity = this.level.getBlockEntity(pos);
            IEnergyStorage storage = entity == null ? null : entity.getCapability(ForgeCapabilities.ENERGY, entry.getValue()).orElse(null);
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
        boolean burnTimeChanged = this.hasBurnTimeChanged() && !this.stack.isEmpty();
        if(burnTimeChanged || !ItemStack.isSameItemSameComponents(this.stack, this.burnTimeStack)){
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
            this.energy = Math.min(this.energy + this.getEnergyPerTick(), this.getEnergyCapacity());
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
                this.stack = this.stack.getCraftingRemainingItem();
            }else
                this.stack.shrink(1);
            this.dataChanged();
        }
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
     * @return whether the burn time of items changed since the last call, because of a change in the config
     */
    protected boolean hasBurnTimeChanged(){
        return false;
    }

    /**
     * @return whether the given item can be used as fuel
     */
    public abstract boolean isItemValid(ItemStack stack);

    /**
     * @return the energy generated each tick whilst burning an item
     */
    public abstract int getEnergyPerTick();

    /**
     * @return the energy the generator can store, it can have more than this after the capacity was lowered in the config
     */
    public abstract int getEnergyCapacity();

    /**
     * @return the number of blocks in each direction within which the generator charges portals and machines
     */
    public abstract int getEnergyRange();

    private int getEnergyTransferLimit(){
        return this.getEnergyPerTick() * 2;
    }

    /**
     * @return the number of ticks it takes to fill an empty generator
     */
    public static int getFillTime(int capacity, int power){
        return Math.max(1, capacity / power);
    }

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
        return this.energy > Math.max(0, this.getEnergyCapacity() - this.getEnergyPerTick());
    }

    /**
     * Finds a side of the given block which accepts energy. If no side currently accepts energy, the side already in use is kept.
     * @return the side to insert energy from, or {@code null} if the block doesn't have an energy storage
     */
    private Direction findInputSide(BlockPos pos, BlockEntity entity){
        Direction currentSide = this.energyBlocks.get(pos);
        Direction inputSide = null;
        for(Direction side : Direction.values()){
            IEnergyStorage storage = entity.getCapability(ForgeCapabilities.ENERGY, side).orElse(null);
            if(storage == null || !storage.canReceive())
                continue;
            // Simulated, so nothing is actually inserted
            if(storage.receiveEnergy(this.getEnergyTransferLimit(), true) > 0)
                return side;
            if(inputSide == null || side == currentSide)
                inputSide = side;
        }
        return inputSide;
    }

    public Set<BlockPos> getChargingPortalBlocks(){
        return this.portalBlocks;
    }

    public Set<BlockPos> getChargingEnergyBlocks(){
        return this.energyBlocks.keySet();
    }

    @Override
    protected CompoundTag writeData(){
        CompoundTag data = new CompoundTag();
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
            data.put("stack", this.stack.save(this.level.registryAccess()));
        return data;
    }

    @Override
    protected CompoundTag writeItemStackData(){
        CompoundTag data = super.writeItemStackData();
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
        Containers.dropItemStack(this.level, this.worldPosition.getX(), this.worldPosition.getY(), this.worldPosition.getZ(), stack);
    }

    @Override
    protected void readData(CompoundTag tag){
        this.energy = tag.contains("energy") ? tag.getInt("energy") : 0;
        BlockPos self = this.worldPosition;
        this.searchX = tag.contains("searchX") ? tag.getInt("searchX") + self.getX() : 0;
        this.searchY = tag.contains("searchY") ? tag.getInt("searchY") + self.getY() : 0;
        this.searchZ = tag.contains("searchZ") ? tag.getInt("searchZ") + self.getZ() : 0;
        // Checks the search position and the blocks on the next tick
        this.lastEnergyRange = -1;
        this.portalBlocks.clear();
        if(tag.contains("portalBlocks", Tag.TAG_LONG_ARRAY))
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
        this.stack = ItemStack.parseOptional(CommonUtils.getRegistryAccess(), tag.getCompound("stack"));
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side){
        if(cap == ForgeCapabilities.ENERGY)
            return this.energyCapability.cast();
        if(cap == ForgeCapabilities.ITEM_HANDLER)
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
        int extracted = Math.min(Math.min(this.energy, this.getEnergyTransferLimit()), maxExtract);
        if(extracted > 0 && !simulate){
            this.energy -= extracted;
            this.energyChanged();
        }
        return Math.max(extracted, 0);
    }

    @Override
    public int getEnergyStored(){
        return Math.min(this.energy, this.getEnergyCapacity());
    }

    @Override
    public int getMaxEnergyStored(){
        return this.getEnergyCapacity();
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
