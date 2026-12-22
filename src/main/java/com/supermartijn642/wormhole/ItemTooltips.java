package com.supermartijn642.wormhole;

import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;

import java.util.function.Consumer;

/**
 * Lines shared by the tooltips of all items. Every tooltip says what the item does, then what it contains, and how to use it when shift is held.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class ItemTooltips {

    public static ITextComponent gold(String value){
        return TextComponents.string(value).color(TextFormatting.GOLD).get();
    }

    public static void description(Consumer<ITextComponent> info, String translationKey, Object... args){
        info.accept(TextComponents.translation(translationKey, args).color(TextFormatting.GRAY).get());
    }

    public static void energy(Consumer<ITextComponent> info, int energy, int capacity){
        if(capacity > 0)
            info.accept(TextComponents.translation("wormhole.tooltip.energy", gold(EnergyFormat.formatCapacityWithUnit(energy, capacity))).color(TextFormatting.GRAY).get());
    }

    public static void targets(Consumer<ITextComponent> info, int targets, int capacity){
        if(capacity > 0)
            info.accept(TextComponents.translation("wormhole.tooltip.targets", gold(targets + " / " + capacity)).color(TextFormatting.GRAY).get());
    }

    /**
     * Adds the given lines when shift is held, otherwise adds a hint to hold shift.
     */
    public static void usage(Consumer<ITextComponent> info, ITextComponent... lines){
        if(!GuiScreen.isShiftKeyDown()){
            info.accept(TextComponents.translation("wormhole.tooltip.hold_shift").color(TextFormatting.DARK_GRAY).get());
            return;
        }
        for(ITextComponent line : lines)
            info.accept(TextComponents.fromTextComponent(line).color(TextFormatting.GRAY).get());
    }

    public static ITextComponent line(String translationKey, Object... args){
        return TextComponents.translation(translationKey, args).get();
    }
}
