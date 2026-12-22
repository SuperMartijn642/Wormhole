package com.supermartijn642.wormhole;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * Lines shared by the tooltips of all items. Every tooltip says what the item does, then what it contains, and how to use it when shift is held.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class ItemTooltips {

    public static Component gold(String value){
        return TextComponents.string(value).color(ChatFormatting.GOLD).get();
    }

    public static void description(Consumer<Component> info, String translationKey, Object... args){
        info.accept(TextComponents.translation(translationKey, args).color(ChatFormatting.GRAY).get());
    }

    public static void energy(Consumer<Component> info, int energy, int capacity){
        if(capacity > 0)
            info.accept(TextComponents.translation("wormhole.tooltip.energy", gold(EnergyFormat.formatCapacityWithUnit(energy, capacity))).color(ChatFormatting.GRAY).get());
    }

    public static void targets(Consumer<Component> info, int targets, int capacity){
        if(capacity > 0)
            info.accept(TextComponents.translation("wormhole.tooltip.targets", gold(targets + " / " + capacity)).color(ChatFormatting.GRAY).get());
    }

    /**
     * Adds the given lines when shift is held, otherwise adds a hint to hold shift.
     */
    public static void usage(Consumer<Component> info, Component... lines){
        if(!ClientUtils.getMinecraft().hasShiftDown()){
            info.accept(TextComponents.translation("wormhole.tooltip.hold_shift").color(ChatFormatting.DARK_GRAY).get());
            return;
        }
        for(Component line : lines)
            info.accept(TextComponents.fromTextComponent(line).color(ChatFormatting.GRAY).get());
    }

    public static Component line(String translationKey, Object... args){
        return TextComponents.translation(translationKey, args).get();
    }
}
