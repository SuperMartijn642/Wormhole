package com.supermartijn642.wormhole.generator;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/**
 * Created 29/01/2023 by SuperMartijn642
 */
public class DummySlot extends Slot {

    private static final IInventory EMPTY_CONTAINER = new InventoryBasic("", false, 0);

    public DummySlot(int index, int x, int y){
        super(EMPTY_CONTAINER, index, x, y);
    }

    @Override
    public ItemStack getStack(){
        return ItemStack.EMPTY;
    }

    @Override
    public void putStack(ItemStack stack){
    }

    @Override
    public void onSlotChanged(){
    }

    @Override
    public int getSlotStackLimit(){
        ItemStack stack = this.getStack();
        return stack.isEmpty() ? 64 : stack.getMaxStackSize();
    }

    @Override
    public ItemStack decrStackSize(int count){
        ItemStack stack = this.getStack();
        ItemStack result = stack.splitStack(count);
        this.putStack(stack);
        return result;
    }
}
