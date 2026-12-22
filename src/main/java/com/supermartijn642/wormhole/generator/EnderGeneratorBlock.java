package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MaterialColor;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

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
        super(MaterialColor.COLOR_BLACK, SHAPE, LIT_SHAPE, "wormhole.ender_generator.info.power", WormholeConfig.enderGeneratorPower, WormholeConfig.enderGeneratorCapacity, WormholeConfig.enderGeneratorRange);
    }

    @Override
    protected BaseContainerType<GeneratorContainer> getContainerType(){
        return Wormhole.ender_generator_container;
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos){
        // The model has gaps through which the blocks around it are visible
        return Shapes.empty();
    }

    @Override
    public BlockEntity createNewBlockEntity(BlockPos pos, BlockState state){
        return Wormhole.ender_generator_tile.create(pos, state);
    }
}
