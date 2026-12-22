package com.supermartijn642.wormhole.portal.screen;

import com.mojang.blaze3d.platform.GlStateManager;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.render.TextureAtlases;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.energycell.EnergyCellBlock;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.targetcell.TargetCellBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.Vector3f;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.model.data.EmptyModelData;
import net.minecraftforge.client.model.data.IModelData;
import net.minecraftforge.client.model.pipeline.LightUtil;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.List;
import java.util.Random;

/**
 * Created 11/24/2020 by SuperMartijn642
 */
public class PortalRendererHelper {

    /**
     * @param pitch rotation around the horizontal axis in radians
     * @param yaw   rotation around the vertical axis in radians
     */
    public static void drawPortal(PortalShape shape, float x, float y, float width, float height, float pitch, float yaw){ // TODO fix transparency
        World level = ClientUtils.getWorld();
        float scale = Math.min(width, height) / ((float)shape.span + 1);
        Vector3f center = new Vector3f(
            (shape.maxCorner.getX() + shape.minCorner.getX()) / 2f,
            (shape.maxCorner.getY() + shape.minCorner.getY()) / 2f,
            (shape.maxCorner.getZ() + shape.minCorner.getZ()) / 2f
        );

        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean rescaleNormal = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);

        // The same light as items in screens get, it has to be set up before the preview is scaled and rotated
        RenderHelper.turnOnGui();

        GlStateManager.pushMatrix();
        GlStateManager.translated(x + width / 2, y + height / 2, 350);
        GlStateManager.scalef(scale, -scale, scale);

        ScreenUtils.bindTexture(TextureAtlases.getBlocks());
        ClientUtils.getTextureManager().getTexture(TextureAtlases.getBlocks()).pushFilter(false, false);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableDepthTest();
        // Without culling the back faces of the portal blocks show through
        GlStateManager.enableCull();
        GlStateManager.enableAlphaTest();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.enableBlend();
        GlStateManager.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color4f(1, 1, 1, 1);

        GlStateManager.rotated(Math.toDegrees(pitch), 1, 0, 0);
        GlStateManager.rotated(Math.toDegrees(yaw), 0, 1, 0);
        GlStateManager.translated(-center.x(), -center.y(), -center.z());

        // The frame goes first, so it shows through the portal surface
        for(BlockPos pos : shape.frame)
            renderBlock(level, pos, true);
        for(BlockPos pos : shape.area){
            if(!level.isEmptyBlock(pos)){
                renderBlock(level, pos, level.getBlockState(pos).getBlock() instanceof PortalBlock);
                renderBlockEntity(level, pos);
            }
        }

        ScreenUtils.bindTexture(TextureAtlases.getBlocks());
        ClientUtils.getTextureManager().getTexture(TextureAtlases.getBlocks()).popFilter();
        GlStateManager.popMatrix();

        if(!rescaleNormal)
            GlStateManager.disableRescaleNormal();
        if(!depthTest)
            GlStateManager.disableDepthTest();
        if(!cull)
            GlStateManager.disableCull();
        if(!alphaTest)
            GlStateManager.disableAlphaTest();
        if(!blend)
            GlStateManager.disableBlend();
        if(lighting)
            RenderHelper.turnOnGui();
        else
            RenderHelper.turnOff();
    }

    private static void renderBlock(World level, BlockPos pos, boolean valid){
        BlockState state = level.getBlockState(pos);
        if(!(state.getBlock() instanceof EnergyCellBlock) && !(state.getBlock() instanceof TargetCellBlock) && state.getRenderShape() != BlockRenderType.MODEL)
            return;

        TileEntity entity = level.getBlockEntity(pos);

        IBakedModel model = ClientUtils.getBlockRenderer().getBlockModel(state);
        IModelData modelData = entity == null ? EmptyModelData.INSTANCE : entity.getModelData();
        modelData = model.getModelData(level, pos, state, modelData);

        GlStateManager.pushMatrix();
        // Block entities are rendered from half a block before their position, the blocks have to line up with them
        GlStateManager.translated(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5);

        // Block entity renderers may have bound another texture
        ScreenUtils.bindTexture(TextureAtlases.getBlocks());
        renderModel(model, state, modelData, valid);

        GlStateManager.popMatrix();
    }

    private static void renderModel(IBakedModel model, BlockState state, IModelData modelData, boolean valid){
        Random random = new Random();

        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuilder();
        // The quads have normals, which the light needs
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.BLOCK_NORMALS);

        for(Direction direction : Direction.values()){
            random.setSeed(42L);
            renderQuads(buffer, model.getQuads(state, direction, random, modelData), valid);
        }

        random.setSeed(42L);
        renderQuads(buffer, model.getQuads(state, null, random, modelData), valid);

        tessellator.end();
    }

    private static void renderQuads(BufferBuilder buffer, List<BakedQuad> quads, boolean valid){
        for(BakedQuad bakedquad : quads)
            LightUtil.renderQuadColor(buffer, bakedquad, valid ? 0xFFFFFFFF : 0xCCFF8080);
    }

    private static void renderBlockEntity(World level, BlockPos pos){
        TileEntity entity = level.getBlockEntity(pos);
        if(entity == null)
            return;

        TileEntityRenderer<TileEntity> renderer = TileEntityRendererDispatcher.instance.getRenderer(entity);
        if(renderer == null)
            return;

        GlStateManager.pushMatrix();
        GlStateManager.translated(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5);

        renderer.render(entity, 0, 0, 0, ClientUtils.getMinecraft().getFrameTime(), -1);

        GlStateManager.popMatrix();
    }
}
