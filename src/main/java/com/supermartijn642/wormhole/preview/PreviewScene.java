package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.screen.AnimatedValue;
import com.supermartijn642.papyrus.api.screen.DrawContext;
import com.supermartijn642.papyrus.api.screen.Rect;
import com.supermartijn642.papyrus.api.screen.ThemeColour;
import net.minecraft.resources.ResourceLocation;

class PreviewScene {

    static final ResourceLocation FRAME = ResourceLocation.fromNamespaceAndPath("wormhole", "portal_frame");
    private static final ResourceLocation PORTAL = ResourceLocation.fromNamespaceAndPath("wormhole", "portal/new/portal_blue");
    private static final ResourceLocation DISPLAY_BORDER = ResourceLocation.fromNamespaceAndPath("wormhole", "textures/portal_display/border.png");
    private static final ResourceLocation PLAYER = ResourceLocation.withDefaultNamespace("textures/entity/player/wide/steve.png");

    private static final int FRAME_COLOR = 0xff6b7085, FRAME_EDGE_COLOR = 0xff232544;
    private static final int DISPLAY_BORDER_COLOR = 0xffa3aabd, DISPLAY_EDGE_COLOR = 0xff14172a, PORTAL_BACKGROUND = 0xff1d3f7d;
    private static final int PLAYER_HEAD_COLOR = 0xffb4846d, PLAYER_BODY_COLOR = 0xff00a8a8, PLAYER_LEGS_COLOR = 0xff494697;

    // The texture covers several blocks when these are smaller
    private static final int MIN_SURFACE_TEXTURE_SIZE = 12;
    // The texture would only be noise when it's smaller
    private static final float MIN_FRAME_TEXTURE_SCALE = 4;
    private static final float MAX_SCALE = 16;
    private static final int MIN_FRAME_WIDTH = 3;
    private static final int MIN_BORDER_WIDTH = 2;
    private static final float PLAYER_SPACE = 1.5f;
    private static final float PLAYER_HEIGHT = 1.8f;
    private static final int PLAYER_TEXTURE_HEIGHT = 32;
    private static final float MIN_VISIBLE_PLAYER_PIXELS = 1.5f;
    private static final int MIN_DRAWN_PLAYER_PIXELS = 4, MIN_TEXTURED_PLAYER_PIXELS = 10;
    private static final int MIN_PLAYER_SPACE_PIXELS = 4;
    // x, y, width, height, u, v
    private static final int[][] PLAYER_PARTS = {
        {4, 0, 8, 8, 8, 8},
        {4, 8, 8, 12, 20, 20},
        {0, 8, 4, 12, 44, 20},
        {12, 8, 4, 12, 36, 52},
        {4, 20, 4, 12, 4, 20},
        {8, 20, 4, 12, 20, 52}
    };

    private final AnimatedValue zoom = new AnimatedValue(0, 200, false);
    private float scale;
    private float playerLeft, structureLeft, groundY;

    public void renderPortal(DrawContext context, Rect area, int width, int height, float cornerAlpha){
        this.updateView(context, area, width, height, true);
        context.pushClip(area);
        this.renderGround(context, area);

        int left = this.toScreenX(0), right = this.toScreenX(width), top = this.toScreenY(height), bottom = this.toScreenY(0);
        context.fill(left, top, right - left, bottom - top, PORTAL_BACKGROUND);
        renderSurface(context, PORTAL, this.scale, left, top, right, bottom, 0xffffffff);
        if(this.scale >= MIN_FRAME_TEXTURE_SCALE){
            for(int x = 0; x < width; x++){
                this.renderFrameBlock(context, x, -1);
                this.renderFrameBlock(context, x, height);
            }
            for(int y = 0; y < height; y++){
                this.renderFrameBlock(context, -1, y);
                this.renderFrameBlock(context, width, y);
            }
            if(cornerAlpha > 0){
                context.pushAlpha(cornerAlpha);
                this.renderFrameBlock(context, -1, -1);
                this.renderFrameBlock(context, width, -1);
                this.renderFrameBlock(context, -1, height);
                this.renderFrameBlock(context, width, height);
                context.popAlpha();
            }
        }else{
            int frame = Math.round(this.getFrameWidth());
            context.fill(left, top - frame, right - left, frame, FRAME_COLOR);
            context.fill(left, bottom, right - left, frame, FRAME_COLOR);
            context.fill(left - frame, top, frame, bottom - top, FRAME_COLOR);
            context.fill(right, top, frame, bottom - top, FRAME_COLOR);
            if(cornerAlpha > 0){
                context.pushAlpha(cornerAlpha);
                context.fill(left - frame, top - frame, frame, frame, FRAME_COLOR);
                context.fill(right, top - frame, frame, frame, FRAME_COLOR);
                context.fill(left - frame, bottom, frame, frame, FRAME_COLOR);
                context.fill(right, bottom, frame, frame, FRAME_COLOR);
                context.popAlpha();
            }
            context.outline(left - 1, top - 1, right - left + 2, bottom - top + 2, FRAME_EDGE_COLOR);
        }
        this.renderPlayer(context);
        context.popClip();
    }

