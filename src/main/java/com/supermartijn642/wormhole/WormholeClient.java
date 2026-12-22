package com.supermartijn642.wormhole;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.gui.WidgetContainerScreen;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.RenderUtils;
import com.supermartijn642.core.util.Pair;
import com.supermartijn642.wormhole.generator.EnderGeneratorRenderer;
import com.supermartijn642.wormhole.generator.GeneratorBlockEntity;
import com.supermartijn642.wormhole.generator.GeneratorScreen;
import com.supermartijn642.wormhole.particle.TravelRingParticle;
import com.supermartijn642.wormhole.portal.screen.PortalScreen;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayRenderer;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayScreen;
import com.supermartijn642.wormhole.redstoneport.RedstonePortScreen;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.state.BlockOutlineRenderState;
import net.minecraft.client.renderer.state.LevelRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber(value = Dist.CLIENT)
public class WormholeClient {

    private static final PoseStack POSE_STACK = new PoseStack();

    public static void register(){
        // Show how much energy items generate in the screens of the generators
        ItemTooltipEvent.BUS.addListener(e -> GeneratorScreen.addItemTooltip(e.getItemStack(), e.getToolTip()::add));
        // Register the ring for the travel effect
        RegisterParticleProvidersEvent.BUS.addListener(e -> e.registerSpriteSet(Wormhole.travel_ring_particle, TravelRingParticle.Provider::new));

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

    @SubscribeEvent
    private static void onBlockHighlightExtract(RenderHighlightEvent.Block event){
        Level level = ClientUtils.getWorld();
        BlockPos generatorPos = event.getTarget().getBlockPos();
        BlockEntity entity = level.getBlockEntity(generatorPos);
        if(!(entity instanceof GeneratorBlockEntity))
            return;

        GeneratorHighlightState state = new GeneratorHighlightState();
        state.pos = generatorPos;
        // Slightly bigger, so the sides don't overlap with those of blocks
        state.area = BlockShape.create(new AABB(generatorPos).inflate(((GeneratorBlockEntity)entity).getEnergyRange() + 0.05));
        for(BlockPos pos : ((GeneratorBlockEntity)entity).getChargingPortalBlocks()){
            VoxelShape shape = level.getBlockState(pos).getBlockSupportShape(level, pos);
            if(!shape.isEmpty())
                state.portalBlockShapes.add(Pair.of(pos, BlockShape.create(shape)));
        }
        for(BlockPos pos : ((GeneratorBlockEntity)entity).getChargingEnergyBlocks()){
            VoxelShape shape = level.getBlockState(pos).getBlockSupportShape(level, pos);
            if(!shape.isEmpty())
                state.energyBlockShapes.add(Pair.of(pos, BlockShape.create(shape)));
        }
        BlockState blockState = level.getBlockState(generatorPos);
        //noinspection deprecation
        BlockOutlineRenderState outlineRenderState = new BlockOutlineRenderState(
            generatorPos,
            ItemBlockRenderTypes.getChunkRenderType(blockState).sortOnUpload(),
            ClientUtils.getMinecraft().options.highContrastBlockOutline().get(),
            blockState.getShape(level, generatorPos, CollisionContext.of(event.getCamera().getEntity()))
        );
        LevelRenderer levelRenderer = event.getLevelRenderer();
        event.setCustomRenderer((source, stack, translucent, levelRenderState) -> onBlockHighlightDraw(outlineRenderState, source, stack, translucent, levelRenderState, levelRenderer, state));
    }

    private static boolean onBlockHighlightDraw(BlockOutlineRenderState outlineRenderState, MultiBufferSource.BufferSource bufferSource, PoseStack poseStack, boolean translucentPass, LevelRenderState levelRenderState, LevelRenderer levelRenderer, GeneratorHighlightState state){
        POSE_STACK.pushPose();
        Vec3 playerPos = levelRenderState.cameraRenderState.pos;
        POSE_STACK.translate(-playerPos.x, -playerPos.y, -playerPos.z);

        for(Pair<BlockPos,BlockShape> block : state.portalBlockShapes){
            POSE_STACK.pushPose();
            BlockPos pos = block.left();
            POSE_STACK.translate(pos.getX(), pos.getY(), pos.getZ());
            RenderUtils.renderShape(POSE_STACK, block.right(), 66 / 255f, 108 / 255f, 245 / 255f, true);
            POSE_STACK.popPose();
        }
        for(Pair<BlockPos,BlockShape> block : state.energyBlockShapes){
            POSE_STACK.pushPose();
            BlockPos pos = block.left();
            POSE_STACK.translate(pos.getX(), pos.getY(), pos.getZ());
            RenderUtils.renderShape(POSE_STACK, block.right(), 242 / 255f, 34 / 255f, 34 / 255f, false);
            POSE_STACK.popPose();
        }

        // This gets called before and after the translucent terrain, drawing the see-through area twice would make it too bright
        if(!translucentPass){
            // Give each generator its own color, so areas next to each other can be told apart
            Random random = new Random(state.pos.hashCode());
            float red = random.nextFloat();
            float green = random.nextFloat();
            float blue = random.nextFloat();
            float alpha = 0.3f;
            RenderUtils.renderShape(POSE_STACK, state.area, red, green, blue, alpha, true);
            RenderUtils.renderShapeSides(POSE_STACK, state.area, red, green, blue, alpha, true);
        }

        POSE_STACK.popPose();

        // Still draw the outline of the generator itself
        BlockOutlineRenderState temp = levelRenderState.blockOutlineRenderState;
        levelRenderState.blockOutlineRenderState = outlineRenderState;
        levelRenderer.renderBlockOutline(bufferSource, poseStack, translucentPass, levelRenderState);
        levelRenderState.blockOutlineRenderState = temp;
        return true;
    }

    private static class GeneratorHighlightState {
        BlockPos pos;
        BlockShape area;
        List<Pair<BlockPos,BlockShape>> portalBlockShapes = new ArrayList<>();
        List<Pair<BlockPos,BlockShape>> energyBlockShapes = new ArrayList<>();
    }
}
