package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.core.gui.BlockEntityBaseContainer;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.Arrays;

/**
 * Created 12/21/2020 by SuperMartijn642
 */
public class GeneratorContainer extends BlockEntityBaseContainer<GeneratorBlockEntity> {

    /**
     * Burn time of a single item in each slot and the item it was determined for
     */
    private final int[] burnTimes;
    private final ItemStack[] burnTimeStacks;
    /**
     * Config values the burn times were determined with
     */
    private int burnTimePower, burnTimeEnergyPerPearl;

    public GeneratorContainer(BaseContainerType<?> type, Player player, BlockPos pos){
        super(type, player, player.level(), pos);
        this.addSlots();
        this.burnTimes = new int[this.slots.size()];
        this.burnTimeStacks = new ItemStack[this.slots.size()];
        Arrays.fill(this.burnTimeStacks, ItemStack.EMPTY);
        this.syncBurnTimes();
    }

    @Override
    protected void addSlots(Player player, GeneratorBlockEntity entity){
        this.addSlot(new DummySlot(0, 26, 34) {
            @Override
            public ItemStack getItem(){
                return object.getStack();
            }

            @Override
            public void set(ItemStack stack){
                object.setStack(stack);
            }

            @Override
            public void setChanged(){
                object.dataChanged();
            }

            @Override
            public boolean mayPlace(ItemStack stack){
                return object.isItemValid(stack);
            }
        });

        this.addPlayerSlots(12, 110);
    }

    /**
     * Sends the burn time of the items in all slots to the client, since it can't determine those itself.
     */
    private void syncBurnTimes(){
        this.addDataSlots(new ContainerData() {
            // Only 16 bits of each value get sent, so every burn time is split in two
            @Override
            public int get(int index){
                int burnTime = GeneratorContainer.this.updateBurnTime(index / 2);
                return index % 2 == 0 ? burnTime & 0xffff : burnTime >>> 16;
            }

            @Override
            public void set(int index, int value){
                int[] burnTimes = GeneratorContainer.this.burnTimes;
                value &= 0xffff;
                burnTimes[index / 2] = index % 2 == 0 ? burnTimes[index / 2] & 0xffff0000 | value : burnTimes[index / 2] & 0xffff | value << 16;
            }

            @Override
            public int getCount(){
                return GeneratorContainer.this.burnTimes.length * 2;
            }
        });
    }

    private int updateBurnTime(int slot){
        if(!this.level.isClientSide() && this.object != null){
            // The burn times also depend on the config
            int power = WormholeConfig.enderGeneratorPower.get(), energyPerPearl = WormholeConfig.enderGeneratorEnergyPerPearl.get();
            if(power != this.burnTimePower || energyPerPearl != this.burnTimeEnergyPerPearl){
                this.burnTimePower = power;
                this.burnTimeEnergyPerPearl = energyPerPearl;
                Arrays.fill(this.burnTimeStacks, ItemStack.EMPTY);
            }
            ItemStack stack = this.slots.get(slot).getItem();
            if(!ItemStack.isSameItemSameComponents(stack, this.burnTimeStacks[slot])){
                this.burnTimeStacks[slot] = stack.copy();
                this.burnTimes[slot] = stack.isEmpty() || !this.object.isItemValid(stack) ? 0 : this.object.getBurnTime(stack);
            }
        }
        return this.burnTimes[slot];
    }

    /**
     * @return the number of ticks a single item of the given stack burns for, or 0 if the stack isn't in one of the slots
     */
    public int getBurnTime(ItemStack stack){
        for(int slot = 0; slot < this.slots.size(); slot++){
            if(this.slots.get(slot).getItem() == stack)
                return stack.isEmpty() ? 0 : this.burnTimes[slot];
        }
        return 0;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index){
        ItemStack returnStack = ItemStack.EMPTY;

        Slot slot = this.slots.get(index);
        if(slot != null && slot.hasItem()){
            ItemStack slotStack = slot.getItem();
            returnStack = slotStack.copy();
            if(index == 0){
                if(!this.moveItemStackTo(slotStack, 1, this.slots.size(), true))
                    return ItemStack.EMPTY;
            }else if(!this.moveItemStackTo(slotStack, 0, 1, false))
                return ItemStack.EMPTY;

            if(slotStack.isEmpty())
                slot.set(ItemStack.EMPTY);
            else
                slot.setChanged();
        }

        return returnStack;
    }

    public GeneratorBlockEntity getBlockEntity(){
        return this.object;
    }

    public BlockPos getBlockEntityPos(){
        return this.blockEntityPos;
    }
}
