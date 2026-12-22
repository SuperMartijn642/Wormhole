package com.supermartijn642.wormhole.particle;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.wormhole.mixin.LevelRendererAccessor;
import com.supermartijn642.wormhole.mixin.ViewAreaAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Quaternion;
import net.minecraft.client.renderer.Vector3f;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.ChunkRender;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * A flat ring which moves along an entity and widens as it fades.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TravelRingParticle extends SpriteTexturedParticle {

    private static final int LIFETIME = 12;
    private static final int MAX_WAIT_TIME = 100;
    private static final int FULL_BRIGHT = 15 << 20 | 15 << 4;
    private static final Quaternion TOP = new Quaternion(new Vector3f(1, 0, 0), -(float)Math.PI / 2, false);
    private static final Quaternion BOTTOM = new Quaternion(new Vector3f(1, 0, 0), (float)Math.PI / 2, false);

    private final double bottom, height;
    private int delay, waitTime;

    private TravelRingParticle(World level, double x, double y, double z, TextureAtlasSprite sprite, TravelRingParticleType.Options options){
        super(level, x, y, z);
        this.setSprite(sprite);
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
        BlockPos pos = new BlockPos(this.x, this.y, this.z);
        if(World.isOutsideBuildHeight(pos))
            return true;
        // LevelRenderer#isChunkCompiled doesn't exist on 1.14 yet
        ViewFrustum viewArea = ((LevelRendererAccessor)minecraft.levelRenderer).wormhole$getViewArea();
        ChunkRender chunk = ((ViewAreaAccessor)viewArea).wormhole$getRenderChunkAt(pos);
        return chunk != null && chunk.compiled != CompiledChunk.UNCOMPILED;
    }

    private float getProgress(float partialTicks){
        return MathHelper.clamp((this.age - 1 + partialTicks) / this.lifetime, 0, 1);
    }

    @Override
    public float getQuadSize(float partialTicks){
        float progress = this.getProgress(partialTicks);
        return this.quadSize * (1 + 0.5f * progress * progress);
    }

    @Override
    protected int getLightColor(float partialTicks){
        return FULL_BRIGHT;
    }

    @Override
    public void render(BufferBuilder buffer, ActiveRenderInfo camera, float partialTicks, float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ){
        if(this.age == 0)
            return;
        float progress = this.getProgress(partialTicks);
        this.alpha = Math.min(1, Math.min(progress * 5, (1 - progress) * 2.5f));
        this.renderFlatQuad(buffer, camera, TOP, partialTicks);
        this.renderFlatQuad(buffer, camera, BOTTOM, partialTicks);
    }

    /**
     * Same as the vanilla particle quad, but with a fixed rotation instead of facing the camera.
     */
    private void renderFlatQuad(BufferBuilder buffer, ActiveRenderInfo camera, Quaternion rotation, float partialTicks){
        Vec3d cameraPos = camera.getPosition();
        float x = (float)(MathHelper.lerp(partialTicks, this.xo, this.x) - cameraPos.x());
        float y = (float)(MathHelper.lerp(partialTicks, this.yo, this.y) - cameraPos.y());
        float z = (float)(MathHelper.lerp(partialTicks, this.zo, this.z) - cameraPos.z());
        float size = this.getQuadSize(partialTicks);
        int light = this.getLightColor(partialTicks);
        for(int corner = 0; corner < 4; corner++){
            boolean right = corner == 2 || corner == 3, top = corner == 1 || corner == 2;
            Vector3f pos = new Vector3f(right ? 1 : -1, top ? 1 : -1, 0);
            pos.transform(rotation);
            pos.mul(size);
            pos.add(x, y, z);
            buffer.vertex(pos.x(), pos.y(), pos.z())
                .uv(right ? this.getU0() : this.getU1(), top ? this.getV0() : this.getV1())
                .color(this.rCol, this.gCol, this.bCol, this.alpha)
                .uv2(light >> 16 & 65535, light & 65535)
                .endVertex();
        }
    }

    @Override
    public IParticleRenderType getRenderType(){
        return IParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    public static class Provider implements IParticleFactory<TravelRingParticleType.Options> {

        private final IAnimatedSprite sprites;

        public Provider(IAnimatedSprite sprites){
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(TravelRingParticleType.Options options, World level, double x, double y, double z, double xAux, double yAux, double zAux){
            return new TravelRingParticle(level, x, y, z, this.sprites.get(0, 1), options);
        }
    }
}
