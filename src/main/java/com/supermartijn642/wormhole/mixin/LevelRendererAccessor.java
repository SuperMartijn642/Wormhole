package com.supermartijn642.wormhole.mixin;

import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(WorldRenderer.class)
public interface LevelRendererAccessor {

    @Accessor("viewArea")
    ViewFrustum wormhole$getViewArea();
}
