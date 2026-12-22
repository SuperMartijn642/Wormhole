package com.supermartijn642.wormhole.generator;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.CustomBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

/**
 * Renders the rings and the pearl of the ender generator. The base is part of the block model.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class EnderGeneratorRenderer implements CustomBlockEntityRenderer<EnderGeneratorBlockEntity> {

    private static final ResourceLocation PEARL_SPRITE = ResourceLocation.withDefaultNamespace("item/ender_pearl");
    /**
     * Height of the point everything turns around
     */
    private static final float CENTER_HEIGHT = 9.5f / 16;
    private static final float PEARL_SIZE = 4.8f / 16;

    private static final ModelResourceLocation OUTER_RING = model("block/ender_generator/ring_outer");
    private static final ModelResourceLocation OUTER_RING_LIT = model("block/ender_generator/ring_outer_on");
    private static final ModelResourceLocation INNER_RING = model("block/ender_generator/ring_inner");
    private static final ModelResourceLocation INNER_RING_LIT = model("block/ender_generator/ring_inner_on");

    private static ModelResourceLocation model(String path){
        // Core Lib registers additional models without a variant on Forge
        return new ModelResourceLocation(ResourceLocation.fromNamespaceAndPath("wormhole", path), "");
    }

    public static void registerModels(ClientRegistrationHandler handler){
        handler.registerModel(OUTER_RING.id());
        handler.registerModel(OUTER_RING_LIT.id());
        handler.registerModel(INNER_RING.id());
        handler.registerModel(INNER_RING_LIT.id());
    }

    @Override
    public void render(EnderGeneratorBlockEntity entity, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int combinedLight, int combinedOverlay){
        BlockState blockState = entity.getBlockState();
        boolean lit = blockState.getValue(GeneratorBlock.LIT);
        float facingAngle = 180 - blockState.getValue(GeneratorBlock.FACING).toYRot();
        float pearlSize = entity.animation.getPearlSize(partialTicks);

        poseStack.pushPose();
        poseStack.translate(0.5f, CENTER_HEIGHT, 0.5f);

        // Rings
        poseStack.pushPose();
        float ringAngle = (float)Math.toRadians(entity.animation.getAngle(partialTicks));
        poseStack.mulPose(new Quaternionf().rotationY((float)Math.toRadians(facingAngle)).rotateX(ringAngle));
        renderRing(bufferSource, poseStack, lit ? OUTER_RING_LIT : OUTER_RING, combinedLight);
        poseStack.mulPose(new Quaternionf().rotationZ(2 * ringAngle));
        renderRing(bufferSource, poseStack, lit ? INNER_RING_LIT : INNER_RING, combinedLight);
        poseStack.popPose();

        // Pearl
        if(pearlSize > 0){
            poseStack.mulPose(ClientUtils.getMinecraft().gameRenderer.getMainCamera().rotation());
            renderPearl(bufferSource, poseStack, pearlSize * PEARL_SIZE / 2, combinedLight);
        }
        poseStack.popPose();
    }

    private static void renderRing(MultiBufferSource bufferSource, PoseStack poseStack, ModelResourceLocation location, int light){
        BakedModel ring = ClientUtils.getMinecraft().getModelManager().getModel(location);
        poseStack.pushPose();
        poseStack.translate(-0.5f, -CENTER_HEIGHT, -0.5f);
        ClientUtils.getBlockRenderer().getModelRenderer().renderModel(poseStack.last(), bufferSource.getBuffer(Sheets.cutoutBlockSheet()), null, ring, 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        poseStack.popPose();
    }

    private static void renderPearl(MultiBufferSource bufferSource, PoseStack poseStack, float radius, int light){
        TextureAtlasSprite sprite = ClientUtils.getMinecraft().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(PEARL_SPRITE);
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityCutout(TextureAtlas.LOCATION_BLOCKS));
        PoseStack.Pose pose = poseStack.last();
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
    }
}
