package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.core.block.BlockProperties;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Material;
import net.minecraft.world.level.material.MaterialColor;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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
    protected InteractionFeedback interact(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, Direction hitSide, Vec3 hitLocation){
        if(!(level.getBlockEntity(pos) instanceof RedstonePortBlockEntity))
            return InteractionFeedback.PASS;
        if(level.isClientSide())
            WormholeClient.openRedstonePortScreen(pos);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos neighborPos, boolean movedByPiston){
        if(!level.isClientSide() && level.getBlockEntity(pos) instanceof RedstonePortBlockEntity entity)
            entity.updateReceivedSignal();
    }

    @Override
    public boolean isSignalSource(BlockState state){
        return true;
    }

    @Override
    public int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction){
        return level.getBlockEntity(pos) instanceof RedstonePortBlockEntity entity ? entity.getEmittedSignal() : 0;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state){
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos){
        return level.getBlockEntity(pos) instanceof RedstonePortBlockEntity entity ? entity.getGivenSignal() : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(ON_PROPERTY);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable BlockGetter level, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.redstone_port.info");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"), ItemTooltips.line("wormhole.redstone_port.usage.configure"));
    }
}
