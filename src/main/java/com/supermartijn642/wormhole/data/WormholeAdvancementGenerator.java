package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.AdvancementGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeAdvancements;
import net.minecraft.advancements.critereon.ImpossibleTrigger;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class WormholeAdvancementGenerator extends AdvancementGenerator {

    public WormholeAdvancementGenerator(ResourceCache cache){
        super("wormhole", cache);
    }

    @Override
    public void generate(){
        // The root 'portal' advancement is in the main resources, as its background needs the full texture path which this generator doesn't accept
        this.awarded(WormholeAdvancements.TRIP)
            .parent("portal")
            .icon(Wormhole.target_device);
        this.advancement("dimensional_core")
            .parent("trip")
            .icon(Wormhole.dimensional_core.asItem())
            .hasItemsCriterion("has_dimensional_core", Wormhole.dimensional_core.asItem());
        this.awarded(WormholeAdvancements.OTHER_DIMENSION)
            .parent("dimensional_core")
            .icon(Wormhole.advanced_target_device);
        this.advancement("ender_generator")
            .parent("portal")
            .icon(Wormhole.ender_generator.asItem())
            .hasItemsCriterion("has_ender_generator", Wormhole.ender_generator.asItem());
    }

    private AdvancementBuilder awarded(WormholeAdvancements advancement){
        return this.advancement(advancement.name)
            .criterion(WormholeAdvancements.CRITERION, new ImpossibleTrigger.Instance());
    }
}
