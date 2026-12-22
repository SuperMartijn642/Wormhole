package com.supermartijn642.wormhole;

import com.mojang.blaze3d.matrix.MatrixStack;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.play.ClientPlayNetHandler;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.settings.ParticleStatus;
import net.minecraft.particles.ParticleTypes;
import net.minecraft.resources.IReloadableResourceManager;
import net.minecraft.resources.IResourceManagerReloadListener;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.RegistryKey;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.shapes.VoxelShape;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.DrawHighlightEvent;
import net.minecraftforge.client.event.ParticleFactoryRegisterEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

import java.util.Random;
import java.util.function.Consumer;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber(value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class WormholeClient {

    public static void register(){
        // Show how much energy items generate in the screens of the generators
        MinecraftForge.EVENT_BUS.addListener((Consumer<ItemTooltipEvent>)e -> GeneratorScreen.addItemTooltip(e.getItemStack(), e.getToolTip()::add));
        // Register the ring for the travel effect
        FMLJavaModLoadingContext.get().getModEventBus().addListener((Consumer<ParticleFactoryRegisterEvent>)e -> ClientUtils.getMinecraft().particleEngine.register(Wormhole.travel_ring_particle, TravelRingParticle.Provider::new));
        // Resource packs can change how the parts of the screens are stretched
        FMLJavaModLoadingContext.get().getModEventBus().addListener((Consumer<FMLClientSetupEvent>)e -> e.enqueueWork(() -> ((IReloadableResourceManager)ClientUtils.getMinecraft().getResourceManager()).registerReloadListener((IResourceManagerReloadListener)manager -> ScreenParts.clearCache())));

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

    public static void openTargetDeviceScreen(Hand hand, BlockPos pos, float yaw){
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
     * Adds a spark coming off an unstable portal. This version has no electric spark, so a tinted critical hit particle takes its place.
     */
    public static void addPortalSpark(double x, double y, double z, double speedX, double speedY, double speedZ, Random random){
        Minecraft minecraft = ClientUtils.getMinecraft();
        // Creating a particle directly skips the particle setting
        ParticleStatus setting = minecraft.options.particles;
        if(setting == ParticleStatus.MINIMAL || (setting == ParticleStatus.DECREASED && random.nextInt(3) == 0))
            return;

        // The critical hit particle moves at 0.4 times the given speed, the spark at 0.25 times
        Particle particle = minecraft.particleEngine.createParticle(ParticleTypes.CRIT, x, y, z, speedX * 0.625, speedY * 0.625, speedZ * 0.625);
        if(particle != null){
            particle.setColor(1, 0.9f, 1);
            particle.setLifetime(random.nextInt(2) + 2);
        }
    }

    /**
     * @return whether the server has the given dimension
     */
    public static boolean doesDimensionExist(RegistryKey<World> dimension){
        ClientPlayNetHandler connection = ClientUtils.getMinecraft().getConnection();
        return connection == null || connection.levels().contains(dimension);
    }

    @SubscribeEvent
    public static void onBlockHighlight(DrawHighlightEvent.HighlightBlock event){
        World level = ClientUtils.getWorld();
        BlockPos generatorPos = event.getTarget().getBlockPos();
        TileEntity entity = level.getBlockEntity(generatorPos);
        if(!(entity instanceof GeneratorBlockEntity))
            return;

        MatrixStack poseStack = event.getMatrix();
        poseStack.pushPose();
        Vector3d playerPos = RenderUtils.getCameraPosition();
        poseStack.translate(-playerPos.x, -playerPos.y, -playerPos.z);

        // Slightly bigger, so the sides don't overlap with those of blocks
        BlockShape area = BlockShape.create(new AxisAlignedBB(generatorPos).inflate(((GeneratorBlockEntity)entity).getEnergyRange() + 0.05));
        // Give each generator its own color, so areas next to each other can be told apart
        Random random = new Random(generatorPos.hashCode());
        float red = random.nextFloat();
        float green = random.nextFloat();
        float blue = random.nextFloat();
        float alpha = 0.3f;
        // This only gets called once per frame, the area comes first so the outlines of the blocks are drawn over it
        RenderUtils.renderShape(poseStack, area, red, green, blue, alpha, true);
        RenderUtils.renderShapeSides(poseStack, area, red, green, blue, alpha, true);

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

        poseStack.popPose();
    }
}
