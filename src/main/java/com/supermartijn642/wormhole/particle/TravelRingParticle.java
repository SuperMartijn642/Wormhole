package com.supermartijn642.wormhole.particle;

import com.supermartijn642.core.ClientUtils;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.util.Util;
import org.joml.Quaternionf;

/**
 * A flat ring which moves along an entity and widens as it fades.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TravelRingParticle extends SingleQuadParticle {

    private static final int LIFETIME = 12;
    private static final int MAX_WAIT_TIME = 100;
    private static final Quaternionf TOP = new Quaternionf().rotationX(-org.joml.Math.PI_f / 2);
    private static final Quaternionf BOTTOM = new Quaternionf().rotationX(org.joml.Math.PI_f / 2);

    private final double bottom, height;
    private int delay, waitTime;

    private TravelRingParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite, TravelRingParticleType.Options options){
        super(level, x, y, z, sprite);
        this.bottom = y + 0.05;
        this.height = options.height();
        this.delay = options.delay();
        this.hasPhysics = false;
        this.lifetime = LIFETIME;
        this.quadSize = (float)(0.2 + options.width() * 0.65);
        this.xd = this.yd = this.zd = 0;
        this.setColor((options.color() >> 16 & 255) / 255f, (options.color() >> 8 & 255) / 255f, (options.color() & 255) / 255f);
        this.y = this.yo = this.getRingHeight();
    }

    private double getRingHeight(){
        double progress = Math.min(1, (double)this.age / this.lifetime);
        return this.bottom + Math.abs(this.height) * (this.height < 0 ? 1 - progress : progress);
    }

    @Override
    public void tick(){
        this.yo = this.y;
        // Wait for the area to be drawn
        if(this.age == 0 && this.waitTime < MAX_WAIT_TIME && !this.isAreaVisible()){
            this.waitTime++;
            return;
        }
        if(this.delay > 0){
            this.delay--;
            return;
        }
        if(this.age++ >= this.lifetime){
            this.remove();
            return;
        }
        this.y = this.getRingHeight();
    }

    private boolean isAreaVisible(){
        Minecraft minecraft = ClientUtils.getMinecraft();
        BlockPos pos = BlockPos.containing(this.x, this.y, this.z);
        return this.level.isOutsideBuildHeight(pos) || minecraft.levelRenderer.isSectionCompiledAndVisible(pos, Util.toMillis(minecraft.options.chunkSectionFadeInTime().get()));
    }

    private float getProgress(float partialTicks){
        return Math.clamp((this.age - 1 + partialTicks) / this.lifetime, 0, 1);
    }

    @Override
    public float getQuadSize(float partialTicks){
        float progress = this.getProgress(partialTicks);
        return this.quadSize * (1 + 0.5f * progress * progress);
    }

    @Override
    protected int getLightCoords(float partialTicks){
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    public void extract(QuadParticleRenderState renderState, Camera camera, float partialTicks){
        if(this.age == 0)
            return;
        float progress = this.getProgress(partialTicks);
        this.alpha = Math.min(1, Math.min(progress * 5, (1 - progress) * 2.5f));
        this.extractRotatedQuad(renderState, camera, TOP, partialTicks);
        this.extractRotatedQuad(renderState, camera, BOTTOM, partialTicks);
    }

    @Override
    public ParticleRenderType getGroup(){
        return ParticleRenderType.SINGLE_QUADS;
    }

    @Override
    protected Layer getLayer(){
        return Layer.TRANSLUCENT;
    }

    public static class Provider implements ParticleProvider<TravelRingParticleType.Options> {

        private final SpriteSet sprites;

        public Provider(SpriteSet sprites){
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(TravelRingParticleType.Options options, ClientLevel level, double x, double y, double z, double xAux, double yAux, double zAux, RandomSource random){
            return new TravelRingParticle(level, x, y, z, this.sprites.first(), options);
        }
    }
}
