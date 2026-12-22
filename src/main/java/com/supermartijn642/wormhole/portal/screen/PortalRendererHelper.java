package com.supermartijn642.wormhole.portal.screen;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.render.TextureAtlases;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.energycell.EnergyCellBlock;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.targetcell.TargetCellBlock;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumBlockRenderType;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.model.pipeline.LightUtil;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import java.util.List;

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
        float centerX = (shape.maxCorner.getX() + shape.minCorner.getX()) / 2f;
        float centerY = (shape.maxCorner.getY() + shape.minCorner.getY()) / 2f;
        float centerZ = (shape.maxCorner.getZ() + shape.minCorner.getZ()) / 2f;

        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean rescaleNormal = GL11.glIsEnabled(GL12.GL_RESCALE_NORMAL);

        // The same light as items in screens get, it has to be set up before the preview is scaled and rotated
        RenderHelper.enableGUIStandardItemLighting();

        GlStateManager.pushMatrix();
        GlStateManager.translate(x + width / 2, y + height / 2, 350);
        GlStateManager.scale(scale, -scale, scale);

        ScreenUtils.bindTexture(TextureAtlases.getBlocks());
        ClientUtils.getTextureManager().getTexture(TextureAtlases.getBlocks()).setBlurMipmap(false, false);
        GlStateManager.enableRescaleNormal();
        GlStateManager.enableDepth();
        // Without culling the back faces of the portal blocks show through
        GlStateManager.enableCull();
        GlStateManager.enableAlpha();
        GlStateManager.alphaFunc(516, 0.1F);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        GlStateManager.color(1, 1, 1, 1);

        GlStateManager.rotate((float)Math.toDegrees(pitch), 1, 0, 0);
        GlStateManager.rotate((float)Math.toDegrees(yaw), 0, 1, 0);
        GlStateManager.translate(-centerX, -centerY, -centerZ);

        // The frame goes first, so it shows through the portal surface
        for(BlockPos pos : shape.frame)
            renderBlock(level, pos, true);
        for(BlockPos pos : shape.area){
            if(!level.isAirBlock(pos)){
                renderBlock(level, pos, level.getBlockState(pos).getBlock() instanceof PortalBlock);
                renderBlockEntity(level, pos);
            }
        }

        ScreenUtils.bindTexture(TextureAtlases.getBlocks());
        ClientUtils.getTextureManager().getTexture(TextureAtlases.getBlocks()).restoreLastBlurMipmap();
        GlStateManager.popMatrix();

        if(!rescaleNormal)
            GlStateManager.disableRescaleNormal();
        if(!depthTest)
            GlStateManager.disableDepth();
        if(!cull)
            GlStateManager.disableCull();
        if(!alphaTest)
            GlStateManager.disableAlpha();
        if(!blend)
            GlStateManager.disableBlend();
        if(lighting)
            RenderHelper.enableGUIStandardItemLighting();
        else
            RenderHelper.disableStandardItemLighting();
    }

    private static void renderBlock(World level, BlockPos pos, boolean valid){
        IBlockState state = level.getBlockState(pos);
        if(!(state.getBlock() instanceof EnergyCellBlock) && !(state.getBlock() instanceof TargetCellBlock) && state.getRenderType() != EnumBlockRenderType.MODEL)
            return;

        // The actual state picks the model, the extended state carries what the model needs from the world
        state = state.getActualState(level, pos);
        IBakedModel model = ClientUtils.getBlockRenderer().getModelForState(state);
        state = state.getBlock().getExtendedState(state, level, pos);

        GlStateManager.pushMatrix();
        // Block entities are rendered from half a block before their position, the blocks have to line up with them
        GlStateManager.translate(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5);

        // Block entity renderers may have bound another texture
        ScreenUtils.bindTexture(TextureAtlases.getBlocks());
        renderModel(model, state, valid);

        GlStateManager.popMatrix();
    }

    private static void renderModel(IBakedModel model, IBlockState state, boolean valid){
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        // The quads have normals, which the light needs
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.ITEM);

        for(EnumFacing direction : EnumFacing.values())
            renderQuads(buffer, model.getQuads(state, direction, 42L), valid);
        renderQuads(buffer, model.getQuads(state, null, 42L), valid);

        tessellator.draw();
    }

    private static void renderQuads(BufferBuilder buffer, List<BakedQuad> quads, boolean valid){
        for(BakedQuad bakedquad : quads)
            LightUtil.renderQuadColor(buffer, bakedquad, valid ? 0xFFFFFFFF : 0xCCFF8080);
    }

    private static void renderBlockEntity(World level, BlockPos pos){
        TileEntity entity = level.getTileEntity(pos);
        if(entity == null)
            return;

        TileEntitySpecialRenderer<TileEntity> renderer = TileEntityRendererDispatcher.instance.getRenderer(entity);
        if(renderer == null)
            return;

        GlStateManager.pushMatrix();
        GlStateManager.translate(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5);

        renderer.render(entity, 0, 0, 0, ClientUtils.getMinecraft().getRenderPartialTicks(), -1, 1);

        GlStateManager.popMatrix();
    }
}
