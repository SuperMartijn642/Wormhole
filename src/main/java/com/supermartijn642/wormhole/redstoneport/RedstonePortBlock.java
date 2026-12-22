package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.block.material.MaterialColor;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class RedstonePortBlock extends PortalGroupBlock {

    public static final BooleanProperty ON_PROPERTY = BooleanProperty.create("on");

    public RedstonePortBlock(){
        // Not a conductor, else a signal into one side would come out of the other sides
        super(BlockProperties.create(Material.METAL, MaterialColor.COLOR_GRAY).sound(SoundType.METAL).requiresCorrectTool().destroyTime(1.5f).explosionResistance(6).isRedstoneConductor(false), () -> Wormhole.redstone_port_tile);
        this.registerDefaultState(this.defaultBlockState().setValue(ON_PROPERTY, false));
    }

    @Override
    protected InteractionFeedback interact(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, Direction hitSide, Vector3d hitLocation){
        if(!(level.getBlockEntity(pos) instanceof RedstonePortBlockEntity))
            return InteractionFeedback.PASS;
        if(level.isClientSide())
            WormholeClient.openRedstonePortScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public void neighborChanged(BlockState state, World level, BlockPos pos, Block block, BlockPos neighborPos, boolean movedByPiston){
        if(level.isClientSide())
            return;
        TileEntity entity = level.getBlockEntity(pos);
        if(entity instanceof RedstonePortBlockEntity)
            ((RedstonePortBlockEntity)entity).updateReceivedSignal();
    }

    @Override
    public boolean isSignalSource(BlockState state){
        return true;
    }

    @Override
    public int getSignal(BlockState state, IBlockReader level, BlockPos pos, Direction direction){
        TileEntity entity = level.getBlockEntity(pos);
        return entity instanceof RedstonePortBlockEntity ? ((RedstonePortBlockEntity)entity).getEmittedSignal() : 0;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state){
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, World level, BlockPos pos){
        TileEntity entity = level.getBlockEntity(pos);
        return entity instanceof RedstonePortBlockEntity ? ((RedstonePortBlockEntity)entity).getGivenSignal() : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block,BlockState> builder){
        builder.add(ON_PROPERTY);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockReader level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.redstone_port.info");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"), ItemTooltips.line("wormhole.redstone_port.usage.configure"));
    }
}
