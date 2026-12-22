package com.supermartijn642.wormhole.generator;

import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipeType;
import net.minecraftforge.common.ForgeHooks;

/**
 * Created 12/18/2020 by SuperMartijn642
 */
public class CoalGeneratorBlockEntity extends GeneratorBlockEntity {

    public CoalGeneratorBlockEntity(){
        super(Wormhole.coal_generator_tile,
            WormholeConfig.coalGeneratorCapacity.get(),
            WormholeConfig.coalGeneratorRange.get(),
            WormholeConfig.coalGeneratorPower.get() * 2);
    }

    @Override
    public int getEnergyPerTick(){
        return WormholeConfig.coalGeneratorPower.get();
    }

    @Override
    public boolean isItemValid(ItemStack stack){
        return this.getBurnTime(stack) > 0;
    }

    @Override
    protected int getBurnTime(ItemStack stack){
        return ForgeHooks.getBurnTime(stack, IRecipeType.SMELTING);
    }
}
