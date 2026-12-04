package com.supermartijn642.wormhole.portal.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.extensions.RenderTypeExtension;
import com.supermartijn642.wormhole.portal.PortalShape;
import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.pipeline.variant.ItemRenderPipelineVariant;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * Created 11/24/2020 by SuperMartijn642
 */
public class PortalRendererHelper {

    private static final int ROTATE_TIME = 30000;

    private static final CameraRenderState DUMMY_CAMERA_RENDER_STATE = new CameraRenderState();
    private static final BlockPos.MutableBlockPos DUMMY_BLOCK_POS = new BlockPos.MutableBlockPos();
    private static final Matrix4fc IDENTITY_MATRIX = new Matrix4f().identity();
    private static final RandomSource RANDOM_SOURCE = RandomSource.create();

    /**
     * Copy of {@link net.minecraft.client.renderer.rendertype.RenderTypes#itemTranslucent} with the block atlas
     */
    private static final RenderType INVALID_BLOCKS_RENDER_TYPE = RenderType.create(
        "wormhole_invalid_blocks",
        RenderSetup.builder(stage -> RenderPipelines.item(new RenderPipelines.ItemParameters(ItemRenderPipelineVariant.TRANSLUCENT, stage)))
            .withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS)
            .useLightmap()
            .useOverlay()
            .affectsCrumbling()
            .sortOnUpload()
            .setOutline(RenderSetup.OutlineProperty.AFFECTS_OUTLINE)
            .createRenderSetup()
    );

    static{
        ((RenderTypeExtension)INVALID_BLOCKS_RENDER_TYPE).wormholeSetColorModulator(new Vector4f(0.8f, 0.5f, 0.5f, 0.8f));
    }

    public static void updateState(RenderState renderState, PortalShape shape){
        ClientLevel level = ClientUtils.getWorld();

        // Clear state
        renderState.framePositions.clear();
        renderState.frameBlockRenderStates.clear();
        renderState.frameEntityRenderStates.clear();
        renderState.areaPositions.clear();
        renderState.areaBlockRenderStates.clear();
        renderState.areaEntityRenderStates.clear();

        renderState.span = (float)shape.span;
        renderState.center = new Vector3f(
            (shape.maxCorner.getX() + shape.minCorner.getX()) / 2f,
            (shape.maxCorner.getY() + shape.minCorner.getY()) / 2f,
            (shape.maxCorner.getZ() + shape.minCorner.getZ()) / 2f
        );

        // Frame
        List<BlockPos> frame = shape.frame;
        int index = -1;
        for(BlockPos pos : frame){
            BlockState state = level.getBlockState(pos);
            if(state.getRenderShape() == RenderShape.INVISIBLE)
                continue;

            index++;
            if(renderState.framePositions.size() == index)
                renderState.framePositions.add(pos);
            else
                renderState.framePositions.set(index, pos);

            // Block state model
            if(renderState.frameBlockRenderStates.size() == index)
                renderState.frameBlockRenderStates.add(new BlockModelRenderState());
            BlockModelRenderState blockRenderState = renderState.frameBlockRenderStates.get(index);
            blockRenderState.clear();
            BlockStateModel model = ClientUtils.getMinecraft().getModelManager().getBlockStateModelSet().get(state);
            List<BlockStateModelPart> parts = blockRenderState.setupModel(IDENTITY_MATRIX, model.hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT));
            RANDOM_SOURCE.setSeed(state.getSeed(pos));
            Predicate<Direction> cullTest = side -> {
                if(side == null)
                    return false;
                DUMMY_BLOCK_POS.set(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ());
                BlockState neighbor = frame.contains(DUMMY_BLOCK_POS) ? level.getBlockState(DUMMY_BLOCK_POS) : Blocks.AIR.defaultBlockState();
                return !Block.shouldRenderFace(state, neighbor, side);
            };
            collectCulledParts(model, parts, cullTest);
            IntList tintLayers = blockRenderState.tintLayers();
            for(BlockTintSource tintSource : ClientUtils.getMinecraft().getBlockColors().getTintSources(state))
                tintLayers.add(tintSource.colorInWorld(state, level, pos));

            // Block entity
            if(renderState.frameEntityRenderStates.size() == index)
                renderState.frameEntityRenderStates.add(null);
            else
                renderState.frameEntityRenderStates.set(index, null);
            BlockEntity entity = level.getBlockEntity(pos);
            if(entity == null)
                continue;
            BlockEntityRenderer<BlockEntity,BlockEntityRenderState> renderer = ClientUtils.getMinecraft().getBlockEntityRenderDispatcher().getRenderer(entity);
            if(renderer == null)
                continue;
            BlockEntityRenderState entityRenderState = renderer.createRenderState();
            renderer.extractRenderState(entity, entityRenderState, ClientUtils.getPartialTicks(), Vec3.ZERO, null);
            renderState.frameEntityRenderStates.set(index, entityRenderState);
        }
        renderState.frameCount = index + 1;

        // Area
        List<BlockPos> area = shape.area;
        index = -1;
        for(BlockPos pos : area){
            BlockState state = level.getBlockState(pos);
            if(state.getRenderShape() == RenderShape.INVISIBLE)
                continue;

            index++;
            if(renderState.areaPositions.size() == index)
                renderState.areaPositions.add(pos);
            else
                renderState.areaPositions.set(index, pos);

            // Block state model
            if(renderState.areaBlockRenderStates.size() == index)
                renderState.areaBlockRenderStates.add(new BlockModelRenderState());
            BlockModelRenderState blockRenderState = renderState.areaBlockRenderStates.get(index);
            blockRenderState.clear();
            BlockStateModel model = ClientUtils.getMinecraft().getModelManager().getBlockStateModelSet().get(state);
            List<BlockStateModelPart> parts = blockRenderState.setupModel(IDENTITY_MATRIX, model.hasMaterialFlag(BakedQuad.FLAG_TRANSLUCENT));
            RANDOM_SOURCE.setSeed(state.getSeed(pos));
            Predicate<Direction> cullTest = side -> {
                if(side == null)
                    return false;
                DUMMY_BLOCK_POS.set(pos.getX() + side.getStepX(), pos.getY() + side.getStepY(), pos.getZ() + side.getStepZ());
                BlockState neighbor = area.contains(DUMMY_BLOCK_POS) ? level.getBlockState(DUMMY_BLOCK_POS) : Blocks.AIR.defaultBlockState();
                return !Block.shouldRenderFace(state, neighbor, side);
            };
            collectCulledParts(model, parts, cullTest);
            IntList tintLayers = blockRenderState.tintLayers();
            for(BlockTintSource tintSource : ClientUtils.getMinecraft().getBlockColors().getTintSources(state))
                tintLayers.add(tintSource.colorInWorld(state, level, pos));
            if(!(state.getBlock() instanceof PortalBlock))
                blockRenderState.renderType = INVALID_BLOCKS_RENDER_TYPE;

            // Block entity
            if(renderState.areaEntityRenderStates.size() == index)
                renderState.areaEntityRenderStates.add(null);
            else
                renderState.areaEntityRenderStates.set(index, null);
            BlockEntity entity = level.getBlockEntity(pos);
            if(entity == null)
                continue;
            BlockEntityRenderer<BlockEntity,BlockEntityRenderState> renderer = ClientUtils.getMinecraft().getBlockEntityRenderDispatcher().getRenderer(entity);
            if(renderer == null)
                continue;
            BlockEntityRenderState entityRenderState = renderer.createRenderState();
            renderer.extractRenderState(entity, entityRenderState, ClientUtils.getPartialTicks(), Vec3.ZERO, null);
            renderState.areaEntityRenderStates.set(index, entityRenderState);
        }
        renderState.areaCount = index + 1;
    }

    /**
     * Collects the model's parts and hides the faces for which the cull test returns true.
     */
    private static void collectCulledParts(BlockStateModel model, List<BlockStateModelPart> output, Predicate<Direction> cullTest){
        model.collectParts(RANDOM_SOURCE, output);
        int culledFaces = 0;
        for(Direction side : Direction.values()){
            if(cullTest.test(side))
                culledFaces |= 1 << side.ordinal();
        }
        if(culledFaces == 0)
            return;
        for(int i = 0; i < output.size(); i++)
            output.set(i, new CulledModelPart(output.get(i), culledFaces));
    }

    private record CulledModelPart(BlockStateModelPart part, int culledFaces) implements BlockStateModelPart {

        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction){
            return direction != null && (this.culledFaces & (1 << direction.ordinal())) != 0 ? List.of() : this.part.getQuads(direction);
        }

        @Override
        public boolean useAmbientOcclusion(){
            return this.part.useAmbientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial(){
            return this.part.particleMaterial();
        }

        @Override
        public @BakedQuad.MaterialFlags int materialFlags(){
            return this.part.materialFlags();
        }
    }

    public static void submitPortal(PoseStack poseStack, SubmitNodeCollector output, RenderState renderState, float width, float height){
        float scale = Math.min(width, height) / (renderState.span + 1);
        Vector3f center = renderState.center;

        poseStack.pushPose();
        poseStack.translate(width / 2, height / 2, 0);
        poseStack.scale(scale, -scale, -scale);
        poseStack.rotate(Axis.XP, (float)Math.PI / 4);
        poseStack.rotate(Axis.YP, (float)(System.currentTimeMillis() % ROTATE_TIME) / ROTATE_TIME * 2 * (float)Math.PI);
        poseStack.translate(-center.x(), -center.y(), -center.z());

        // Frame
        BlockEntityRenderDispatcher blockEntityRenderDispatcher = ClientUtils.getMinecraft().getBlockEntityRenderDispatcher();
        for(int i = 0; i < renderState.frameCount; i++){
            BlockPos pos = renderState.framePositions.get(i);
            poseStack.pushPose();
            poseStack.translate(pos.getX() - 0.5f, pos.getY() - 0.5f, pos.getZ() - 0.5f);
            BlockModelRenderState blockRenderState = renderState.frameBlockRenderStates.get(i);
            blockRenderState.submit(poseStack, output, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            BlockEntityRenderState entityRenderState = renderState.frameEntityRenderStates.get(i);
            if(entityRenderState != null)
                blockEntityRenderDispatcher.submit(entityRenderState, poseStack, output, DUMMY_CAMERA_RENDER_STATE);
            poseStack.popPose();
        }

        // Area
        for(int i = 0; i < renderState.areaCount; i++){
            BlockPos pos = renderState.areaPositions.get(i);
            poseStack.pushPose();
            poseStack.translate(pos.getX() - 0.5f, pos.getY() - 0.5f, pos.getZ() - 0.5f);
            BlockModelRenderState blockRenderState = renderState.areaBlockRenderStates.get(i);
            blockRenderState.submit(poseStack, output, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
            BlockEntityRenderState entityRenderState = renderState.areaEntityRenderStates.get(i);
            if(entityRenderState != null)
                blockEntityRenderDispatcher.submit(entityRenderState, poseStack, output, DUMMY_CAMERA_RENDER_STATE);
            poseStack.popPose();
        }

        poseStack.popPose();
    }

    public static class RenderState {
        float span;
        Vector3f center;
        private int frameCount;
        private final List<BlockPos> framePositions = new ArrayList<>();
        private final List<BlockModelRenderState> frameBlockRenderStates = new ArrayList<>();
        private final List<BlockEntityRenderState> frameEntityRenderStates = new ArrayList<>();
        private int areaCount;
        private final List<BlockPos> areaPositions = new ArrayList<>();
        private final List<BlockModelRenderState> areaBlockRenderStates = new ArrayList<>();
        private final List<BlockEntityRenderState> areaEntityRenderStates = new ArrayList<>();
    }
}
