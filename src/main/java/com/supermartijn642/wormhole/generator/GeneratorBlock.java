package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.wormhole.ItemTooltips;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.BlockItemUseContext;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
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
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import javax.annotation.Nullable;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public abstract class GeneratorBlock extends BaseBlock implements EntityHoldingBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;

    private final BlockShape[] shapes, litShapes;
    private final String powerTranslationKey;
    private final Supplier<Integer> power, capacity, range;

    /**
     * @param shape               shape of the block when facing north
     * @param litShape            shape of the block when facing north whilst it is generating
     * @param powerTranslationKey description of the generator, with its power as argument
     */
    protected GeneratorBlock(MaterialColor color, BlockShape shape, BlockShape litShape, String powerTranslationKey, Supplier<Integer> power, Supplier<Integer> capacity, Supplier<Integer> range){
        super(true, BlockProperties.create(Material.METAL, color).sound(SoundType.METAL).lightLevel(state -> state.getValue(LIT) ? 8 : 0).requiresCorrectTool().destroyTime(1.2f).explosionResistance(6));
        this.powerTranslationKey = powerTranslationKey;
        this.power = power;
        this.capacity = capacity;
        this.range = range;
        this.shapes = rotateShape(shape);
        this.litShapes = litShape == shape ? this.shapes : rotateShape(litShape);
        this.registerDefaultState(this.defaultBlockState().setValue(LIT, false).setValue(FACING, Direction.NORTH));
    }

    private static BlockShape[] rotateShape(BlockShape shape){
        BlockShape[] shapes = new BlockShape[4];
        Direction facing = Direction.NORTH;
        for(int i = 0; i < 4; i++){
            shapes[facing.get2DDataValue()] = shape;
            shape = shape.rotate(Direction.Axis.Y);
            facing = facing.getClockWise();
        }
        return shapes;
    }

    protected abstract BaseContainerType<GeneratorContainer> getContainerType();

    @Override
    protected InteractionFeedback interact(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, Direction hitSide, Vector3d hitLocation){
        if(!level.isClientSide)
            CommonUtils.openContainer(new GeneratorContainer(this.getContainerType(), player, pos));
        return InteractionFeedback.CONSUME;
    }

    @Override
    public void appendItemInformation(ItemStack stack, @Nullable IBlockReader level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, this.powerTranslationKey, ItemTooltips.gold(EnergyFormat.formatEnergyPerTick(this.power.get())));
        ItemTooltips.description(info, "wormhole.generator.info.range", ItemTooltips.gold(Integer.toString(this.range.get())));

        CompoundNBT tag = stack.hasTag() && stack.getTag().contains("tileData", Constants.NBT.TAG_COMPOUND) ? stack.getTag().getCompound("tileData") : null;
        int energy = tag == null || tag.isEmpty() ? 0 : tag.getInt("energy");
        ItemTooltips.energy(info, energy, this.capacity.get());
    }

    @Override
    public void onRemove(BlockState state, World level, BlockPos pos, BlockState newState, boolean isMoving){
        if(state.getBlock() != newState.getBlock()){
            TileEntity entity = level.getBlockEntity(pos);
            if(entity instanceof GeneratorBlockEntity)
                ((GeneratorBlockEntity)entity).onBreak();
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public BlockState getStateForPlacement(BlockItemUseContext context){
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation){
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror){
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, IBlockReader level, BlockPos pos, ISelectionContext context){
        return (state.getValue(LIT) ? this.litShapes : this.shapes)[state.getValue(FACING).get2DDataValue()].getUnderlying();
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block,BlockState> builder){
        builder.add(LIT, FACING);
    }
}
