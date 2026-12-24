package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.render.CustomBlockEntityRenderer;
import com.supermartijn642.core.render.RenderConfiguration;
import com.supermartijn642.core.render.RenderStateConfiguration;
import com.supermartijn642.wormhole.portal.PortalSurface;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.screen.ScreenParts;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import org.lwjgl.opengl.GL11;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Renders the content of a whole screen from the display in its top left corner. The panel itself is part of the block models.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplayRenderer implements CustomBlockEntityRenderer<PortalDisplayBlockEntity> {

    /**
     * Distance between the center of a block and the content, which is between the background and the border of the panel
     */
    private static final float DEPTH = 0.3875f;
    /**
     * Distance between things in front of each other in pixels
     */
    private static final float LAYER = 0.064f;
    private static final float MIN_TEXT_SCALE = 0.2f, MAX_TEXT_SCALE = 4;
    private static final int ACTIVE_BACKGROUND = 0x5093dbff, HOVERED_BACKGROUND = 0x38ffffff, ACTIVE_HOVERED_BACKGROUND = 0x80a8e2ff;
    /**
     * Colors of the segments of the energy bar from top to bottom
     */
    private static final int[] BAR_FILLED = {0xff7cc8ff, 0xff3d9bf0, 0xff1f5cbf}, BAR_EMPTY = {0xff252c3d, 0xff1f2534, 0xff1a1f2d};
    private static final int CLOSED_SURFACE = 0xff5a5a5a;
    /**
     * Lightmap coordinate of full block and sky light
     */
    private static final float FULL_BRIGHT = 240;
    private static final EnumDyeColor[] RANDOM_COLORS = {EnumDyeColor.RED, EnumDyeColor.YELLOW, EnumDyeColor.BLUE, EnumDyeColor.LIME};
    private static final RenderConfiguration QUADS = RenderConfiguration.create(
        "wormhole", "portal_display_quads", DefaultVertexFormats.POSITION_COLOR, RenderConfiguration.PrimitiveType.QUADS,
        RenderStateConfiguration.builder()
            .useTranslucentTransparency()
            .disableTexture()
            .disableCulling()
            .disableLighting()
            .useLessThanOrEqualDepthTest()
            .build()
    );

    @Override
    public void render(PortalDisplayBlockEntity entity, float partialTicks, int combinedOverlay, float alpha){
        IBlockState blockState = entity.getBlockState();
        if(!(blockState.getBlock() instanceof PortalDisplayBlock))
            return;
        boolean isOrigin = !blockState.getValue(PortalDisplayBlock.LEFT) && !blockState.getValue(PortalDisplayBlock.UP);
        DisplayContent content = isOrigin ? entity.getContent() : null;
        if(content == null)
            return;
        DisplayOrientation orientation = blockState.getValue(PortalDisplayBlock.ORIENTATION);

        // The content has the same brightness from all sides and doesn't depend on the light at the block
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING), blend = GL11.glIsEnabled(GL11.GL_BLEND), alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
        GlStateManager.disableLighting();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, FULL_BRIGHT, FULL_BRIGHT);

        // Move to the top left corner of the screen, with 16 pixels per block and y going down
        GlStateManager.pushMatrix();
        GlStateManager.translate(0.5f, 0.5f, 0.5f);
        rotate(orientation);
        GlStateManager.translate(-0.5f, 0.5f, -DEPTH);
        GlStateManager.scale(1 / 16f, -1 / 16f, 1 / 16f);
        if(content.state() == DisplayContent.State.NOT_LOADED)
            renderNotLoaded(content);
        else switch(content.mode()){
            case COLOR:
                renderSurface(content);
                break;
            case TARGET:
                renderTarget(content);
                break;
            case TARGET_LIST:
                renderTargetList(content, getHoveredEntry(entity, content, orientation));
                break;
            case STATUS:
                renderStatus(content);
                break;
        }
        GlStateManager.popMatrix();

        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
        GlStateManager.color(1, 1, 1, 1);
        if(lighting)
            GlStateManager.enableLighting();
        if(alphaTest)
            GlStateManager.enableAlpha();
        else
            GlStateManager.disableAlpha();
        if(!blend)
            GlStateManager.disableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
    }

    /**
     * @return the target which would be opened if the player clicks now
     */
    private static DisplayContent.Entry getHoveredEntry(PortalDisplayBlockEntity entity, DisplayContent content, DisplayOrientation orientation){
        RayTraceResult hit = ClientUtils.getMinecraft().objectMouseOver;
        if(hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK || hit.sideHit != orientation.front() || ClientUtils.getPlayer().isSneaking())
            return null;
        // The player must be looking at this screen
        BlockPos pos = hit.getBlockPos(), origin = entity.getPos();
        EnumFacing front = orientation.front();
        int depth = (pos.getX() - origin.getX()) * front.getFrontOffsetX() + (pos.getY() - origin.getY()) * front.getFrontOffsetY() + (pos.getZ() - origin.getZ()) * front.getFrontOffsetZ();
        if(depth != 0 || !(ClientUtils.getWorld().getBlockState(pos).getBlock() instanceof PortalDisplayBlock))
            return null;
        return entity.getEntryAt(new DisplayScreen(origin, content.width(), content.height(), orientation), hit.hitVec);
    }

    private static void rotate(DisplayOrientation orientation){
        EnumFacing top = orientation.top(), front = orientation.front();
        if(front.getAxis().isHorizontal()){
            GlStateManager.rotate(-front.getHorizontalAngle(), 0, 1, 0);
            return;
        }
        // Lying down or hanging, turned such that the top points the right way
        GlStateManager.rotate((front == EnumFacing.UP ? 180 : 0) - top.getHorizontalAngle(), 0, 1, 0);
        GlStateManager.rotate(front == EnumFacing.UP ? -90 : 90, 1, 0, 0);
    }

    private static void renderSurface(DisplayContent content){
        if(content.state() == DisplayContent.State.NO_PORTAL)
            return;
        TextureAtlasSprite sprite = ScreenParts.getSurface(content.color(), content.surface());
        int color = content.state() == DisplayContent.State.OPEN ? 0xffffffff : CLOSED_SURFACE;
        for(int row = 0; row < content.height(); row++){
            for(int column = 0; column < content.width(); column++)
                renderSprite(sprite, column * 16, row * 16, 16, 0, 1, color);
        }
    }

    /**
     * Renders a square with the surface of a portal.
     * @param color color of the portal, {@code null} if it is random
     */
    private static void renderSwatch(EnumDyeColor color, PortalSurface surface, float x, float y, float size){
        if(color != null){
            renderSprite(ScreenParts.getSurface(color, surface), x, y, size, 1, 0.5f, 0xffffffff);
            return;
        }
        for(int i = 0; i < 4; i++)
            renderSprite(ScreenParts.getSurface(RANDOM_COLORS[i], surface), x + i % 2 * size / 2, y + i / 2 * size / 2, size / 2, 1, 0.25f, 0xffffffff);
    }

    /**
     * @param part which part of the width and height of the sprite is used
     */
    private static void renderSprite(TextureAtlasSprite sprite, float x, float y, float size, int layer, float part, int color){
        ClientUtils.getTextureManager().bindTexture(TextureMap.LOCATION_BLOCKS_TEXTURE);
        GlStateManager.disableAlpha();
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX_COLOR);
        for(int corner = 0; corner < 4; corner++){
            boolean right = corner == 2 || corner == 3, bottom = corner == 1 || corner == 2;
            buffer.pos(x + (right ? size : 0), y + (bottom ? size : 0), layer * LAYER)
                .tex(sprite.getInterpolatedU(right ? part * 16 : 0), sprite.getInterpolatedV(bottom ? part * 16 : 0))
                .color(color >> 16 & 255, color >> 8 & 255, color & 255, color >>> 24)
                .endVertex();
        }
        tessellator.draw();
    }

    private static void renderTarget(DisplayContent content){
        List<Line> lines = new ArrayList<>();
        DisplayContent.Target target = content.target();
        if(target == null)
            lines.add(getMissingLine(content, "wormhole.portal_display.no_target"));
        else{
            lines.add(new Line(TextComponents.string(target.name()).get(), ScreenParts.LIGHT, 1));
            if(content.height() > 1){
                lines.add(new Line(PortalTarget.getDimensionDisplayName(target.dimensionId(), target.dimensionName()), ScreenParts.TEXT));
                if(target.distance() >= 0){
                    // Minecraft's font doesn't have the non-breaking spaces some languages use between digits
                    String distance = NumberFormat.getIntegerInstance(ClientUtils.getMinecraft().getLanguageManager().getCurrentLanguage().getJavaLocale()).format(target.distance()).replace('\u00A0', ' ').replace('\u202F', ' ');
                    lines.add(new Line(TextComponents.translation("wormhole.portal_display.distance", distance).get(), ScreenParts.DIM));
                }
                if(content.travelCost() > 0)
                    lines.add(getTravelCostLine(content));
            }
        }
        renderLines(content, lines);
    }

    private static void renderStatus(DisplayContent content){
        List<Line> lines = new ArrayList<>();
        switch(content.state()){
            case NO_PORTAL:
            case NOT_LOADED:
                lines.add(getMissingLine(content, null));
                break;
            case CLOSED:
                lines.add(new Line(TextComponents.translation("wormhole.portal.screen.status.closed").get(), ScreenParts.DIM, 1));
                break;
            case LOW_ENERGY:
                lines.add(new Line(TextComponents.translation("wormhole.portal.screen.status.low_energy").get(), ScreenParts.WARNING, 1));
                break;
            case OPEN:
                lines.add(new Line(TextComponents.translation("wormhole.portal.screen.status.open").get(), ScreenParts.GREEN, 1));
                break;
        }
        if(content.capacity() > 0){
            lines.add(new Line(null, 0));
            lines.add(new Line(TextComponents.string(EnergyFormat.formatCapacityWithUnit(content.energy(), content.capacity())).get(), ScreenParts.TEXT));
            if(content.idleCost() > 0)
                lines.add(new Line(TextComponents.translation("wormhole.portal_display.idle_cost", EnergyFormat.formatEnergyPerTick(content.idleCost())).get(), ScreenParts.DIM));
            if(content.travelCost() > 0)
                lines.add(getTravelCostLine(content));
        }
        renderLines(content, lines);
    }

    private static Line getTravelCostLine(DisplayContent content){
        return new Line(TextComponents.translation("wormhole.portal_display.travel_cost", EnergyFormat.formatEnergyWithUnit(content.travelCost())).get(), ScreenParts.DIM);
    }

    private static Line getMissingLine(DisplayContent content, String key){
        return new Line(TextComponents.translation(content.state() == DisplayContent.State.NO_PORTAL ? "wormhole.portal_display.no_portal" : key).get(), ScreenParts.DIM, 1);
    }

    /**
     * Renders that the area of the portal isn't loaded, split over as many lines as makes the text the largest.
     */
    private static void renderNotLoaded(DisplayContent content){
        String text = TextComponents.translation("wormhole.portal_display.not_loaded").get().getFormattedText();
        FontRenderer font = ClientUtils.getFontRenderer();
        int textWidth = font.getStringWidth(text), longestWord = 0;
        for(String word : text.split(" "))
            longestWord = Math.max(longestWord, font.getStringWidth(word));

        float width = content.width() * 16 - 2 * getPaddingX(content), height = content.height() * 16 - 2 * getPaddingY(content);
        List<String> best = Collections.singletonList(text);
        float bestScale = 0;
        // A line for every word only looks good on narrow screens
        int maxParts = content.width() == 1 ? 4 : 2;
        for(int parts = 1; parts <= maxParts; parts++){
            List<String> lines = font.listFormattedStringToWidth(text, Math.max(longestWord, textWidth / parts + 1));
            int widest = 1;
            for(String line : lines)
                widest = Math.max(widest, font.getStringWidth(line));
            float scale = Math.min(width / widest, height / (lines.size() * 8));
            if(scale > bestScale){
                best = lines;
                bestScale = scale;
            }
        }
        renderLines(content, best.stream().map(line -> new Line(new TextComponentString(line), ScreenParts.DIM, 1)).collect(Collectors.toList()));
    }

    private static float getPaddingX(DisplayContent content){
        return content.width() == 1 ? 3 : 6;
    }

    private static float getPaddingY(DisplayContent content){
        return content.height() == 1 ? 4 : 6;
    }

    /**
     * Renders lines below each other with the main ones as large as possible.
     */
    private static void renderLines(DisplayContent content, List<Line> lines){
        float paddingX = getPaddingX(content), paddingY = getPaddingY(content);
        float width = content.width() * 16 - 2 * paddingX, height = content.height() * 16 - 2 * paddingY;

        // Sizes relative to the size of the main lines
        FontRenderer font = ClientUtils.getFontRenderer();
        float relativeHeight = 0;
        int mainWidth = 1;
        for(Line line : lines){
            relativeHeight += line.getHeight();
            if(line.size == 1)
                mainWidth = Math.max(mainWidth, font.getStringWidth(line.text));
        }
        float scale = Math.min(MAX_TEXT_SCALE, height / relativeHeight);
        scale = Math.max(MIN_TEXT_SCALE, Math.min(scale, width / mainWidth));

        float y = paddingY + (height - relativeHeight * scale) / 2;
        for(Line line : lines){
            y += line.getGap() * scale;
            if(line.text == null)
                renderBar(paddingX, y, width, Line.BAR_HEIGHT * scale, Math.min(1, (float)content.energy() / content.capacity()));
            else{
                float textScale = Math.max(MIN_TEXT_SCALE, Math.min(line.size * scale, width / Math.max(1, font.getStringWidth(line.text))));
                float textWidth = Math.min(width, font.getStringWidth(line.text) * textScale);
                float x = content.width() == 1 ? paddingX + (width - textWidth) / 2 : paddingX;
                float offsetY = (line.size * scale - textScale) * 4;
                renderText(line.text, x, y + offsetY, textScale, line.color, width);
            }
            y += (line.getHeight() - line.getGap()) * scale;
        }
    }

    /**
     * Renders the energy bar. None of its parts overlap, because which one ends up in front would depend on the position of the camera.
     */
    private static void renderBar(float x, float y, float width, float height, float filled){
        int segments = Math.max(4, Math.round(width / height / 1.5f));
        float gap = height / 6, segmentWidth = (width - gap * (segments - 1)) / segments, stripHeight = height / BAR_FILLED.length;
        BufferBuilder buffer = QUADS.begin();
        for(int segment = 0; segment < segments; segment++){
            float segmentX = x + segment * (segmentWidth + gap);
            float filledWidth = Math.max(0, Math.min(1, filled * segments - segment)) * segmentWidth;
            for(int strip = 0; strip < BAR_FILLED.length; strip++){
                float stripY = y + strip * stripHeight;
                if(filledWidth > 0)
                    addQuad(buffer, segmentX, stripY, filledWidth, stripHeight, BAR_FILLED[strip]);
                if(filledWidth < segmentWidth)
                    addQuad(buffer, segmentX + filledWidth, stripY, segmentWidth - filledWidth, stripHeight, BAR_EMPTY[strip]);
            }
        }
        QUADS.end();
    }

    private static void renderTargetList(DisplayContent content, DisplayContent.Entry hoveredEntry){
        List<DisplayContent.Entry> entries = content.entries();
        if(entries.isEmpty()){
            renderLines(content, Collections.singletonList(getMissingLine(content, "wormhole.portal.screen.no_targets")));
            return;
        }

        DisplayListLayout layout = content.getListLayout();
        float padding = layout.rowHeight / 6, swatchSize = layout.rowHeight - padding, textX = swatchSize + 2 * padding;
        float textWidth = layout.columnWidth - textX - padding;

        // Make all names a bit smaller before cutting off the long ones
        FontRenderer font = ClientUtils.getFontRenderer();
        float maxScale = layout.rowHeight / 11, scale = maxScale;
        for(int i = 0; i < layout.shownEntries; i++)
            scale = Math.min(scale, textWidth / Math.max(1, font.getStringWidth(entries.get(i).name())));
        scale = Math.max(scale, maxScale * 0.6f);
        float textY = (layout.rowHeight - 7 * scale) / 2;

        if(!content.name().isEmpty())
            renderText(content.name(), layout.padding + padding, layout.padding + textY, scale, ScreenParts.GOLD, content.width() * 16 - 2 * (layout.padding + padding));
        for(int i = 0; i < layout.shownEntries; i++){
            DisplayContent.Entry entry = entries.get(i);
            boolean isActive = i == content.active(), isHovered = entry.equals(hoveredEntry);
            float x = layout.getX(i), y = layout.getY(i);
            renderSwatch(entry.color(), content.surface(), x + padding / 2, y + padding / 2, swatchSize);
            if(isActive || isHovered)
                renderQuad(x + swatchSize + padding, y, layout.columnWidth - swatchSize - padding, layout.rowHeight, isActive ? isHovered ? ACTIVE_HOVERED_BACKGROUND : ACTIVE_BACKGROUND : HOVERED_BACKGROUND);
            renderText(entry.name(), x + textX, y + textY, scale, isActive ? ScreenParts.LIGHT : isHovered ? ScreenParts.TEXT : ScreenParts.DIM, textWidth);
        }
        if(layout.shownEntries < entries.size()){
            String text = TextComponents.translation("wormhole.portal_display.more_targets", entries.size() - layout.shownEntries).get().getFormattedText();
            float width = layout.columnWidth - 2 * padding;
            // This has no color in front of it, but lines up with the names when there is enough space
            boolean isAligned = font.getStringWidth(text) * scale <= textWidth;
            float textScale = isAligned ? scale : Math.min(scale, width / font.getStringWidth(text));
            renderText(text, layout.getX(layout.shownEntries) + (isAligned ? textX : padding), layout.getY(layout.shownEntries) + (layout.rowHeight - 7 * textScale) / 2, textScale, ScreenParts.FAINT, width);
        }
    }

    /**
     * Renders text which ends in dots when it is wider than the given width.
     */
    private static void renderText(String text, float x, float y, float scale, int color, float maxWidth){
        FontRenderer font = ClientUtils.getFontRenderer();
        String shownText = text;
        // Allow for rounding errors when the scale was chosen to fit the text
        if(font.getStringWidth(text) * scale > maxWidth + 0.01f){
            String dots = TextFormatting.RESET + "...";
            shownText = font.trimStringToWidth(text, Math.max(0, (int)(maxWidth / scale) - font.getStringWidth(dots))) + dots;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 2 * LAYER);
        GlStateManager.scale(scale, scale, 1);
        font.drawString(shownText, 0, 0, color);
        GlStateManager.popMatrix();
    }

    private static void renderQuad(float x, float y, float width, float height, int color){
        BufferBuilder buffer = QUADS.begin();
        addQuad(buffer, x, y, width, height, color);
        QUADS.end();
    }

    private static void addQuad(BufferBuilder buffer, float x, float y, float width, float height, int color){
        int red = color >> 16 & 255, green = color >> 8 & 255, blue = color & 255, alpha = color >>> 24;
        buffer.pos(x, y, LAYER).color(red, green, blue, alpha).endVertex();
        buffer.pos(x, y + height, LAYER).color(red, green, blue, alpha).endVertex();
        buffer.pos(x + width, y + height, LAYER).color(red, green, blue, alpha).endVertex();
        buffer.pos(x + width, y, LAYER).color(red, green, blue, alpha).endVertex();
    }

    @Override
    public boolean shouldRenderOffScreen(PortalDisplayBlockEntity entity){
        return true;
    }

    private static final class Line {

        private static final float DETAIL_SIZE = 0.6f;
        private static final float BAR_HEIGHT = 3;

        private final String text;
        private final int color;
        private final float size;

        /**
         * @param text {@code null} for the energy bar
         * @param size size of the text relative to the main lines, which have size 1
         */
        private Line(ITextComponent text, int color, float size){
            this.text = text == null ? null : text.getFormattedText();
            this.color = color;
            this.size = size;
        }

        private Line(ITextComponent text, int color){
            this(text, color, DETAIL_SIZE);
        }

        /**
         * @return the space above the line
         */
        private float getGap(){
            return this.size == 1 ? 0 : 2.4f;
        }

        /**
         * @return the height of the line including the space above it
         */
        private float getHeight(){
            return this.getGap() + (this.text == null ? BAR_HEIGHT : 8 * this.size);
        }
    }
}
