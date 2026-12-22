package com.supermartijn642.wormhole.portal;

import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalFrameBlock extends PortalGroupBlock {

    public PortalFrameBlock(){
        super(() -> Wormhole.portal_frame_tile);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable BlockGetter level, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, WormholeConfig.requireCorners.get() ? "wormhole.portal_frame.info.corners" : "wormhole.portal_frame.info");
        ItemTooltips.usage(info, ItemTooltips.line("wormhole.portal_frame.usage.place"), ItemTooltips.line("wormhole.portal_frame.usage.screen"));
    }
}