    public void renderDisplay(DrawContext context, Rect area, int size){
        this.updateView(context, area.inset(0, 0, 0, 1), size, size, false);
        context.pushClip(area);
        this.renderGround(context, area);

        int left = this.toScreenX(0), right = this.toScreenX(size), top = this.toScreenY(size), bottom = this.toScreenY(0);
        context.fill(left, top, right - left, bottom - top, PORTAL_BACKGROUND);
        renderSurface(context, PORTAL, this.scale, left, top, right, bottom, 0xffffffff);
        int border = Math.max(MIN_BORDER_WIDTH, Math.round(this.scale / 4));
        if(border > MIN_BORDER_WIDTH)
            renderBorderTexture(context, left, top, right, bottom, border);
        else{
            for(int i = 0; i < border; i++)
                context.outline(left + i, top + i, right - left - 2 * i, bottom - top - 2 * i, DISPLAY_BORDER_COLOR);
            context.outline(left + border, top + border, right - left - 2 * border, bottom - top - 2 * border, DISPLAY_EDGE_COLOR);
        }
        this.renderPlayer(context);
        context.popClip();
    }

    private static void renderBorderTexture(DrawContext context, int left, int top, int right, int bottom, int border){
        // The border's corners are 4 pixels of the texture, its sides get stretched
        int innerWidth = right - left - 2 * border, innerHeight = bottom - top - 2 * border;
        context.texture(DISPLAY_BORDER, left, top, border, border, 0, 0, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, right - border, top, border, border, 12, 0, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, left, bottom - border, border, border, 0, 12, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, right - border, bottom - border, border, border, 12, 12, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, left + border, top, innerWidth, border, 6, 0, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, left + border, bottom - border, innerWidth, border, 6, 12, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, left, top + border, border, innerHeight, 0, 6, 4, 4, 16, 16);
        context.texture(DISPLAY_BORDER, right - border, top + border, border, innerHeight, 12, 6, 4, 4, 16, 16);
    }

    public int getPortalRight(int width){
        return this.toScreenX(width);
    }

    public int getPortalTop(int height){
        return this.toScreenY(height);
    }

    private void updateView(DrawContext context, Rect area, int width, int height, boolean hasFrame){
        int frameBlocks = hasFrame ? 1 : 0;
        float totalWidth = PLAYER_SPACE + width;
        float target = Math.min(MAX_SCALE, Math.min(area.width() / (totalWidth + 2 * frameBlocks), area.height() / (Math.max(height + frameBlocks, PLAYER_HEIGHT) + frameBlocks)));
        // The frame stays visible when it is wider than a block
        if(hasFrame && target < MIN_FRAME_WIDTH)
            target = Math.min((area.width() - 2 * MIN_FRAME_WIDTH) / totalWidth, (float)(area.height() - 2 * MIN_FRAME_WIDTH) / height);
        target = Math.max(0.1f, target);
        if(this.zoom.getTarget() == 0)
            this.zoom.jump(target);
        else
            this.zoom.set(target, context.getClock());
        this.scale = this.zoom.get(context.getClock());

        float frame = hasFrame ? this.getFrameWidth() : 0;
        float usedHeight = Math.max(height * this.scale + frame, PLAYER_HEIGHT * this.scale) + frame;
        float playerSpace = Math.max(MIN_PLAYER_SPACE_PIXELS, PLAYER_SPACE * this.scale);
        this.playerLeft = area.x() + (area.width() - playerSpace - width * this.scale - 2 * frame) / 2;
        this.structureLeft = this.playerLeft + playerSpace + frame;
        this.groundY = area.bottom() - Math.max(0, area.height() - usedHeight) / 2 - frame;
    }

