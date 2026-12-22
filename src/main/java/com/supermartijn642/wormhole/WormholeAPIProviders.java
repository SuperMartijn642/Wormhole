package com.supermartijn642.wormhole;

import net.neoforged.fml.ModLoadingContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

import java.util.function.Consumer;

/**
 * Created 25/03/2023 by SuperMartijn642
 */
public class WormholeAPIProviders {

    public static void registerAPIProviders(){
        ModLoadingContext.get().getActiveContainer().getEventBus().addListener((Consumer<RegisterCapabilitiesEvent>)event -> {
            event.registerBlockEntity(Capabilities.Item.BLOCK, Wormhole.coal_generator_tile, (entity, side) -> entity.getItemCapability());
            event.registerBlockEntity(Capabilities.Item.BLOCK, Wormhole.ender_generator_tile, (entity, side) -> entity.getItemCapability());
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Wormhole.stabilizer_tile, (entity, side) -> entity.energyHandler);
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Wormhole.basic_energy_cell_tile, (entity, side) -> entity.energyHandler);
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Wormhole.advanced_energy_cell_tile, (entity, side) -> entity.energyHandler);
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Wormhole.creative_energy_cell_tile, (entity, side) -> entity.energyHandler);
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Wormhole.coal_generator_tile, (entity, side) -> entity);
            event.registerBlockEntity(Capabilities.Energy.BLOCK, Wormhole.ender_generator_tile, (entity, side) -> entity);
        });
    }
}
