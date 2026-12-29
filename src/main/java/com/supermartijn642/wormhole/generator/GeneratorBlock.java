package com.supermartijn642.wormhole.generator;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.block.EntityHoldingBlock;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.wormhole.ItemTooltips;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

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
    protected GeneratorBlock(MapColor color, BlockShape shape, BlockShape litShape, String powerTranslationKey, Supplier<Integer> power, Supplier<Integer> capacity, Supplier<Integer> range){
        super(true, BlockProperties.create().mapColor(color).sound(SoundType.METAL).lightLevel(state -> state.getValue(LIT) ? 8 : 0).requiresCorrectTool().destroyTime(1.2f).explosionResistance(6));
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

    /**
     * @return the translation key for how far a generator reaches, with the range as argument
     */
    static String getRangeTranslationKey(int range){
        return range == 1 ? "wormhole.generator.info.range.one" : "wormhole.generator.info.range";
    }

    protected abstract BaseContainerType<GeneratorContainer> getContainerType();

    @Override
    protected InteractionFeedback interact(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, Direction hitSide, Vec3 hitLocation){
        if(!level.isClientSide)
            CommonUtils.openContainer(new GeneratorContainer(this.getContainerType(), player, pos));
        return InteractionFeedback.CONSUME;
    }

    @Override
    protected void appendItemInformation(ItemStack stack, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, this.powerTranslationKey, ItemTooltips.gold(EnergyFormat.formatEnergyPerTick(this.power.get())));
        ItemTooltips.description(info, getRangeTranslationKey(this.range.get()), ItemTooltips.gold(Integer.toString(this.range.get())));

        CompoundTag tag = stack.get(BaseBlock.TILE_DATA);
        int energy = tag == null || tag.isEmpty() ? 0 : tag.getInt("energy");
        ItemTooltips.energy(info, energy, this.capacity.get());
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving){
        if(state.getBlock() != newState.getBlock() && level.getBlockEntity(pos) instanceof GeneratorBlockEntity entity)
            entity.onBreak();
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context){
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation){
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror){
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context){
        return (state.getValue(LIT) ? this.litShapes : this.shapes)[state.getValue(FACING).get2DDataValue()].getUnderlying();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(LIT, FACING);
    }
}
