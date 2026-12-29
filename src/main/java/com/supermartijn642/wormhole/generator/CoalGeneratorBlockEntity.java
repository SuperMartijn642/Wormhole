package com.supermartijn642.wormhole.generator;

import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;

/**
 * Created 12/18/2020 by SuperMartijn642
 */
public class CoalGeneratorBlockEntity extends GeneratorBlockEntity {

    /**
     * Number of ticks one piece of coal burns for, as fuel values are only known in a world
     */
    public static final int COAL_BURN_TIME = 1600;

    public CoalGeneratorBlockEntity(BlockPos pos, BlockState state){
        super(Wormhole.coal_generator_tile, pos, state);
    }

    @Override
    public int getEnergyPerTick(){
        return WormholeConfig.coalGeneratorPower.get();
    }

    @Override
    public int getEnergyCapacity(){
        return WormholeConfig.coalGeneratorCapacity.get();
    }

    @Override
    public int getEnergyRange(){
        return WormholeConfig.coalGeneratorRange.get();
    }

    @Override
    public boolean isItemValid(ItemStack stack){
        return this.getBurnTime(stack) > 0;
    }

    @Override
    protected int getBurnTime(ItemStack stack){
        return ForgeHooks.getBurnTime(stack, RecipeType.SMELTING);
    }
}
