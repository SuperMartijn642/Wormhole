package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroupBlock;
import com.supermartijn642.wormhole.portal.TravelProblem;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.IBlockAccess;

import javax.annotation.Nullable;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class DimensionalCoreBlock extends PortalGroupBlock {

    public static final PropertyBool ON_PROPERTY = PropertyBool.create("on");

    public DimensionalCoreBlock(){
        super(() -> Wormhole.dimensional_core_tile);
        this.setDefaultState(this.getDefaultState().withProperty(ON_PROPERTY, false));
    }

    @Override
    protected BlockStateContainer createBlockState(){
        return new BlockStateContainer(this, ON_PROPERTY);
    }

    @Override
    public int getMetaFromState(IBlockState state){
        return state.getValue(ON_PROPERTY) ? 1 : 0;
    }

    @Override
    public IBlockState getStateFromMeta(int meta){
        return this.getDefaultState().withProperty(ON_PROPERTY, (meta & 1) == 1);
    }

    @Override
    public void appendItemInformation(ItemStack stack, @Nullable IBlockAccess level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, !WormholeConfig.allowInterdimensionalTravel.get() ? TravelProblem.OTHER_DIMENSIONS_DISABLED.getTranslationKey() :
            WormholeConfig.requireDimensionalCore.get() ? "wormhole.dimensional_core.info" : "wormhole.dimensional_core.info.not_required");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.tooltip.place_in_frame"));
    }
}
