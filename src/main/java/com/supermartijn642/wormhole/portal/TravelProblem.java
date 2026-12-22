package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.TextComponents;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;

import java.util.Locale;

/**
 * Reasons why a portal can't be opened to a target, or why nothing can travel through it.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public enum TravelProblem {

    NOT_ENOUGH_ENERGY,
    TARGET_BLOCKED,
    OTHER_DIMENSIONS_DISABLED,
    NO_DIMENSIONAL_CORE,
    UNKNOWN_DIMENSION;

    public String getTranslationKey(){
        return "wormhole.portal.problem." + this.name().toLowerCase(Locale.ROOT);
    }

    public ITextComponent getMessage(){
        return TextComponents.translation(this.getTranslationKey()).color(TextFormatting.RED).get();
    }
}
