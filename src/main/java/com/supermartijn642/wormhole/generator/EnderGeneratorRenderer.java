package com.supermartijn642.wormhole.generator;

import com.mojang.blaze3d.platform.GlStateManager;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.CustomBlockEntityRenderer;
import net.minecraft.block.BlockState;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.texture.AtlasTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.Direction;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

import java.util.List;
import java.util.Random;

/**
 * Renders the rings and the pearl of the ender generator. The base is part of the block model.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class EnderGeneratorRenderer implements CustomBlockEntityRenderer<EnderGeneratorBlockEntity> {

    private static final ResourceLocation PEARL_SPRITE = new ResourceLocation("minecraft", "item/ender_pearl");
    /**
     * Height of the point everything turns around
     */
    private static final float CENTER_HEIGHT = 9.5f / 16;
    private static final float PEARL_SIZE = 4.8f / 16;

    private static final ResourceLocation OUTER_RING = new ResourceLocation("wormhole", "block/ender_generator/ring_outer");
    private static final ResourceLocation OUTER_RING_LIT = new ResourceLocation("wormhole", "block/ender_generator/ring_outer_on");
    private static final ResourceLocation INNER_RING = new ResourceLocation("wormhole", "block/ender_generator/ring_inner");
    private static final ResourceLocation INNER_RING_LIT = new ResourceLocation("wormhole", "block/ender_generator/ring_inner_on");

    public static void registerModels(ClientRegistrationHandler handler){
        handler.registerModel(OUTER_RING);
        handler.registerModel(OUTER_RING_LIT);
        handler.registerModel(INNER_RING);
        handler.registerModel(INNER_RING_LIT);
    }

    @Override
    public void render(EnderGeneratorBlockEntity entity, float partialTicks, int combinedOverlay){
        BlockState blockState = entity.getBlockState();
        boolean lit = blockState.getValue(GeneratorBlock.LIT);
        float facingAngle = 180 - blockState.getValue(GeneratorBlock.FACING).toYRot();
        float pearlSize = entity.animation.getPearlSize(partialTicks);

        ClientUtils.getTextureManager().bind(AtlasTexture.LOCATION_BLOCKS);
        GlStateManager.pushMatrix();
        GlStateManager.translatef(0.5f, CENTER_HEIGHT, 0.5f);

        // Rings
        GlStateManager.pushMatrix();
        float ringAngle = entity.animation.getAngle(partialTicks);
        GlStateManager.rotatef(facingAngle, 0, 1, 0);
        GlStateManager.rotatef(ringAngle, 1, 0, 0);
        renderRing(lit ? OUTER_RING_LIT : OUTER_RING);
        GlStateManager.rotatef(2 * ringAngle, 0, 0, 1);
        renderRing(lit ? INNER_RING_LIT : INNER_RING);
        GlStateManager.popMatrix();

        // Pearl
        if(pearlSize > 0){
            // Turn towards the camera
            ActiveRenderInfo camera = ClientUtils.getMinecraft().gameRenderer.getMainCamera();
            GlStateManager.rotatef(-camera.getYRot(), 0, 1, 0);
            GlStateManager.rotatef(camera.getXRot(), 1, 0, 0);
            GlStateManager.rotatef(180, 0, 1, 0);
            renderPearl(pearlSize * PEARL_SIZE / 2);
        }
        GlStateManager.popMatrix();
    }

    private static void renderRing(ResourceLocation location){
        IBakedModel ring = ClientUtils.getMinecraft().getModelManager().getModel(location);
        GlStateManager.pushMatrix();
        GlStateManager.translatef(-0.5f, -CENTER_HEIGHT, -0.5f);
        // Not through the block model renderer, as that replaces the normals of the turned elements
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK_NORMALS);
        Random random = new Random();
        for(Direction direction : Direction.values()){
            random.setSeed(42);
            addQuads(buffer, ring.getQuads(null, direction, random));
        }
        random.setSeed(42);
        addQuads(buffer, ring.getQuads(null, null, random));
        tessellator.end();
        GlStateManager.popMatrix();
    }

    private static void addQuads(BufferBuilder buffer, List<BakedQuad> quads){
        for(BakedQuad quad : quads)
            buffer.putBulkData(quad.getVertices());
    }

    private static void renderPearl(float radius){
        TextureAtlasSprite sprite = ClientUtils.getMinecraft().getTextureAtlas().getSprite(PEARL_SPRITE);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        // Same brightness from all sides, only the light of the block applies
        GlStateManager.disableLighting();
        GlStateManager.enableAlphaTest();
        GlStateManager.color4f(1, 1, 1, 1);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        for(int corner = 0; corner < 4; corner++){
            boolean right = corner == 1 || corner == 2, top = corner == 2 || corner == 3;
            buffer.vertex(right ? radius : -radius, top ? radius : -radius, 0)
                .uv(sprite.getU(right ? 16 : 0), sprite.getV(top ? 0 : 16))
                .endVertex();
        }
        tessellator.end();
        if(lighting)
            GlStateManager.enableLighting();
        if(!alphaTest)
            GlStateManager.disableAlphaTest();
    }
}
