package com.supermartijn642.wormhole.generator;

import com.mojang.serialization.Codec;
import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.portal.IPortalGroupEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.*;

/**
 * Created 12/18/2020 by SuperMartijn642
 */
public abstract class GeneratorBlockEntity extends BaseBlockEntity implements TickableBlockEntity, EnergyHandler {

    private static final int BLOCKS_PER_TICK = 5;
    /**
     * Ticks before a full generator turns off, so it doesn't flicker when something slowly takes energy from it
     */
    private static final int TURN_OFF_DELAY = 60;
    /**
     * Least number of ticks between sending the energy and burn time to clients
     */
    private static final int SYNC_DELAY = 5;

    private final SnapshotJournal<Integer> snapshotJournal = new SnapshotJournal<Integer>() {
        @Override
        protected Integer createSnapshot(){
            return GeneratorBlockEntity.this.energy;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot){
            GeneratorBlockEntity.this.energy = snapshot;
        }

        @Override
        protected void onRootCommit(Integer originalState){
            if(originalState != GeneratorBlockEntity.this.energy)
                GeneratorBlockEntity.this.energyChanged();
        }
    };

    private final ResourceHandler<ItemResource> itemCapability = new ResourceHandler<>() {
        private final SnapshotJournal<ItemStack> snapshotJournal = new SnapshotJournal<>() {
            @Override
            protected ItemStack createSnapshot(){
                return GeneratorBlockEntity.this.getStack();
            }

            @Override
            protected void revertToSnapshot(ItemStack snapshot){
                GeneratorBlockEntity.this.setStack(snapshot);
            }
        };

        @Override
        public int size(){
            return 1;
        }

        @Override
        public ItemResource getResource(int index){
            return ItemResource.of(GeneratorBlockEntity.this.getStack());
        }

        @Override
        public long getAmountAsLong(int index){
            return GeneratorBlockEntity.this.getStack().getCount();
        }

        @Override
        public long getCapacityAsLong(int index, ItemResource resource){
            return resource.isEmpty() ? 64 : resource.toStack().getMaxStackSize();
        }

        @Override
        public boolean isValid(int index, ItemResource resource){
            TransferPreconditions.checkNonEmpty(resource);
            return GeneratorBlockEntity.this.isItemValid(resource.toStack());
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction){
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            ItemStack current = GeneratorBlockEntity.this.getStack();
            if((!current.isEmpty() && !resource.matches(current)) || !this.isValid(index, resource))
                return 0;

            int inserted = Math.min(amount, resource.toStack().getMaxStackSize() - current.getCount());
            if(inserted <= 0)
                return 0;
            this.snapshotJournal.updateSnapshots(transaction);
            GeneratorBlockEntity.this.setStack(resource.toStack(current.getCount() + inserted));
            return inserted;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction){
            TransferPreconditions.checkNonEmptyNonNegative(resource, amount);
            ItemStack current = GeneratorBlockEntity.this.getStack();
            if(current.isEmpty() || !resource.matches(current) || GeneratorBlockEntity.this.isItemValid(current))
                return 0;

            int extracted = Math.min(amount, current.getCount());
            if(extracted > 0){
                this.snapshotJournal.updateSnapshots(transaction);
                GeneratorBlockEntity.this.setStack(extracted == current.getCount() ? ItemStack.EMPTY : current.copyWithCount(current.getCount() - extracted));
            }
            return extracted;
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
        boolean removedPortals = this.portalBlocks.removeIf(pos -> pos.distChessboard(this.worldPosition) > range);
        boolean removedEnergyBlocks = this.energyBlocks.keySet().removeIf(pos -> pos.distChessboard(this.worldPosition) > range);
        if(removedPortals || removedEnergyBlocks)
            this.dataChanged();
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
                try(Transaction transaction = Transaction.openRoot()){
                    int transferred = group.receiveEnergy(toTransfer, transaction);
                    transaction.commit();
                    if(transferred > 0){
                        toTransfer -= transferred;
                        this.energy -= transferred;
                        this.energyChanged();
                        if(this.energy == 0)
                            return;
                    }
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
            EnergyHandler storage = this.level.getCapability(Capabilities.Energy.BLOCK, pos, entry.getValue());
            if(storage != null){
                if(toTransfer == 0)
                    continue;
                try(Transaction transaction = Transaction.openRoot()){
                    int transferred = storage.insert(toTransfer, transaction);
                    transaction.commit();
                    if(transferred > 0){
                        toTransfer -= transferred;
                        this.energy -= transferred;
                        this.energyChanged();
                        if(this.energy == 0)
                            return;
                    }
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
                ItemStackTemplate remainder = this.stack.getCraftingRemainder();
                this.stack = remainder == null ? ItemStack.EMPTY : remainder.create();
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

    public ResourceHandler<ItemResource> getItemCapability(){
        return this.itemCapability;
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
            EnergyHandler storage = this.level.getCapability(Capabilities.Energy.BLOCK, pos, null, entity, side);
            if(storage == null)
                continue;
            // The transaction is never committed, so nothing is actually inserted
            try(Transaction transaction = Transaction.openRoot()){
                if(storage.insert(this.getEnergyTransferLimit(), transaction) > 0)
                    return side;
            }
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
    protected void writeData(ValueOutput output){
        output.putInt("energy", this.energy);
        BlockPos self = this.worldPosition;
        output.putInt("searchX", this.searchX - self.getX());
        output.putInt("searchY", this.searchY - self.getY());
        output.putInt("searchZ", this.searchZ - self.getZ());
        this.portalBlocks.stream().map(pos -> pos.subtract(self)).mapToLong(BlockPos::asLong).forEach(output.list("portalBlocks", Codec.LONG)::add);
        int[] energyBlocks = new int[this.energyBlocks.size() * 4];
        int index = 0;
        for(Map.Entry<BlockPos,Direction> entry : this.energyBlocks.entrySet()){
            energyBlocks[index++] = entry.getKey().getX() - self.getX();
            energyBlocks[index++] = entry.getKey().getY() - self.getY();
            energyBlocks[index++] = entry.getKey().getZ() - self.getZ();
            energyBlocks[index++] = entry.getValue().get3DDataValue();
        }
        output.putIntArray("energyBlocks", energyBlocks);
        output.putInt("burnTime", this.burnTime);
        output.putInt("totalBurnTime", this.totalBurnTime);
        output.putInt("burnTimePerItem", this.burnTimePerItem);
        if(!this.stack.isEmpty())
            output.store("stack", ItemStack.CODEC, this.stack);
    }

    @Override
    protected void writeItemStackData(ValueOutput output){
        super.writeItemStackData(output);
        output.discard("searchX");
        output.discard("searchY");
        output.discard("searchZ");
        output.discard("portalBlocks");
        output.discard("energyBlocks");
        output.discard("burnTimePerItem");
        // The items get dropped when the generator is removed
        output.discard("stack");
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state){
        super.preRemoveSideEffects(pos, state);
        if(this.level == null || this.stack.isEmpty())
            return;
        ItemStack stack = this.stack;
        this.stack = ItemStack.EMPTY;
        Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), stack);
    }

    @Override
    protected void readData(ValueInput input){
        this.energy = input.getIntOr("energy", 0);
        BlockPos self = this.worldPosition;
        this.searchX = input.getIntOr("searchX", 0) + self.getX();
        this.searchY = input.getIntOr("searchY", 0) + self.getY();
        this.searchZ = input.getIntOr("searchZ", 0) + self.getZ();
        // Checks the search position and the blocks on the next tick
        this.lastEnergyRange = -1;
        this.portalBlocks.clear();
        input.listOrEmpty("portalBlocks", Codec.LONG).stream().map(BlockPos::of).map(pos -> pos.offset(self)).forEach(this.portalBlocks::add);
        this.energyBlocks.clear();
        int[] energyBlocks = input.getIntArray("energyBlocks").orElseGet(() -> new int[0]);
        for(int i = 0; i < energyBlocks.length / 4 * 4; )
            this.energyBlocks.put(
                new BlockPos(energyBlocks[i++] + self.getX(), energyBlocks[i++] + self.getY(), energyBlocks[i++] + self.getZ()),
                Direction.from3DDataValue(energyBlocks[i++])
            );
        this.burnTime = input.getIntOr("burnTime", 0);
        this.totalBurnTime = input.getIntOr("totalBurnTime", 0);
        this.burnTimePerItem = input.getIntOr("burnTimePerItem", 0);
        this.stack = input.read("stack", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }

    @Override
    public int insert(int amount, TransactionContext transaction){
        return 0;
    }

    @Override
    public int extract(int amount, TransactionContext transaction){
        TransferPreconditions.checkNonNegative(amount);
        int extracted = Math.min(Math.min(this.energy, this.getEnergyTransferLimit()), amount);
        if(extracted > 0){
            this.snapshotJournal.updateSnapshots(transaction);
            this.energy -= extracted;
        }
        return extracted;
    }

    @Override
    public long getAmountAsLong(){
        return Math.min(this.energy, this.getEnergyCapacity());
    }

    @Override
    public long getCapacityAsLong(){
        return this.getEnergyCapacity();
    }
}
