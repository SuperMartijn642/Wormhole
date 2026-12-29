package com.supermartijn642.wormhole.generator;

import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CookingFuel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.providers.number.ints.ResolvableInt;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Created 12/18/2020 by SuperMartijn642
 */
public class CoalGeneratorBlockEntity extends GeneratorBlockEntity {

    /**
     * Number of ticks one piece of coal burns for, as fuel values are only known on the server
     */
    public static final int COAL_BURN_TIME = (int)Math.floor(1600 / 2.5);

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
        // The exact burn time is only known on the server
        return this.level instanceof ServerLevel ? this.getBurnTime(stack) > 0 : stack.has(DataComponents.COOKING_FUEL);
    }

    @Override
    protected int getBurnTime(ItemStack stack){
        if(!(this.level instanceof ServerLevel))
            return 0;
        LootContext context = new LootContext.Builder(
            new LootParams.Builder((ServerLevel)this.level)
                .withParameter(LootContextParams.BLOCK_STATE, this.getBlockState())
                .withParameter(LootContextParams.BLOCK_ENTITY, this)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(this.getBlockPos()))
                .withParameter(LootContextParams.CONTAINER, _ -> null)
                .create(LootContextParamSets.CONTAINER_PROCESS)).create(Optional.empty()
        );
        return (int)Math.floor(ResolvableInt.getFromItem(stack, DataComponents.COOKING_FUEL, CookingFuel::burnTime, context, 0) / 2.5);
    }
}
