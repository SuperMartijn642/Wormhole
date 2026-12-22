package com.supermartijn642.wormhole.portal;

import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public enum PortalSurface implements StringRepresentable {

    NEW,
    CLASSIC;

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
