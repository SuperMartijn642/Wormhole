package com.supermartijn642.wormhole.portal.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.render.RenderUtils;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.energycell.EnergyCellBlock;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.targetcell.TargetCellBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.renderer.Atlases;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.Matrix3f;
import net.minecraft.client.renderer.Matrix4f;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.RenderTypeLookup;
import net.minecraft.client.renderer.Vector3f;
import net.minecraft.client.renderer.model.BakedQuad;
import net.minecraft.client.renderer.model.IBakedModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.tileentity.TileEntityRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.model.data.EmptyModelData;
import net.minecraftforge.client.model.data.IModelData;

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
    public static void drawPortal(MatrixStack poseStack, PortalShape shape, float x, float y, float width, float height, float pitch, float yaw){ // TODO fix transparency
        World level = ClientUtils.getWorld();
        float scale = Math.min(width, height) / ((float)shape.span + 1);
        Vector3f center = new Vector3f(
            (shape.maxCorner.getX() + shape.minCorner.getX()) / 2f,
            (shape.maxCorner.getY() + shape.minCorner.getY()) / 2f,
            (shape.maxCorner.getZ() + shape.minCorner.getZ()) / 2f
        );

        poseStack.pushPose();
        poseStack.translate(x + width / 2, y + height / 2, 350);
        // Flip the positions and the normals, the light for items in screens expects both to be flipped on this version.
        // Scaling the matrix stack by a negative number would break the normals
        poseStack.last().pose().multiply(Matrix4f.createScaleMatrix(1, -1, 1));
        poseStack.last().normal().mul(Matrix3f.createScaleMatrix(1, -1, 1));
        poseStack.scale(scale, scale, scale);
        IRenderTypeBuffer.Impl bufferSource = RenderUtils.getMainBufferSource();

        // The same light as items in screens get, like the preview has on newer versions
        RenderHelper.setupFor3DItems();

        poseStack.mulPose(Vector3f.XP.rotation(pitch));
        poseStack.mulPose(Vector3f.YP.rotation(yaw));
        poseStack.translate(-center.x(), -center.y(), -center.z());

        for(BlockPos pos : shape.frame)
            renderBlock(level, pos, poseStack, bufferSource, true);
        // The culled translucent type has no buffer of its own on this version, so draw the frame before the surface
        bufferSource.endBatch();
        for(BlockPos pos : shape.area){
            if(!level.isEmptyBlock(pos)){
                renderBlock(level, pos, poseStack, bufferSource, level.getBlockState(pos).getBlock() instanceof PortalBlock);
                renderBlockEntity(level, pos, poseStack, bufferSource);
            }
        }

        bufferSource.endBatch();
        poseStack.popPose();
        RenderSystem.enableDepthTest();
    }

    private static void renderBlock(World level, BlockPos pos, MatrixStack poseStack, IRenderTypeBuffer bufferSource, boolean valid){
        BlockState state = level.getBlockState(pos);
        if(!(state.getBlock() instanceof EnergyCellBlock) && !(state.getBlock() instanceof TargetCellBlock) && state.getRenderShape() != BlockRenderType.MODEL)
            return;

        TileEntity entity = level.getBlockEntity(pos);

        IBakedModel model = ClientUtils.getBlockRenderer().getBlockModel(state);
        IModelData modelData = entity == null ? EmptyModelData.INSTANCE : entity.getModelData();
        modelData = model.getModelData(level, pos, state, modelData);

        poseStack.pushPose();
        // Block entities are rendered from half a block before their position, the blocks have to line up with them
        poseStack.translate(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5);

        // The chunk render types aren't shaded, their entity counterparts are
        RenderType renderType = RenderTypeLookup.getRenderType(state);
        // Without culling the back faces of the portal blocks show through
        if(renderType == Atlases.translucentBlockSheet())
            renderType = Atlases.translucentCullBlockSheet();
        renderModel(model, state, 15728880, OverlayTexture.NO_OVERLAY, poseStack, bufferSource.getBuffer(renderType), modelData, valid);

        poseStack.popPose();
    }

    private static void renderModel(IBakedModel model, BlockState state, int combinedLight, int combinedOverlay, MatrixStack poseStack, IVertexBuilder buffer, IModelData modelData, boolean valid){
        Random random = new Random();

        for(Direction direction : Direction.values()){
            random.setSeed(42L);
            renderQuads(poseStack, buffer, model.getQuads(state, direction, random, modelData), combinedLight, combinedOverlay, valid);
        }

        random.setSeed(42L);
        renderQuads(poseStack, buffer, model.getQuads(state, null, random, modelData), combinedLight, combinedOverlay, valid);
    }

    private static void renderQuads(MatrixStack poseStack, IVertexBuilder buffer, List<BakedQuad> quads, int combinedLight, int combinedOverlay, boolean valid){
        MatrixStack.Entry matrix = poseStack.last();

        for(BakedQuad bakedquad : quads)
            buffer.addVertexData(matrix, bakedquad, 1f, valid ? 1 : 0.5f, valid ? 1 : 0.5f, valid ? 1 : 0.8f, combinedLight, combinedOverlay, false);
    }

    private static void renderBlockEntity(World level, BlockPos pos, MatrixStack poseStack, IRenderTypeBuffer bufferSource){
        TileEntity entity = level.getBlockEntity(pos);
        if(entity == null)
            return;

        TileEntityRenderer<TileEntity> renderer = TileEntityRendererDispatcher.instance.getRenderer(entity);
        if(renderer == null)
            return;

        poseStack.pushPose();
        poseStack.translate(pos.getX() - 0.5, pos.getY() - 0.5, pos.getZ() - 0.5);

        renderer.render(entity, ClientUtils.getMinecraft().getFrameTime(), poseStack, bufferSource, 15728880, OverlayTexture.NO_OVERLAY);

        poseStack.popPose();
    }
}
