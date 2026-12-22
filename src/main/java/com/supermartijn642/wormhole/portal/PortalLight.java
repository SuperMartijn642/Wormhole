package com.supermartijn642.wormhole.portal;

import net.minecraft.util.IStringSerializable;

import java.util.Locale;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public enum PortalLight implements IStringSerializable {

    BRIGHT(11),
    DIM(5),
    OFF(0);

    private final int level;

    PortalLight(int level){
        this.level = level;
    }

    public int getLightLevel(){
        return this.level;
    }

    @Override
    public String getSerializedName(){
        return this.name().toLowerCase(Locale.ROOT);
    }
}
