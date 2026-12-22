package com.supermartijn642.wormhole;

import net.minecraft.advancements.Advancement;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ResourceLocation;

/**
 * The advancements which can't use vanilla's conditions.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public enum WormholeAdvancements {
    PORTAL("portal"), TRIP("trip"), OTHER_DIMENSION("other_dimension");

    public static final String CRITERION = "done";

    public final String name;

    WormholeAdvancements(String name){
        this.name = name;
    }

    public void award(EntityPlayerMP player){
        Advancement advancement = player.getServer().getAdvancementManager().getAdvancement(new ResourceLocation("wormhole", this.name));
        if(advancement != null)
            player.getAdvancements().grantCriterion(advancement, CRITERION);
    }
}
