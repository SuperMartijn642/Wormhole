package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.wormhole.ItemTooltips;
import net.minecraft.block.BlockHorizontal;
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
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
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
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public abstract class GeneratorBlock extends BaseBlock implements EntityHoldingBlock {

    public static final PropertyBool LIT = PropertyBool.create("lit");
    public static final PropertyEnum<EnumFacing> FACING = BlockHorizontal.FACING;

    private final BlockShape[] shapes, litShapes;
    private final String powerTranslationKey;
    private final Supplier<Integer> power, capacity, range;

    /**
     * @param shape               shape of the block when facing north
     * @param litShape            shape of the block when facing north whilst it is generating
     * @param powerTranslationKey description of the generator, with its power as argument
     */
    protected GeneratorBlock(MapColor color, BlockShape shape, BlockShape litShape, String powerTranslationKey, Supplier<Integer> power, Supplier<Integer> capacity, Supplier<Integer> range){
        super(true, BlockProperties.create(Material.IRON, color).sound(SoundType.METAL).lightLevel(state -> state.getValue(LIT) ? 8 : 0).requiresCorrectTool().destroyTime(1.2f).explosionResistance(6));
        this.powerTranslationKey = powerTranslationKey;
        this.power = power;
        this.capacity = capacity;
        this.range = range;
        this.shapes = rotateShape(shape);
        this.litShapes = litShape == shape ? this.shapes : rotateShape(litShape);
        this.setDefaultState(this.getDefaultState().withProperty(LIT, false).withProperty(FACING, EnumFacing.NORTH));
    }

    private static BlockShape[] rotateShape(BlockShape shape){
        BlockShape[] shapes = new BlockShape[4];
        EnumFacing facing = EnumFacing.NORTH;
        for(int i = 0; i < 4; i++){
            shapes[facing.getHorizontalIndex()] = shape;
            shape = shape.rotate(EnumFacing.Axis.Y);
            facing = facing.rotateY();
        }
        return shapes;
    }

    protected abstract BaseContainerType<GeneratorContainer> getContainerType();

    @Override
    protected InteractionFeedback interact(IBlockState state, World level, BlockPos pos, EntityPlayer player, EnumHand hand, EnumFacing hitSide, Vec3d hitLocation){
        if(!level.isRemote)
            CommonUtils.openContainer(new GeneratorContainer(this.getContainerType(), player, pos));
        return InteractionFeedback.CONSUME;
    }

    @Override
    public void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, this.powerTranslationKey, ItemTooltips.gold(EnergyFormat.formatEnergyPerTick(this.power.get())));
        ItemTooltips.description(info, "wormhole.generator.info.range", ItemTooltips.gold(Integer.toString(this.range.get())));

        NBTTagCompound tag = stack.hasTagCompound() && stack.getTagCompound().hasKey("tileData", Constants.NBT.TAG_COMPOUND) ? stack.getTagCompound().getCompoundTag("tileData") : null;
        int energy = tag == null || tag.hasNoTags() ? 0 : tag.getInteger("energy");
        ItemTooltips.energy(info, energy, this.capacity.get());
    }

    @Override
    public boolean removedByPlayer(IBlockState state, World level, BlockPos pos, EntityPlayer player, boolean willHarvest){
        // The block stays until its drops have been collected, they take the data from the block entity
        return willHarvest || super.removedByPlayer(state, level, pos, player, willHarvest);
    }

    @Override
    public void harvestBlock(World level, EntityPlayer player, BlockPos pos, IBlockState state, @Nullable TileEntity entity, ItemStack tool){
        super.harvestBlock(level, player, pos, state, entity, tool);
        level.setBlockToAir(pos);
    }

    @Override
    public void breakBlock(World level, BlockPos pos, IBlockState state){
        // Only called when the block itself changes, not when the lit state does
        TileEntity entity = level.getTileEntity(pos);
        if(entity instanceof GeneratorBlockEntity)
            ((GeneratorBlockEntity)entity).onBreak();
        super.breakBlock(level, pos, state);
    }

    @Override
    public IBlockState getStateForPlacement(World level, BlockPos pos, EnumFacing facing, float hitX, float hitY, float hitZ, int meta, EntityLivingBase placer, EnumHand hand){
        return this.getDefaultState().withProperty(FACING, placer.getHorizontalFacing().getOpposite());
    }

    @Override
    public IBlockState withRotation(IBlockState state, Rotation rotation){
        return state.withProperty(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public IBlockState withMirror(IBlockState state, Mirror mirror){
        return state.withProperty(FACING, mirror.mirror(state.getValue(FACING)));
    }

    private BlockShape getShape(IBlockState state){
        return (state.getValue(LIT) ? this.litShapes : this.shapes)[state.getValue(FACING).getHorizontalIndex()];
    }

    @Override
    public void addCollisionBoxToList(IBlockState state, World level, BlockPos pos, AxisAlignedBB entityBox, List<AxisAlignedBB> collidingBoxes, @Nullable Entity entity, boolean isActualState){
        this.getShape(state).forEachBox(
            box -> addCollisionBoxToList(pos, entityBox, collidingBoxes, box)
        );
    }

    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess level, BlockPos pos){
        return this.getShape(state).simplify();
    }

    @Override
    protected BlockStateContainer createBlockState(){
        return new BlockStateContainer(this, LIT, FACING);
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(FACING).getHorizontalIndex() + (state.getValue(LIT) ? 4 : 0);
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        return this.getDefaultState().withProperty(FACING, EnumFacing.getHorizontal(meta & 3)).withProperty(LIT, (meta & 4) == 4);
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
        return BlockFaceShape.UNDEFINED;
    }
}
