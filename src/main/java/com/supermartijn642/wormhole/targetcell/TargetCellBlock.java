package com.supermartijn642.wormhole.targetcell;

import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.portal.ITargetCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import com.supermartijn642.wormhole.portal.TargetList;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Created 11/16/2020 by SuperMartijn642
 */
public class TargetCellBlock extends PortalGroupBlock {

    public static final IntegerProperty VISUAL_TARGETS;

    static{
        int maxCapacity = 0;
        for(TargetCellType type : TargetCellType.values()){
            if(type.getVisualCapacity() > maxCapacity)
                maxCapacity = type.getVisualCapacity();
        }
        VISUAL_TARGETS = IntegerProperty.create("targets", 0, maxCapacity);
    }

    private final TargetCellType type;

    public TargetCellBlock(TargetCellType type){
        super(type::getBlockEntityType);
        this.type = type;
        this.registerDefaultState(this.defaultBlockState().setValue(VISUAL_TARGETS, 0));
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable BlockGetter level, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.target_cell.info");

        CompoundTag tag = stack.hasTag() && stack.getTag().contains("tileData", Tag.TAG_COMPOUND) ? stack.getTag().getCompound("tileData") : null;
        int targetCapacity = this.type.getCapacity();
        ItemTooltips.targets(info, TargetList.getTargetCount(tag, targetCapacity), targetCapacity);

        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"));
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state){
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos){
        return level.getBlockEntity(pos) instanceof ITargetCellEntity entity ? PortalGroup.getSignalStrength(entity.getNonNullTargetCount(), entity.getTargetCapacity()) : 0;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(VISUAL_TARGETS);
    }
}
