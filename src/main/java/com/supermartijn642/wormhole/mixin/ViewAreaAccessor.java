package com.supermartijn642.wormhole.mixin;

import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(ViewFrustum.class)
public interface ViewAreaAccessor {

    @Invoker("getRenderChunkAt")
    ChunkRenderDispatcher.ChunkRender wormhole$getRenderChunkAt(BlockPos pos);
}
