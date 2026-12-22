package com.supermartijn642.wormhole;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.gui.BaseContainerType;
import com.supermartijn642.core.item.BaseBlockItem;
import com.supermartijn642.core.item.BaseItem;
import com.supermartijn642.core.item.CreativeItemGroup;
import com.supermartijn642.core.item.ItemProperties;
import com.supermartijn642.core.network.PacketChannel;
import com.supermartijn642.core.network.PacketDirection;
import com.supermartijn642.core.registry.GeneratorRegistrationHandler;
import com.supermartijn642.core.registry.RegistrationHandler;
import com.supermartijn642.core.registry.RegistryEntryAcceptor;
import com.supermartijn642.wormhole.data.*;
import com.supermartijn642.wormhole.energycell.EnergyCellBlock;
import com.supermartijn642.wormhole.energycell.EnergyCellBlockEntity;
import com.supermartijn642.wormhole.energycell.EnergyCellType;
import com.supermartijn642.wormhole.generator.*;
import com.supermartijn642.wormhole.packet.RemoveGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupStatePacket;
import com.supermartijn642.wormhole.packet.UpdateGroupsPacket;
import com.supermartijn642.wormhole.particle.TravelRingParticleType;
import com.supermartijn642.wormhole.portal.PortalFrameBlock;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import com.supermartijn642.wormhole.portal.packets.*;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlock;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlockEntity;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplaySettingsPacket;
import com.supermartijn642.wormhole.redstoneport.RedstonePortBlock;
import com.supermartijn642.wormhole.redstoneport.RedstonePortBlockEntity;
import com.supermartijn642.wormhole.redstoneport.RedstonePortSettingsPacket;
import com.supermartijn642.wormhole.targetcell.TargetCellBlock;
import com.supermartijn642.wormhole.targetcell.TargetCellBlockEntity;
import com.supermartijn642.wormhole.targetcell.TargetCellType;
import com.supermartijn642.wormhole.targetdevice.PortalLink;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import com.supermartijn642.wormhole.targetdevice.packets.*;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Created 7/7/2020 by SuperMartijn642
 */
@Mod("wormhole")
public class Wormhole {

