package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.AdvancementGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeAdvancements;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.critereon.ImpossibleTrigger;
import net.minecraft.resources.ResourceLocation;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class WormholeAdvancementGenerator extends AdvancementGenerator {

    public WormholeAdvancementGenerator(ResourceCache cache){
        super("wormhole", cache);
    }

    @Override
    public void generate(){
        this.awarded(WormholeAdvancements.PORTAL)
            .icon(Wormhole.portal_stabilizer)
            .background(ResourceLocation.fromNamespaceAndPath("minecraft", "block/obsidian"));
        this.awarded(WormholeAdvancements.TRIP)
            .parent("portal")
            .icon(Wormhole.target_device);
        this.advancement("dimensional_core")
            .parent("trip")
            .icon(Wormhole.dimensional_core)
            .hasItemsCriterion("has_dimensional_core", Wormhole.dimensional_core);
        this.awarded(WormholeAdvancements.OTHER_DIMENSION)
            .parent("dimensional_core")
            .icon(Wormhole.advanced_target_device);
        this.advancement("ender_generator")
            .parent("portal")
            .icon(Wormhole.ender_generator)
            .hasItemsCriterion("has_ender_generator", Wormhole.ender_generator);
    }

    private AdvancementBuilder awarded(WormholeAdvancements advancement){
        return this.advancement(advancement.name)
            .criterion(WormholeAdvancements.CRITERION, CriteriaTriggers.IMPOSSIBLE, new ImpossibleTrigger.TriggerInstance());
    }
}
