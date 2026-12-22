package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.tileentity.TileEntity;

/**
 * Created 12/18/2020 by SuperMartijn642
 */
public class CoalGeneratorBlock extends GeneratorBlock {

    private static final BlockShape SHAPE = BlockShape.or(
        BlockShape.createBlockShape(2, 0, 1, 14, 12, 13),
        BlockShape.createBlockShape(3, 0, 13, 7, 7, 15),
        BlockShape.createBlockShape(4, 7, 13, 6, 10, 14),
        BlockShape.createBlockShape(9, 0, 13, 13, 7, 15),
        BlockShape.createBlockShape(10, 7, 13, 12, 10, 14)
    );

    public CoalGeneratorBlock(){
        super(MaterialColor.COLOR_GRAY, SHAPE, SHAPE, "wormhole.coal_generator.info.power", WormholeConfig.coalGeneratorPower, WormholeConfig.coalGeneratorCapacity, WormholeConfig.coalGeneratorRange);
    }

    @Override
    protected BaseContainerType<GeneratorContainer> getContainerType(){
        return Wormhole.coal_generator_container;
    }

    @Override
    public TileEntity createNewBlockEntity(){
        return Wormhole.coal_generator_tile.create();
    }
}
