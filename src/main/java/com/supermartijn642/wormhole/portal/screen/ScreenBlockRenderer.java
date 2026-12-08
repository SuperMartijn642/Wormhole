package com.supermartijn642.wormhole.portal.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.render.RenderUtils;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Created 2/2/2021 by SuperMartijn642
 */
public class ScreenBlockRenderer {

    private static final BlockModelRenderState BLOCK_RENDER_STATE = new BlockModelRenderState();

    public static void drawBlock(PoseStack poseStack, SubmitNodeCollector output, Block block, double x, double y, double scale, float yaw, float pitch){
        BlockState state = block.defaultBlockState();

        poseStack.pushPose();
        poseStack.translate(x, y, 0);
        poseStack.scale(1, -1, -1);
        poseStack.scale((float)scale, (float)scale, (float)scale);

        poseStack.rotate(Axis.XP, pitch / 180 * (float)Math.PI);
        poseStack.rotate(Axis.YP, yaw / 180 * (float)Math.PI);

        poseStack.translate(-0.5, -0.5, -0.5);

        BlockStateModel model = ClientUtils.getMinecraft().getModelManager().getBlockStateModelSet().get(state);
        RenderUtils.setupBlockModel(BLOCK_RENDER_STATE, model, BlockAndTintGetter.EMPTY, BlockPos.ZERO, state, state.getSeed(BlockPos.ZERO));
        BLOCK_RENDER_STATE.submit(poseStack, output, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);

        poseStack.popPose();
    }
}
