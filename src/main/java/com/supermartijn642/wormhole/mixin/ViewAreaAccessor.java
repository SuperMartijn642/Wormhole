package com.supermartijn642.wormhole.mixin;

import net.minecraft.client.renderer.ViewArea;
import net.minecraft.client.renderer.chunk.ChunkRenderDispatcher;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(ViewArea.class)
public interface ViewAreaAccessor {

    @Invoker("getRenderChunkAt")
    ChunkRenderDispatcher.RenderChunk wormhole$getRenderChunkAt(BlockPos pos);
}
