package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.properties.PropertyEnum;
import net.minecraft.block.state.BlockFaceShape;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplayBlock extends BaseBlock implements EntityHoldingBlock {

    public static final PropertyEnum<DisplayOrientation> ORIENTATION = PropertyEnum.create("orientation", DisplayOrientation.class);
    /**
     * Whether the display is merged with the one on that side, as seen by someone looking at the display.
     * These are stored in the block entity, so they are only part of the actual state.
     */
    public static final PropertyBool LEFT = PropertyBool.create("left"), RIGHT = PropertyBool.create("right"), UP = PropertyBool.create("up"), DOWN = PropertyBool.create("down");

    public PortalDisplayBlock(){
        super(false, BlockProperties.create(Material.IRON, MapColor.GRAY).sound(SoundType.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6).noOcclusion());
        this.setDefaultState(this.getDefaultState().withProperty(ORIENTATION, DisplayOrientation.NORTH_UP).withProperty(LEFT, false).withProperty(RIGHT, false).withProperty(UP, false).withProperty(DOWN, false));
    }

    @Override
    protected InteractionFeedback interact(IBlockState state, World level, BlockPos pos, EntityPlayer player, EnumHand hand, EnumFacing hitSide, Vec3d hitLocation){
        boolean isFront = hitSide == state.getValue(ORIENTATION).front();
        // Allow placing other displays against the sides
        if(!isFront && player.getHeldItem(hand).getItem() == Item.getItemFromBlock(this))
            return InteractionFeedback.PASS;
        DisplayScreen screen = DisplayScreen.find(level, pos);
        if(screen == null)
            return InteractionFeedback.PASS;
        TileEntity entity = level.getTileEntity(screen.origin());
        if(!(entity instanceof PortalDisplayBlockEntity))
            return InteractionFeedback.PASS;

        DisplayContent.Entry entry = isFront && !player.isSneaking() ? ((PortalDisplayBlockEntity)entity).getEntryAt(screen, hitLocation) : null;
        if(entry != null){
            if(!level.isRemote)
                ((PortalDisplayBlockEntity)entity).openTarget(player, entry);
        }else if(level.isRemote)
            WormholeClient.openPortalDisplayScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public IBlockState getStateForPlacement(World level, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand){
        return this.getDefaultState().withProperty(ORIENTATION, this.getOrientationForPlacement(level, pos, facing, placer));
    }

    private DisplayOrientation getOrientationForPlacement(World level, BlockPos pos, EnumFacing face, EntityLivingBase placer){
        // Continue a display when its side was clicked
        IBlockState clicked = level.getBlockState(pos.offset(face.getOpposite()));
        if(clicked.getBlock() == this && clicked.getValue(ORIENTATION).front().getAxis() != face.getAxis())
            return clicked.getValue(ORIENTATION);
        if(face.getAxis().isHorizontal())
            return DisplayOrientation.fromFrontAndTop(face, EnumFacing.UP);

        // Displays on the ground can be turned four ways, so follow the ones next to it
        for(EnumFacing side : EnumFacing.Plane.HORIZONTAL){
            IBlockState neighbor = level.getBlockState(pos.offset(side));
            if(neighbor.getBlock() == this && neighbor.getValue(ORIENTATION).front() == face)
                return neighbor.getValue(ORIENTATION);
        }
        EnumFacing direction = placer.getHorizontalFacing();
        return DisplayOrientation.fromFrontAndTop(face, face == EnumFacing.UP ? direction : direction.getOpposite());
    }

    @Override
    public void onBlockPlacedBy(World level, BlockPos pos, IBlockState state, EntityLivingBase placer, ItemStack stack){
        super.onBlockPlacedBy(level, pos, state, placer, stack);
        if(!level.isRemote)
            DisplayScreen.merge(level, pos);
    }

    @Override
    public void breakBlock(World level, BlockPos pos, IBlockState state){
        // The block entity is still there, it has the sides which were joined
        IBlockState actualState = state.getActualState(level, pos);
        super.breakBlock(level, pos, state);
        DisplayScreen.split(level, pos, actualState);
    }

    @Override
    public TileEntity createNewBlockEntity(){
        return Wormhole.portal_display_tile.createBlockEntity();
    }

    @Override
    protected BlockStateContainer createBlockState(){
        return new BlockStateContainer(this, ORIENTATION, LEFT, RIGHT, UP, DOWN);
    }

    @Override
    public IBlockState getActualState(IBlockState state, IBlockAccess level, BlockPos pos){
        TileEntity entity = level.getTileEntity(pos);
        if(!(entity instanceof PortalDisplayBlockEntity))
            return state;
        PortalDisplayBlockEntity display = (PortalDisplayBlockEntity)entity;
        return state.withProperty(LEFT, display.isJoinedLeft())
            .withProperty(RIGHT, display.isJoinedRight())
            .withProperty(UP, display.isJoinedUp())
            .withProperty(DOWN, display.isJoinedDown());
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(ORIENTATION).ordinal();
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        DisplayOrientation[] orientations = DisplayOrientation.values();
        return this.getDefaultState().withProperty(ORIENTATION, meta >= 0 && meta < orientations.length ? orientations[meta] : DisplayOrientation.NORTH_UP);
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation){
        return state.withProperty(ORIENTATION, state.getValue(ORIENTATION).rotate(rotation));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror){
        // Left and right are swapped by the block entity
        return state.withProperty(ORIENTATION, state.getValue(ORIENTATION).mirror(mirror));
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World level, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> collidingBoxes, @Nullable Entity entity, boolean isActualState){
        Shapes.get(state.getValue(ORIENTATION).front()).forEachBox(
            box -> addCollisionBoxToList(pos, entityBox, collidingBoxes, box)
        );
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess level, BlockPos pos){
        return Shapes.get(state.getValue(ORIENTATION).front()).simplify();
    }

    @Override
    public boolean isOpaqueCube(IBlockState state){
        return false;
    }

    @Override
    public boolean isFullCube(IBlockState state){
        return false;
    }

    @Override
    public BlockFaceShape getBlockFaceShape(IBlockAccess level, IBlockState state, BlockPos pos, EnumFacing face){
        // Only the back is a full face
        return face == state.getValue(ORIENTATION).front().getOpposite() ? BlockFaceShape.SOLID : BlockFaceShape.UNDEFINED;
    }

    @Override
    public void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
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
        private static BlockShape get(EnumFacing front){
            switch(front){
                case NORTH:
                    return NORTH;
                case SOUTH:
                    return SOUTH;
                case WEST:
                    return WEST;
                case EAST:
                    return EAST;
                case UP:
                    return UP;
                default:
                    return DOWN;
            }
        }
    }
}
