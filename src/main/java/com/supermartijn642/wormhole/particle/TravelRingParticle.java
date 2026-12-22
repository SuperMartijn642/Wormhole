package com.supermartijn642.wormhole.particle;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.wormhole.mixin.LevelRendererAccessor;
import com.supermartijn642.wormhole.mixin.ViewAreaAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;

/**
 * A flat ring which moves along an entity and widens as it fades.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TravelRingParticle extends Particle {

    private static final int LIFETIME = 12;
    private static final int MAX_WAIT_TIME = 100;
    private static final int FULL_BRIGHT = 15 << 20 | 15 << 4;

    private final double bottom, ringHeight;
    private final float size;
    private int delay, waitTime;

    private TravelRingParticle(World level, double x, double y, double z, TextureAtlasSprite sprite, int color, double width, double height, int delay){
        super(level, x, y, z);
        this.setParticleTexture(sprite);
        this.bottom = y + 0.05;
        this.ringHeight = height;
        this.delay = delay;
        this.canCollide = false;
        this.particleMaxAge = LIFETIME;
        this.size = (float)(0.2 + width * 0.65);
        this.motionX = this.motionY = this.motionZ = 0;
        this.setRBGColorF((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f);
        this.posY = this.prevPosY = this.getRingHeight();
    }

    public static void spawn(double x, double y, double z, int color, double width, double height, int delay){
        Minecraft minecraft = ClientUtils.getMinecraft();
        TextureAtlasSprite sprite = minecraft.getTextureMapBlocks().getAtlasSprite("wormhole:particle/travel_ring");
        // Added directly, so the rings also show with particles set to minimal
        minecraft.effectRenderer.addEffect(new TravelRingParticle(ClientUtils.getWorld(), x, y, z, sprite, color, width, height, delay));
    }

    private double getRingHeight(){
        double progress = Math.min(1, (double)this.particleAge / this.particleMaxAge);
        return this.bottom + Math.abs(this.ringHeight) * (this.ringHeight < 0 ? 1 - progress : progress);
    }

    @Override
    public void onUpdate(){
        this.prevPosY = this.posY;
        // Wait for the area to be drawn
        if(this.particleAge == 0 && this.waitTime < MAX_WAIT_TIME && !this.isAreaVisible()){
            this.waitTime++;
            return;
        }
        if(this.delay > 0){
            this.delay--;
            return;
        }
        if(this.particleAge++ >= this.particleMaxAge){
            this.setExpired();
            return;
        }
        this.posY = this.getRingHeight();
    }

    private boolean isAreaVisible(){
        BlockPos pos = new BlockPos(this.posX, this.posY, this.posZ);
        if(pos.getY() < 0 || pos.getY() >= 256)
            return true;
        // There's no method to check whether a chunk has been drawn
        ViewFrustum viewArea = ((LevelRendererAccessor)ClientUtils.getMinecraft().renderGlobal).wormhole$getViewArea();
        RenderChunk chunk = ((ViewAreaAccessor)viewArea).wormhole$getRenderChunkAt(pos);
        return chunk != null && chunk.compiledChunk != CompiledChunk.DUMMY;
    }

    private float getProgress(float partialTicks){
        return MathHelper.clamp((this.particleAge - 1 + partialTicks) / this.particleMaxAge, 0, 1);
    }

    private float getSize(float partialTicks){
        float progress = this.getProgress(partialTicks);
        return this.size * (1 + 0.5f * progress * progress);
    }

    @Override
    public int getBrightnessForRender(float partialTicks){
        return FULL_BRIGHT;
    }

    @Override
    public void renderParticle(BufferBuilder buffer, Entity camera, float partialTicks, float rotationX, float rotationZ, float rotationYZ, float rotationXY, float rotationXZ){
        if(this.particleAge == 0)
            return;
        float progress = this.getProgress(partialTicks);
        this.particleAlpha = Math.min(1, Math.min(progress * 5, (1 - progress) * 2.5f));
        // One quad facing each side
        this.renderFlatQuad(buffer, -1, partialTicks);
        this.renderFlatQuad(buffer, 1, partialTicks);
    }

    /**
     * Same as the vanilla particle quad, but lying flat instead of facing the camera.
     */
    private void renderFlatQuad(BufferBuilder buffer, int side, float partialTicks){
        double x = this.prevPosX + (this.posX - this.prevPosX) * partialTicks - interpPosX;
        double y = this.prevPosY + (this.posY - this.prevPosY) * partialTicks - interpPosY;
        double z = this.prevPosZ + (this.posZ - this.prevPosZ) * partialTicks - interpPosZ;
        float size = this.getSize(partialTicks);
        int light = this.getBrightnessForRender(partialTicks);
        for(int corner = 0; corner < 4; corner++){
            boolean right = corner == 2 || corner == 3, top = corner == 1 || corner == 2;
            buffer.pos(x + (right ? size : -size), y, z + side * (top ? size : -size))
                .tex(right ? this.particleTexture.getMinU() : this.particleTexture.getMaxU(), top ? this.particleTexture.getMinV() : this.particleTexture.getMaxV())
                .color(this.particleRed, this.particleGreen, this.particleBlue, this.particleAlpha)
                .lightmap(light >> 16 & 65535, light & 65535)
                .endVertex();
        }
    }

    @Override
    public int getFXLayer(){
        // The sprite is on the block atlas
        return 1;
    }

    @Override
    public boolean shouldDisableDepth(){
        return true;
    }
}
