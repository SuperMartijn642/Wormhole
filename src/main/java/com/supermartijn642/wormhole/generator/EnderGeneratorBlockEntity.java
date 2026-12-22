package com.supermartijn642.wormhole.generator;

import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class EnderGeneratorBlockEntity extends GeneratorBlockEntity {

    /**
     * Only used on the client
     */
    final EnderGeneratorAnimation animation = new EnderGeneratorAnimation();

    public EnderGeneratorBlockEntity(){
        super(Wormhole.ender_generator_tile,
            WormholeConfig.enderGeneratorCapacity.get(),
            WormholeConfig.enderGeneratorRange.get(),
            WormholeConfig.enderGeneratorPower.get() * 2);
    }

    @Override
    public void update(){
        super.update();
        if(this.world.isRemote)
            this.animation.tick(this.getBlockState().getValue(GeneratorBlock.LIT));
    }

    @Override
    public int getEnergyPerTick(){
        return WormholeConfig.enderGeneratorPower.get();
    }

    @Override
    public boolean isItemValid(ItemStack stack){
        if(stack.isEmpty())
            return false;
        for(int id : OreDictionary.getOreIDs(stack))
            if("enderpearl".equals(OreDictionary.getOreName(id)))
                return true;
        return false;
    }

    @Override
    protected int getBurnTime(ItemStack stack){
        return this.isItemValid(stack) ? Math.max(1, WormholeConfig.enderGeneratorEnergyPerPearl.get() / this.getEnergyPerTick()) : 0;
    }
}
