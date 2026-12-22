package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import com.supermartijn642.wormhole.portal.TravelProblem;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.state.BooleanProperty;
import net.minecraft.state.StateContainer;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockReader;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class DimensionalCoreBlock extends PortalGroupBlock {

    public static final BooleanProperty ON_PROPERTY = BooleanProperty.create("on");

    public DimensionalCoreBlock(){
        super(() -> Wormhole.dimensional_core_tile);
        this.registerDefaultState(this.defaultBlockState().setValue(ON_PROPERTY, false));
    }

    @Override
    protected void createBlockStateDefinition(StateContainer.Builder<Block,BlockState> builder){
        builder.add(ON_PROPERTY);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockReader level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, !WormholeConfig.allowInterdimensionalTravel.get() ? TravelProblem.OTHER_DIMENSIONS_DISABLED.getTranslationKey() :
            WormholeConfig.requireDimensionalCore.get() ? "wormhole.dimensional_core.info" : "wormhole.dimensional_core.info.not_required");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"));
    }
}
