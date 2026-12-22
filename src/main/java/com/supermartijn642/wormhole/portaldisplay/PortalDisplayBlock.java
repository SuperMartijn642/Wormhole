package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.WormholeClient;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.sounds.BlockSoundSets;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplayBlock extends BaseBlock implements EntityHoldingBlock, SimpleWaterloggedBlock {

    public static final EnumProperty<FrontAndTop> ORIENTATION = BlockStateProperties.ORIENTATION;
    /**
     * Whether the display is merged with the one on that side, as seen by someone looking at the display
     */
    public static final BooleanProperty LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right"), UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public PortalDisplayBlock(){
        super(false, BlockProperties.create().mapColor(MapColor.COLOR_GRAY).sound(BlockSoundSets.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6).noOcclusion());
        this.registerDefaultState(this.defaultBlockState().setValue(ORIENTATION, FrontAndTop.NORTH_UP).setValue(LEFT, false).setValue(RIGHT, false).setValue(UP, false).setValue(DOWN, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected InteractionFeedback interact(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, Direction hitSide, Vec3 hitLocation){
        boolean isFront = hitSide == state.getValue(ORIENTATION).front();
        // Allow placing other displays against the sides
        if(!isFront && player.getItemInHand(hand).is(this.asItem()))
            return InteractionFeedback.PASS;
        DisplayScreen screen = DisplayScreen.find(level, pos);
        if(screen == null || !(level.getBlockEntity(screen.origin()) instanceof PortalDisplayBlockEntity entity))
            return InteractionFeedback.PASS;

        DisplayContent.Entry entry = isFront && !player.isSecondaryUseActive() ? entity.getEntryAt(screen, hitLocation) : null;
        if(entry != null){
            if(!level.isClientSide())
                entity.openTarget(player, entry);
        }else if(level.isClientSide())
            WormholeClient.openPortalDisplayScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context){
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        FrontAndTop orientation = this.getOrientationForPlacement(context, level, pos);
        return this.defaultBlockState().setValue(ORIENTATION, orientation).setValue(WATERLOGGED, level.getFluidState(pos).is(Fluids.WATER));
    }

    private FrontAndTop getOrientationForPlacement(BlockPlaceContext context, Level level, BlockPos pos){
        Direction face = context.getClickedFace();
        // Continue a display when its side was clicked
        if(!context.replacingClickedOnBlock()){
            BlockState clicked = level.getBlockState(pos.relative(face.getOpposite()));
            if(clicked.getBlock() == this && clicked.getValue(ORIENTATION).front().getAxis() != face.getAxis())
                return clicked.getValue(ORIENTATION);
        }
        if(face.getAxis().isHorizontal())
            return FrontAndTop.fromFrontAndTop(face, Direction.UP);

        // Displays on the ground can be turned four ways, so follow the ones next to it
        for(Direction side : Direction.Plane.HORIZONTAL){
            BlockState neighbor = level.getBlockState(pos.relative(side));
            if(neighbor.getBlock() == this && neighbor.getValue(ORIENTATION).front() == face)
                return neighbor.getValue(ORIENTATION);
        }
        Direction direction = context.getHorizontalDirection();
        return FrontAndTop.fromFrontAndTop(face, face == Direction.UP ? direction : direction.getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack){
        super.setPlacedBy(level, pos, state, placer, stack);
        if(!level.isClientSide())
            DisplayScreen.merge(level, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston){
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        DisplayScreen.split(level, pos, state);
    }

    @Override
    public BlockEntity createNewBlockEntity(BlockPos pos, BlockState state){
        return new PortalDisplayBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(ORIENTATION, LEFT, RIGHT, UP, DOWN, WATERLOGGED);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context){
        return Shapes.get(state.getValue(ORIENTATION).front());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation){
        return state.setValue(ORIENTATION, rotation.rotation().rotate(state.getValue(ORIENTATION)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror){
        if(mirror == Mirror.NONE)
            return state;
        return state.setValue(ORIENTATION, mirror.rotation().rotate(state.getValue(ORIENTATION)))
            .setValue(LEFT, state.getValue(RIGHT))
            .setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    public FluidState getFluidState(BlockState state){
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource() : super.getFluidState(state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess tickAccess, BlockPos pos, Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random){
        if(state.getValue(WATERLOGGED))
            tickAccess.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, level, tickAccess, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type){
        return type == PathComputationType.WATER && state.getValue(WATERLOGGED);
    }

    @Override
    public void appendItemInformation(ItemStack stack, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.portal_display.info");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.portal_display.usage.place"), ItemTooltips.line("wormhole.portal_display.usage.merge"));
    }

    private static class Shapes {

        private static final BlockShape NORTH = BlockShape.createBlockShape(0, 0, 14, 16, 16, 16),
            SOUTH = BlockShape.createBlockShape(0, 0, 0, 16, 16, 2),
            WEST = BlockShape.createBlockShape(14, 0, 0, 16, 16, 16),
            EAST = BlockShape.createBlockShape(0, 0, 0, 2, 16, 16),
            UP = BlockShape.createBlockShape(0, 0, 0, 16, 2, 16),
            DOWN = BlockShape.createBlockShape(0, 14, 0, 16, 16, 16);

        /**
         * @return the shape of a display with the given front, the panel is on the opposite side of the block
         */
        private static VoxelShape get(Direction front){
            return (switch(front){
                case NORTH -> NORTH;
                case SOUTH -> SOUTH;
                case WEST -> WEST;
                case EAST -> EAST;
                case UP -> UP;
                case DOWN -> DOWN;
            }).getUnderlying();
        }
    }
}
