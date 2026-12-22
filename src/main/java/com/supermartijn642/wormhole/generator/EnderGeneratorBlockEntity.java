package com.supermartijn642.wormhole.generator;

import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalItemTags;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class EnderGeneratorBlockEntity extends GeneratorBlockEntity {

    /**
     * Only used on the client
     */
    final EnderGeneratorAnimation animation = new EnderGeneratorAnimation();

    public EnderGeneratorBlockEntity(BlockPos pos, BlockState state){
        super(Wormhole.ender_generator_tile,
            pos,
            state,
            WormholeConfig.enderGeneratorCapacity.get(),
            WormholeConfig.enderGeneratorRange.get(),
            WormholeConfig.enderGeneratorPower.get() * 2);
    }

    @Override
    public void update(){
        super.update();
        if(this.level.isClientSide())
            this.animation.tick(this.getBlockState().getValue(GeneratorBlock.LIT));
    }

    @Override
    public int getEnergyPerTick(){
        return WormholeConfig.enderGeneratorPower.get();
    }

    @Override
    public boolean isItemValid(ItemStack stack){
        return stack.is(ConventionalItemTags.ENDER_PEARLS);
    }

    @Override
    protected int getBurnTime(ItemStack stack){
        return this.isItemValid(stack) ? Math.max(1, WormholeConfig.enderGeneratorEnergyPerPearl.get() / this.getEnergyPerTick()) : 0;
    }
}
