package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.block.material.MapColor;
import net.minecraft.tileentity.TileEntity;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class EnderGeneratorBlock extends GeneratorBlock {

    /**
     * Shape whilst the rings are turning
     */
    private static final BlockShape LIT_SHAPE = BlockShape.or(
        BlockShape.createBlockShape(0, 0, 0, 16, 4, 16),
        BlockShape.createBlockShape(0, 4, 3, 2, 12.5, 13),
        BlockShape.createBlockShape(14, 4, 3, 16, 12.5, 13)
    );
    private static final BlockShape SHAPE = BlockShape.or(LIT_SHAPE, BlockShape.createBlockShape(2, 3.25, 6.5, 14, 15.75, 9.5));

    public EnderGeneratorBlock(){
        super(MapColor.BLACK, SHAPE, LIT_SHAPE, "wormhole.ender_generator.info.power", WormholeConfig.enderGeneratorPower, WormholeConfig.enderGeneratorCapacity, WormholeConfig.enderGeneratorRange);
    }

    @Override
    protected BaseContainerType<GeneratorContainer> getContainerType(){
        return Wormhole.ender_generator_container;
    }

    @Override
    public TileEntity createNewBlockEntity(){
        return Wormhole.ender_generator_tile.createBlockEntity();
    }
}
