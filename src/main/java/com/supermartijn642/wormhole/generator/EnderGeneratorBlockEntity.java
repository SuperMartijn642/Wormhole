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

    /**
     * Burn time of a pearl when {@link #hasBurnTimeChanged()} was last called
     */
    private int lastBurnTime = 0;

    public EnderGeneratorBlockEntity(BlockPos pos, BlockState state){
        super(Wormhole.ender_generator_tile, pos, state);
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
    public int getEnergyCapacity(){
        return WormholeConfig.enderGeneratorCapacity.get();
    }

    @Override
    public int getEnergyRange(){
        return WormholeConfig.enderGeneratorRange.get();
    }

    @Override
    public boolean isItemValid(ItemStack stack){
        return stack.is(ConventionalItemTags.ENDER_PEARLS);
    }

    @Override
    protected int getBurnTime(ItemStack stack){
        return this.isItemValid(stack) ? getBurnTime(WormholeConfig.enderGeneratorEnergyPerPearl.get(), this.getEnergyPerTick()) : 0;
    }

    /**
     * @return the number of ticks one ender pearl burns for
     */
    public static int getBurnTime(int energyPerPearl, int power){
        return Math.max(1, energyPerPearl / power);
    }

    @Override
    protected boolean hasBurnTimeChanged(){
        int burnTime = getBurnTime(WormholeConfig.enderGeneratorEnergyPerPearl.get(), this.getEnergyPerTick());
        if(burnTime == this.lastBurnTime)
            return false;
        this.lastBurnTime = burnTime;
        return true;
    }
}
