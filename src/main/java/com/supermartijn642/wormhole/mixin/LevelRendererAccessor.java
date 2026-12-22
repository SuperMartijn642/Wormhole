package com.supermartijn642.wormhole.mixin;

import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.ViewFrustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(RenderGlobal.class)
public interface LevelRendererAccessor {

    @Accessor("viewFrustum")
    ViewFrustum wormhole$getViewArea();
}
