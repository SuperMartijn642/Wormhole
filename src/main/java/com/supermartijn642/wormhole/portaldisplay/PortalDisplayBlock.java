package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.IWaterLoggable;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.ItemStack;
import net.minecraft.pathfinding.PathType;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.EnumProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.state.properties.BlockStateProperties;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.ISelectionContext;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.IWorld;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.jigsaw.JigsawOrientation;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplayBlock extends BaseBlock implements EntityHoldingBlock, IWaterLoggable {

    public static final EnumProperty<JigsawOrientation> ORIENTATION = BlockStateProperties.ORIENTATION;
    /**
     * Whether the display is merged with the one on that side, as seen by someone looking at the display
     */
    public static final BooleanProperty LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right"), UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    public PortalDisplayBlock(){
        super(false, BlockProperties.create(Material.METAL, MaterialColor.COLOR_GRAY).sound(SoundType.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6).noOcclusion());
        this.registerDefaultState(this.defaultBlockState().setValue(ORIENTATION, JigsawOrientation.NORTH_UP).setValue(LEFT, false).setValue(RIGHT, false).setValue(UP, false).setValue(DOWN, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected InteractionFeedback interact(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, Direction hitSide, Vector3d hitLocation){
        boolean isFront = hitSide == state.getValue(ORIENTATION).front();
        // Allow placing other displays against the sides
        if(!isFront && player.getItemInHand(hand).getItem() == this.asItem())
            return InteractionFeedback.PASS;
        DisplayScreen screen = DisplayScreen.find(level, pos);
        if(screen == null)
            return InteractionFeedback.PASS;
        TileEntity entity = level.getBlockEntity(screen.origin());
        if(!(entity instanceof PortalDisplayBlockEntity))
            return InteractionFeedback.PASS;

        DisplayContent.Entry entry = isFront && !player.isSecondaryUseActive() ? ((PortalDisplayBlockEntity)entity).getEntryAt(screen, hitLocation) : null;
        if(entry != null){
            if(!level.isClientSide())
                ((PortalDisplayBlockEntity)entity).openTarget(player, entry);
        }else if(level.isClientSide())
            WormholeClient.openPortalDisplayScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context){
        World level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        JigsawOrientation orientation = this.getOrientationForPlacement(context, level, pos);
        return this.defaultBlockState().setValue(ORIENTATION, orientation).setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    private JigsawOrientation getOrientationForPlacement(BlockItemUseContext context, World level, BlockPos pos){
        Direction face = context.getClickedFace();
        // Continue a display when its side was clicked
        if(!context.replacingClickedOnBlock()){
            BlockState clicked = level.getBlockState(pos.relative(face.getOpposite()));
            if(clicked.getBlock() == this && clicked.getValue(ORIENTATION).front().getAxis() != face.getAxis())
                return clicked.getValue(ORIENTATION);
        }
        if(face.getAxis().isHorizontal())
            return JigsawOrientation.fromFrontAndTop(face, Direction.UP);

        // Displays on the ground can be turned four ways, so follow the ones next to it
        for(Direction side : Direction.Plane.HORIZONTAL){
            BlockState neighbor = level.getBlockState(pos.relative(side));
            if(neighbor.getBlock() == this && neighbor.getValue(ORIENTATION).front() == face)
                return neighbor.getValue(ORIENTATION);
        }
        Direction direction = context.getHorizontalDirection();
        return JigsawOrientation.fromFrontAndTop(face, face == Direction.UP ? direction : direction.getOpposite());
    }

    @Override
    public void setPlacedBy(World level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack){
        super.setPlacedBy(level, pos, state, placer, stack);
        if(!level.isClientSide())
            DisplayScreen.merge(level, pos);
    }

    @Override
    public void onRemove(BlockState state, World level, BlockPos pos, BlockState newState, boolean isMoving){
        super.onRemove(state, level, pos, newState, isMoving);
        if(!level.isClientSide() && state.getBlock() != newState.getBlock())
            DisplayScreen.split(level, pos, state);
    }

    @Override
    public TileEntity createNewBlockEntity(){
        return Wormhole.portal_display_tile.create();
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block,BlockState> builder){
        builder.add(ORIENTATION, LEFT, RIGHT, UP, DOWN, WATERLOGGED);
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context){
        return Shapes.get(state.getValue(ORIENTATION).front());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation){
        return state.setValue(ORIENTATION, rotation.rotation().rotate(state.getValue(ORIENTATION)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror){
        if(mirror == Mirror.NONE)
            return state;
        return state.setValue(ORIENTATION, mirror.rotation().rotate(state.getValue(ORIENTATION)))
            .setValue(LEFT, state.getValue(RIGHT))
            .setValue(RIGHT, state.getValue(LEFT));
    }

    @Override
    public FluidState getFluidState(BlockState state){
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, IWorld level, BlockPos pos, BlockPos neighborPos){
        if(state.getValue(WATERLOGGED))
            level.getLiquidTicks().scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public boolean isPathfindable(BlockState state, IBlockReader level, BlockPos pos, PathType type){
        return type == PathType.WATER && state.getValue(WATERLOGGED);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockReader level, Consumer<ITextComponent> info, boolean advanced){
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
            switch(front){
                case NORTH:
                    return NORTH.getUnderlying();
                case SOUTH:
                    return SOUTH.getUnderlying();
                case WEST:
                    return WEST.getUnderlying();
                case EAST:
                    return EAST.getUnderlying();
                case UP:
                    return UP.getUnderlying();
                default:
                    return DOWN.getUnderlying();
            }
        }
    }
}
