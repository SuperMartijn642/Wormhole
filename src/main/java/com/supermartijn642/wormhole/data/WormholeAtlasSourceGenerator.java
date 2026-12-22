package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.AtlasSourceGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.screen.ScreenParts;

/**
 * Created 20/01/2023 by SuperMartijn642
 */
public class WormholeAtlasSourceGenerator extends AtlasSourceGenerator {

    public WormholeAtlasSourceGenerator(ResourceCache cache){
        super("wormhole", cache);
    }

    @Override
    public void generate(){
        this.blockAtlas().texturesFromModel("block/coal_generator_lit");
        for(String model : new String[]{"base", "base_on", "ring_outer", "ring_outer_on"})
            this.blockAtlas().texturesFromModel("block/ender_generator/" + model);

        for(String name : ScreenParts.getSpriteNames())
            this.atlas("minecraft", "gui").texture("gui/parts/" + name);
    }
}
