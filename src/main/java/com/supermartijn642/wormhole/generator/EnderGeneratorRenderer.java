package com.supermartijn642.wormhole.generator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.CustomBlockEntityRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.model.BlockStateModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/**
 * Renders the rings and the pearl of the ender generator. The base is part of the block model.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class EnderGeneratorRenderer implements CustomBlockEntityRenderer<EnderGeneratorBlockEntity,EnderGeneratorRenderer.State> {

    private static final ResourceLocation PEARL_SPRITE = ResourceLocation.withDefaultNamespace("item/ender_pearl");
    /**
     * Height of the point everything turns around
     */
    private static final float CENTER_HEIGHT = 9.5f / 16;
    private static final float PEARL_SIZE = 4.8f / 16;

    private static BlockStateModel outerRing, outerRingLit, innerRing, innerRingLit;

    public static void registerModels(ClientRegistrationHandler handler){
        handler.registerBlockModelConsumer("block/ender_generator/ring_outer", model -> outerRing = model);
        handler.registerBlockModelConsumer("block/ender_generator/ring_outer_on", model -> outerRingLit = model);
        handler.registerBlockModelConsumer("block/ender_generator/ring_inner", model -> innerRing = model);
        handler.registerBlockModelConsumer("block/ender_generator/ring_inner_on", model -> innerRingLit = model);
    }

    @Override
    public State createStateHolder(){
        return new State();
    }

    @Override
    public void updateState(State state, EnderGeneratorBlockEntity entity, UpdateContext context){
        BlockState blockState = entity.getBlockState();
        boolean lit = blockState.getValue(GeneratorBlock.LIT);
        state.outerRing = lit ? outerRingLit : outerRing;
        state.innerRing = lit ? innerRingLit : innerRing;
        state.facingAngle = 180 - blockState.getValue(GeneratorBlock.FACING).toYRot();
        state.ringAngle = entity.animation.getAngle(context.partialTicks());
        state.pearlSize = entity.animation.getPearlSize(context.partialTicks());
    }

    @Override
    public void submit(SubmitNodeCollector output, State state, RenderContext context){
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(0.5f, CENTER_HEIGHT, 0.5f);

        // Rings
        poseStack.pushPose();
        float ringAngle = (float)Math.toRadians(state.ringAngle);
        poseStack.mulPose(new Quaternionf().rotationY((float)Math.toRadians(state.facingAngle)).rotateX(ringAngle));
        submitRing(output, poseStack, state.outerRing, context);
        poseStack.mulPose(new Quaternionf().rotationZ(2 * ringAngle));
        submitRing(output, poseStack, state.innerRing, context);
        poseStack.popPose();

        // Pearl
        if(state.pearlSize > 0){
            poseStack.mulPose(context.cameraRenderState().orientation);
            submitPearl(output, poseStack, state.pearlSize * PEARL_SIZE / 2, context.packedLight());
        }
        poseStack.popPose();
    }

    private static void submitRing(SubmitNodeCollector output, PoseStack poseStack, BlockStateModel ring, RenderContext context){
        poseStack.pushPose();
        poseStack.translate(-0.5f, -CENTER_HEIGHT, -0.5f);
        output.submitBlockModel(poseStack, Sheets.cutoutBlockSheet(), ring, 1, 1, 1, context.packedLight(), OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();
    }

    private static void submitPearl(SubmitNodeCollector output, PoseStack poseStack, float radius, int light){
        TextureAtlasSprite sprite = ClientUtils.getMinecraft().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS).getSprite(PEARL_SPRITE);
        output.submitCustomGeometry(poseStack, RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS), (pose, buffer) -> {
            for(int corner = 0; corner < 4; corner++){
                boolean right = corner == 1 || corner == 2, top = corner == 2 || corner == 3;
                buffer.addVertex(pose, right ? radius : -radius, top ? radius : -radius, 0)
                    .setColor(0xffffffff)
                    .setUv(sprite.getU(right ? 1 : 0), sprite.getV(top ? 0 : 1))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    // Same brightness from all sides
                    .setNormal(0, 1, 0);
            }
        });
    }

    public static class State {
        BlockStateModel outerRing, innerRing;
        float facingAngle, ringAngle, pearlSize;
    }
}
