package com.supermartijn642.wormhole.redstoneport;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * What a redstone port does with the redstone signal it receives.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public enum RedstoneInput implements StringRepresentable {

    NOTHING,
    OPEN_WHILE_POWERED,
    CLOSED_WHILE_POWERED,
    TOGGLE,
    OPEN_TARGET,
    NEXT_TARGET,
    STRENGTH;

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
