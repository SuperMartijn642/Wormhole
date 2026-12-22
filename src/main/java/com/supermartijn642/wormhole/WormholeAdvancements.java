package com.supermartijn642.wormhole;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Advancements which are given by the mod itself, rather than by one of the game's triggers.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public enum WormholeAdvancements {

    PORTAL("portal"),
    TRIP("trip"),
    OTHER_DIMENSION("other_dimension");

    /**
     * Name of the only criterion of these advancements
     */
    public static final String CRITERION = "done";

    public final String name;

    WormholeAdvancements(String name){
        this.name = name;
    }

    public void award(ServerPlayer player){
        // Data packs may remove the advancement
        AdvancementHolder advancement = player.level().getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath("wormhole", this.name));
        if(advancement != null)
            player.getAdvancements().award(advancement, CRITERION);
    }
}
