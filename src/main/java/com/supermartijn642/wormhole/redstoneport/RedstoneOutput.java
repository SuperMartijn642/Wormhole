package com.supermartijn642.wormhole.redstoneport;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The redstone signal a redstone port gives.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public enum RedstoneOutput implements StringRepresentable {

    NOTHING,
    OPEN,
    TRIP,
    ENERGY,
    TARGET;

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
