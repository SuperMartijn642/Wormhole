package com.supermartijn642.wormhole;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.gui.WidgetContainerScreen;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.RenderUtils;
import com.supermartijn642.wormhole.generator.EnderGeneratorRenderer;
import com.supermartijn642.wormhole.generator.GeneratorBlockEntity;
import com.supermartijn642.wormhole.generator.GeneratorScreen;
import com.supermartijn642.wormhole.particle.TravelRingParticle;
import com.supermartijn642.wormhole.portal.screen.PortalScreen;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayRenderer;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayScreen;
import com.supermartijn642.wormhole.redstoneport.RedstonePortScreen;
import com.supermartijn642.wormhole.screen.ScreenParts;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.SimpleSynchronousResourceReloadListener;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Random;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
public class WormholeClient implements ClientModInitializer {

    @Override
    public void onInitializeClient(){
        WorldRenderEvents.BLOCK_OUTLINE.register(WormholeClient::onBlockHighlight);
        // Show how much energy items generate in the screens of the generators
        ItemTooltipCallback.EVENT.register((stack, context, lines) -> GeneratorScreen.addItemTooltip(stack, lines::add));
        // Register the ring for the travel effect
        ParticleFactoryRegistry.getInstance().register(Wormhole.travel_ring_particle, TravelRingParticle.Provider::new);
        // Resource packs can change how the parts of the screens are stretched
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new SimpleSynchronousResourceReloadListener() {
            @Override
            public ResourceLocation getFabricId(){
                return new ResourceLocation("wormhole", "screen_parts");
            }

            @Override
            public void onResourceManagerReload(ResourceManager manager){
                ScreenParts.clearCache();
            }
        });

        ClientRegistrationHandler handler = ClientRegistrationHandler.get("wormhole");
        // Set translucent render type for the portal
        handler.registerBlockModelTranslucentRenderType(() -> Wormhole.portal);
        // The borders of a display have holes, this version doesn't figure that out from the textures
        handler.registerBlockModelCutoutRenderType(() -> Wormhole.portal_display);
        // Register container screens for the generators
        handler.registerContainerScreen(() -> Wormhole.coal_generator_container, container -> WidgetContainerScreen.of(new GeneratorScreen(), container, false));
        handler.registerContainerScreen(() -> Wormhole.ender_generator_container, container -> WidgetContainerScreen.of(new GeneratorScreen(), container, false));
        // Register renderer for the rings and pearl of ender generators
        EnderGeneratorRenderer.registerModels(handler);
        handler.registerCustomBlockEntityRenderer(() -> Wormhole.ender_generator_tile, new EnderGeneratorRenderer());
        // Register renderer for the content of portal displays
        handler.registerCustomBlockEntityRenderer(() -> Wormhole.portal_display_tile, new PortalDisplayRenderer());
    }

    public static void openTargetDeviceScreen(InteractionHand hand, BlockPos pos, float yaw){
        ClientUtils.displayScreen(WidgetScreen.of(new TargetDeviceScreen(hand, pos, yaw)));
    }

    public static void openPortalScreen(BlockPos pos){
        ClientUtils.displayScreen(WidgetScreen.of(new PortalScreen(pos)));
    }

    public static void openRedstonePortScreen(BlockPos pos){
        ClientUtils.displayScreen(WidgetScreen.of(new RedstonePortScreen(pos)));
    }

    public static void openPortalDisplayScreen(BlockPos pos){
        ClientUtils.displayScreen(WidgetScreen.of(new PortalDisplayScreen(pos)));
    }

    /**
     * @return whether the server has the given dimension
     */
    public static boolean doesDimensionExist(ResourceKey<Level> dimension){
        ClientPacketListener connection = ClientUtils.getMinecraft().getConnection();
        return connection == null || connection.levels().contains(dimension);
    }

    private static boolean onBlockHighlight(WorldRenderContext renderContext, WorldRenderContext.BlockOutlineContext blockOutlineContext){
        Level level = ClientUtils.getWorld();
        BlockPos generatorPos = blockOutlineContext.blockPos();
        BlockEntity entity = level.getBlockEntity(generatorPos);
        if(!(entity instanceof GeneratorBlockEntity))
            return true;

        PoseStack poseStack = renderContext.matrixStack();
        poseStack.pushPose();
        Vec3 playerPos = RenderUtils.getCameraPosition();
        poseStack.translate(-playerPos.x, -playerPos.y, -playerPos.z);

        for(BlockPos pos : ((GeneratorBlockEntity)entity).getChargingPortalBlocks()){
            VoxelShape shape = level.getBlockState(pos).getBlockSupportShape(level, pos);
            if(!shape.isEmpty()){
                poseStack.pushPose();
                poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
                RenderUtils.renderShape(poseStack, BlockShape.create(shape), 66 / 255f, 108 / 255f, 245 / 255f, true);
                poseStack.popPose();
            }
        }
        for(BlockPos pos : ((GeneratorBlockEntity)entity).getChargingEnergyBlocks()){
            VoxelShape shape = level.getBlockState(pos).getBlockSupportShape(level, pos);
            if(!shape.isEmpty()){
                poseStack.pushPose();
                poseStack.translate(pos.getX(), pos.getY(), pos.getZ());
                RenderUtils.renderShape(poseStack, BlockShape.create(shape), 242 / 255f, 34 / 255f, 34 / 255f, false);
                poseStack.popPose();
            }
        }

        // Slightly bigger, so the sides don't overlap with those of blocks
        BlockShape area = BlockShape.create(new AABB(generatorPos).inflate(((GeneratorBlockEntity)entity).getEnergyRange() + 0.05));
        // Give each generator its own color, so areas next to each other can be told apart
        Random random = new Random(generatorPos.hashCode());
        float red = random.nextFloat();
        float green = random.nextFloat();
        float blue = random.nextFloat();
        float alpha = 0.3f;
        RenderUtils.renderShape(poseStack, area, red, green, blue, alpha, true);
        RenderUtils.renderShapeSides(poseStack, area, red, green, blue, alpha, true);

        poseStack.popPose();
        // Still draw the outline of the generator itself
        return true;
    }
}