    public static final Logger LOGGER = CommonUtils.getLogger("wormhole");
    public static final PacketChannel CHANNEL = PacketChannel.create("wormhole");

    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal_frame", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static BaseBlock portal_frame;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static BaseBlock portal;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal_stabilizer", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static BaseBlock portal_stabilizer;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "basic_energy_cell", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static EnergyCellBlock basic_energy_cell;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "advanced_energy_cell", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static EnergyCellBlock advanced_energy_cell;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "creative_energy_cell", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static EnergyCellBlock creative_energy_cell;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "target_device", registry = RegistryEntryAcceptor.Registry.ITEMS)
    public static BaseItem target_device;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "advanced_target_device", registry = RegistryEntryAcceptor.Registry.ITEMS)
    public static BaseItem advanced_target_device;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "basic_target_cell", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static TargetCellBlock basic_target_cell;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "advanced_target_cell", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static TargetCellBlock advanced_target_cell;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "coal_generator", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static CoalGeneratorBlock coal_generator;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "ender_generator", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static EnderGeneratorBlock ender_generator;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "dimensional_core", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static DimensionalCoreBlock dimensional_core;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "redstone_port", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static RedstonePortBlock redstone_port;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal_display", registry = RegistryEntryAcceptor.Registry.BLOCKS)
    public static PortalDisplayBlock portal_display;

    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal_frame_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<?> portal_frame_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<?> portal_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "stabilizer_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<StabilizerBlockEntity> stabilizer_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "basic_energy_cell_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<EnergyCellBlockEntity> basic_energy_cell_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "advanced_energy_cell_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<EnergyCellBlockEntity> advanced_energy_cell_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "creative_energy_cell_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<EnergyCellBlockEntity> creative_energy_cell_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "basic_target_cell_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<TargetCellBlockEntity> basic_target_cell_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "advanced_target_cell_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<TargetCellBlockEntity> advanced_target_cell_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "coal_generator_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<CoalGeneratorBlockEntity> coal_generator_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "ender_generator_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<EnderGeneratorBlockEntity> ender_generator_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "dimensional_core_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<DimensionalCoreBlockEntity> dimensional_core_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "redstone_port_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<RedstonePortBlockEntity> redstone_port_tile;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "portal_display_tile", registry = RegistryEntryAcceptor.Registry.BLOCK_ENTITY_TYPES)
    public static BaseBlockEntityType<PortalDisplayBlockEntity> portal_display_tile;

    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "coal_generator_container", registry = RegistryEntryAcceptor.Registry.MENU_TYPES)
    public static BaseContainerType<GeneratorContainer> coal_generator_container;
    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "ender_generator_container", registry = RegistryEntryAcceptor.Registry.MENU_TYPES)
    public static BaseContainerType<GeneratorContainer> ender_generator_container;

    @RegistryEntryAcceptor(namespace = "wormhole", identifier = "travel_ring", registry = RegistryEntryAcceptor.Registry.PARTICLE_TYPES)
    public static TravelRingParticleType travel_ring_particle;

    public static final CreativeItemGroup ITEM_GROUP = CreativeItemGroup.create("wormhole", () -> advanced_target_device).sortAlphabetically();

    public Wormhole(IEventBus eventBus){
        CHANNEL.registerMessage(TargetDeviceAddPacket.class, TargetDeviceAddPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(TargetDeviceMovePacket.class, TargetDeviceMovePacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(TargetDeviceRemovePacket.class, TargetDeviceRemovePacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(TargetDeviceNamePacket.class, TargetDeviceNamePacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalAddTargetPacket.class, PortalAddTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalClearTargetPacket.class, PortalClearTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalMoveTargetPacket.class, PortalMoveTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalNameTargetPacket.class, PortalNameTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(UpdateGroupPacket.class, UpdateGroupPacket::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(UpdateGroupsPacket.class, UpdateGroupsPacket::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(PortalColorTargetPacket.class, PortalColorTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalDeactivatePacket.class, PortalDeactivatePacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalOpenTargetPacket.class, PortalOpenTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalCopyTargetPacket.class, PortalCopyTargetPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(TargetDeviceColorPacket.class, TargetDeviceColorPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(UpdateGroupStatePacket.class, UpdateGroupStatePacket::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(RemoveGroupPacket.class, RemoveGroupPacket::new, PacketDirection.SERVER_TO_CLIENT, true);
        CHANNEL.registerMessage(PortalSettingsPacket.class, PortalSettingsPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(RedstonePortSettingsPacket.class, RedstonePortSettingsPacket::new, PacketDirection.CLIENT_TO_SERVER, true);
        CHANNEL.registerMessage(PortalDisplaySettingsPacket.class, PortalDisplaySettingsPacket::new, PacketDirection.CLIENT_TO_SERVER, true);

        PortalGroupCapability.registerListeners();

        register();
        if(CommonUtils.getEnvironmentSide().isClient())
            WormholeClient.register(eventBus);
        registerGenerators();
    }

    private static void register(){
        RegistrationHandler handler = RegistrationHandler.get("wormhole");

        // Portal frame
        handler.registerBlock("portal_frame", PortalFrameBlock::new);
        handler.registerBlockEntityType("portal_frame_tile", () -> BaseBlockEntityType.create((pos, state) -> new PortalGroupBlockEntity(portal_frame_tile, pos, state), portal_frame));
        handler.registerItem("portal_frame", () -> new BaseBlockItem(portal_frame, ItemProperties.create().group(ITEM_GROUP)));

        // Portal
        handler.registerBlock("portal", PortalBlock::new);
        handler.registerBlockEntityType("portal_tile", () -> BaseBlockEntityType.create(PortalBlockEntity::new, portal));
        handler.registerItem("portal", () -> new BaseBlockItem(portal, ItemProperties.create()));

        // Portal stabilizer
        handler.registerBlock("portal_stabilizer", StabilizerBlock::new);
        handler.registerBlockEntityType("stabilizer_tile", () -> BaseBlockEntityType.create(StabilizerBlockEntity::new, portal_stabilizer));
        handler.registerItem("portal_stabilizer", () -> new BaseBlockItem(portal_stabilizer, ItemProperties.create().group(ITEM_GROUP)));

        // Energy cells
        for(EnergyCellType type : EnergyCellType.values()){
            handler.registerBlock(type.getRegistryName(), () -> new EnergyCellBlock(type));
            handler.registerBlockEntityType(type.getRegistryName() + "_tile", () -> BaseBlockEntityType.create(type::createTile, type.getBlock()));
            handler.registerItem(type.getRegistryName(), () -> new BaseBlockItem(type.getBlock(), ItemProperties.create().group(ITEM_GROUP)));
        }

        // Target cells
        for(TargetCellType type : TargetCellType.values()){
            handler.registerBlock(type.getRegistryName(), () -> new TargetCellBlock(type));
            handler.registerBlockEntityType(type.getRegistryName() + "_tile", () -> BaseBlockEntityType.create(type::createTile, type.getBlock()));
            handler.registerItem(type.getRegistryName(), () -> new BaseBlockItem(type.getBlock(), ItemProperties.create().group(ITEM_GROUP)));
        }

        // Dimensional core
        handler.registerBlock("dimensional_core", DimensionalCoreBlock::new);
        handler.registerBlockEntityType("dimensional_core_tile", () -> BaseBlockEntityType.create(DimensionalCoreBlockEntity::new, dimensional_core));
        handler.registerItem("dimensional_core", () -> new BaseBlockItem(dimensional_core, ItemProperties.create().group(ITEM_GROUP)));

        // Redstone port
        handler.registerBlock("redstone_port", RedstonePortBlock::new);
        handler.registerBlockEntityType("redstone_port_tile", () -> BaseBlockEntityType.create(RedstonePortBlockEntity::new, redstone_port));
        handler.registerItem("redstone_port", () -> new BaseBlockItem(redstone_port, ItemProperties.create().group(ITEM_GROUP)));

        // Portal display
        handler.registerBlock("portal_display", PortalDisplayBlock::new);
        handler.registerBlockEntityType("portal_display_tile", () -> BaseBlockEntityType.create(PortalDisplayBlockEntity::new, portal_display));
        handler.registerItem("portal_display", () -> new BaseBlockItem(portal_display, ItemProperties.create().group(ITEM_GROUP)));

        // Coal generator
        handler.registerBlock("coal_generator", CoalGeneratorBlock::new);
        handler.registerBlockEntityType("coal_generator_tile", () -> BaseBlockEntityType.create(CoalGeneratorBlockEntity::new, coal_generator));
        handler.registerItem("coal_generator", () -> new BaseBlockItem(coal_generator, ItemProperties.create().group(ITEM_GROUP)));
        handler.registerMenuType("coal_generator_container", () -> BaseContainerType.create((container, data) -> data.writeBlockPos(container.getBlockEntityPos()), (player, data) -> new GeneratorContainer(coal_generator_container, player, data.readBlockPos())));
        // Ender generator
        handler.registerBlock("ender_generator", EnderGeneratorBlock::new);
        handler.registerBlockEntityType("ender_generator_tile", () -> BaseBlockEntityType.create(EnderGeneratorBlockEntity::new, ender_generator));
        handler.registerItem("ender_generator", () -> new BaseBlockItem(ender_generator, ItemProperties.create().group(ITEM_GROUP)));
        handler.registerMenuType("ender_generator_container", () -> BaseContainerType.create((container, data) -> data.writeBlockPos(container.getBlockEntityPos()), (player, data) -> new GeneratorContainer(ender_generator_container, player, data.readBlockPos())));

        // Target devices
        handler.registerItem("target_device", () -> new TargetDeviceItem(WormholeConfig.basicDeviceTargetCount));
        handler.registerItem("advanced_target_device", () -> new TargetDeviceItem(WormholeConfig.advancedDeviceTargetCount));
        handler.registerDataComponentType("target_device_targets", TargetDeviceItem.TARGETS);
        handler.registerDataComponentType("target_device_link", PortalLink.COMPONENT);

        // Particles
        handler.registerParticleType("travel_ring", TravelRingParticleType::new);

        // NBT recipe serializer
        handler.registerRecipeSerializer("nbtrecipe", NBTRecipe.SERIALIZER);

        // Register all the api providers
        handler.registerBlockEntityTypeCallback(helper -> WormholeAPIProviders.registerAPIProviders());
    }

    private static void registerGenerators(){
        GeneratorRegistrationHandler handler = GeneratorRegistrationHandler.get("wormhole");
        handler.addGenerator(WormholeModelGenerator::new);
        handler.addGenerator(WormholeBlockStateGenerator::new);
        handler.addGenerator(WormholeLanguageGenerator::new);
        handler.addGenerator(WormholeLootTableGenerator::new);
        handler.addGenerator(WormholeRecipeGenerator::new);
        handler.addGenerator(WormholeTagGenerator::new);
        handler.addGenerator(WormholeAtlasSourceGenerator::new);
        handler.addGenerator(WormholeItemInfoGenerator::new);
        handler.addGenerator(WormholeAdvancementGenerator::new);
    }
}
