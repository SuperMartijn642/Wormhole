package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.core.gui.BlockEntityBaseContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.BlockPos;

/**
 * Created 12/21/2020 by SuperMartijn642
 */
public class GeneratorContainer extends BlockEntityBaseContainer<GeneratorBlockEntity> {

    public GeneratorContainer(BaseContainerType<?> type, EntityPlayer player, BlockPos pos){
        super(type, player, player.world, pos);
        this.addSlots();
    }

    @Override
    protected void addSlots(EntityPlayer player, GeneratorBlockEntity entity){
        this.addSlot(new DummySlot(0, 26, 34) {
            @Override
            public ItemStack getStack(){
                return object.getStack();
            }

            @Override
            public void putStack(ItemStack stack){
                object.setStack(stack);
            }

            @Override
            public void onSlotChanged(){
                object.dataChanged();
            }

            @Override
            public boolean isItemValid(ItemStack stack){
                return object.isItemValid(stack);
            }
        });

        this.addPlayerSlots(12, 110);
    }

    /**
     * @return the number of ticks a single item of the given stack burns for, or 0 if the stack isn't in one of the slots
     */
    public int getBurnTime(ItemStack stack){
        for(int slot = 0; slot < this.inventorySlots.size(); slot++){
            if(this.inventorySlots.get(slot).getStack() == stack)
                return stack.isEmpty() || this.object == null || !this.object.isItemValid(stack) ? 0 : this.object.getBurnTime(stack);
        }
        return 0;
    }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index){
        ItemStack returnStack = ItemStack.EMPTY;

        Slot slot = this.inventorySlots.get(index);
        if(slot != null && slot.getHasStack()){
            ItemStack slotStack = slot.getStack();
            returnStack = slotStack.copy();
            if(index == 0){
                if(!this.mergeItemStack(slotStack, 1, this.inventorySlots.size(), true))
                    return ItemStack.EMPTY;
            }else if(!this.mergeItemStack(slotStack, 0, 1, false))
                return ItemStack.EMPTY;

            if(slotStack.isEmpty())
                slot.putStack(ItemStack.EMPTY);
            else
                slot.onSlotChanged();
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