    private float getFrameWidth(){
        return Math.max(MIN_FRAME_WIDTH, this.scale);
    }

    private int toScreenX(float x){
        return Math.round(this.structureLeft + x * this.scale);
    }

    private int toScreenY(float y){
        return Math.round(this.groundY - y * this.scale);
    }

    private void renderFrameBlock(DrawContext context, int x, int y){
        int left = this.toScreenX(x), top = this.toScreenY(y + 1);
        context.blockTexture(FRAME, left, top, this.toScreenX(x + 1) - left, this.toScreenY(y) - top);
    }

    static void renderSurface(DrawContext context, ResourceLocation texture, float blockSize, int left, int top, int right, int bottom, int colour){
        context.pushClip(new Rect(left, top, right - left, bottom - top));
        float size = (float)Math.ceil(MIN_SURFACE_TEXTURE_SIZE / blockSize) * blockSize;
        for(float offsetX = 0; left + offsetX < right; offsetX += size){
            int x = left + Math.round(offsetX), width = left + Math.round(offsetX + size) - x;
            for(float offsetY = 0; top + offsetY < bottom; offsetY += size){
                int y = top + Math.round(offsetY), height = top + Math.round(offsetY + size) - y;
                context.blockTexture(texture, x, y, width, height, colour);
            }
        }
        context.popClip();
    }

    private void renderGround(DrawContext context, Rect area){
        context.fill(area.x(), this.toScreenY(0), area.width(), 1, ThemeColour.TEXT_DISABLED.argb());
    }

    private void renderPlayer(DrawContext context){
        float height = this.scale * PLAYER_HEIGHT;
        if(height < MIN_VISIBLE_PLAYER_PIXELS)
            return;
        height = Math.max(MIN_DRAWN_PLAYER_PIXELS, height);
        float pixel = height / PLAYER_TEXTURE_HEIGHT, top = this.groundY - height;
        // The body parts can't be told apart in the texture when the player is small
        if(height < MIN_TEXTURED_PLAYER_PIXELS){
            this.renderPlayerPart(context, top, pixel, 4, 0, 8, 8, PLAYER_HEAD_COLOR);
            this.renderPlayerPart(context, top, pixel, 0, 8, 16, 12, PLAYER_BODY_COLOR);
            this.renderPlayerPart(context, top, pixel, 4, 20, 8, 12, PLAYER_LEGS_COLOR);
            return;
        }
        for(int[] part : PLAYER_PARTS){
            int x = Math.round(this.playerLeft + part[0] * pixel), y = Math.round(top + part[1] * pixel);
            int partWidth = Math.round(this.playerLeft + (part[0] + part[2]) * pixel) - x, partHeight = Math.round(top + (part[1] + part[3]) * pixel) - y;
            context.texture(PLAYER, x, y, partWidth, partHeight, part[4], part[5], part[2], part[3], 64, 64);
        }
    }

    private void renderPlayerPart(DrawContext context, float top, float pixel, int partX, int partY, int partWidth, int partHeight, int color){
        int x = Math.round(this.playerLeft + partX * pixel), y = Math.round(top + partY * pixel);
        context.fill(x, y, Math.round(this.playerLeft + (partX + partWidth) * pixel) - x, Math.round(top + (partY + partHeight) * pixel) - y, color);
    }
}
