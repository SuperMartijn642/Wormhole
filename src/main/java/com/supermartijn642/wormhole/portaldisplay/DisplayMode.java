package com.supermartijn642.wormhole.portaldisplay;

import net.minecraft.util.IStringSerializable;

import java.util.Locale;

/**
 * What a portal display shows.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public enum DisplayMode implements IStringSerializable {

    COLOR,
    TARGET,
    TARGET_LIST,
    STATUS;

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
