package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.IEnergyCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import com.supermartijn642.wormhole.portal.TargetList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class StabilizerBlock extends PortalGroupBlock {

    public static final BooleanProperty ON_PROPERTY = BooleanProperty.create("on");

    public StabilizerBlock(){
        super(() -> Wormhole.stabilizer_tile);
        this.registerDefaultState(this.defaultBlockState().setValue(ON_PROPERTY, false));
    }

    @Override
    protected InteractionFeedback interact(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, Direction hitSide, Vec3 hitLocation){
        BlockEntity entity = level.getBlockEntity(pos);
        if(entity instanceof StabilizerBlockEntity && !((StabilizerBlockEntity)entity).hasGroup()){
            if(!level.isClientSide())
                ((StabilizerBlockEntity)entity).formPortal(player);
            return InteractionFeedback.SUCCESS;
        }
        return super.interact(state, level, pos, player, hand, hitSide, hitLocation);
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state){
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos){
        return level.getBlockEntity(pos) instanceof IEnergyCellEntity entity ? PortalGroup.getSignalStrength(entity.getEnergyStored(false), entity.getMaxEnergyStored(false)) : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(ON_PROPERTY);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable BlockGetter level, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.portal_stabilizer.info");

        CompoundTag tag = stack.hasTag() && stack.getTag().contains("tileData", Tag.TAG_COMPOUND) ? stack.getTag().getCompound("tileData") : null;
        int energy = tag == null || tag.isEmpty() ? 0 : tag.getInt("energy");
        ItemTooltips.energy(info, energy, WormholeConfig.stabilizerEnergyCapacity.get());
        int targetCapacity = WormholeConfig.stabilizerTargetCapacity.get();
        ItemTooltips.targets(info, TargetList.getTargetCount(tag, targetCapacity), targetCapacity);

        ItemTooltips.usage(info, ItemTooltips.line("wormhole.portal_stabilizer.usage.form"), ItemTooltips.line("wormhole.portal_stabilizer.usage.dye"));
    }
}
