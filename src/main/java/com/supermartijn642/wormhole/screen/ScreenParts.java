package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.render.RenderUtils;
import com.supermartijn642.wormhole.portal.PortalSurface;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.metadata.gui.GuiSpriteScaling;
import net.minecraft.core.Direction;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Draws the parts all of Wormhole's screens are made of.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class ScreenParts {

    public static final int TEXT = 0xffe6edf8;
    public static final int DIM = 0xff98a3b8;
    public static final int GOLD = 0xffffbf45;
    public static final int GREEN = 0xff7be383;
    public static final int LIGHT = 0xff93dbff;
    public static final int WARNING = 0xffff8a80;
    public static final int FAINT = 0xff5f687a;

    /**
     * Order of the colors in the color popup
     */
    public static final DyeColor[] COLORS = {
        DyeColor.WHITE, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.BLACK, DyeColor.BROWN, DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW,
        DyeColor.LIME, DyeColor.GREEN, DyeColor.CYAN, DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.MAGENTA, DyeColor.PINK
    };

    private static final int VEIN_WIDTH = 135, VEIN_HEIGHT = 100;
    private static final int VEIN_NEAR_LENGTH = 28;

    private static final Map<String,ResourceLocation> SPRITES = new HashMap<>();
    private static final Map<DyeColor,ResourceLocation> NEW_SURFACES = new EnumMap<>(DyeColor.class);
    private static final Map<DyeColor,ResourceLocation> CLASSIC_SURFACES = new EnumMap<>(DyeColor.class);

    static{
        for(DyeColor color : DyeColor.values()){
            NEW_SURFACES.put(color, ResourceLocation.fromNamespaceAndPath("wormhole", "portal/new/portal_" + color.getSerializedName()));
            CLASSIC_SURFACES.put(color, ResourceLocation.fromNamespaceAndPath("wormhole", "portal/portal_" + color.getSerializedName()));
        }
    }

    /**
     * @return the names of all sprites which should be added to the gui atlas
     */
    public static List<String> getSpriteNames(){
        List<String> names = new ArrayList<>();
        addAll(names, "window", "title", "inset", "plate", "popup", "slot", "clamp_top", "drop_marker", "scroll_track", "swatch_26_mark");
        addStates(names, "tab", "", "_hovered", "_selected");
        for(String color : new String[]{"blue", "red", "steel"})
            addStates(names, "button_" + color, "", "_hovered", "_disabled");
        for(String side : new String[]{"left", "middle", "right"})
            addStates(names, "choice_" + side, "", "_hovered", "_selected");
        addStates(names, "choice_box", "_on", "_on_hovered", "_off", "_off_hovered");
        addStates(names, "switch", "_on", "_on_hovered", "_off", "_off_hovered");
        addStates(names, "dropdown", "", "_hovered", "_open");
        addStates(names, "field", "", "_focused", "_error", "_disabled");
        addStates(names, "row", "", "_hovered", "_selected", "_empty", "_removed", "_dragged");
        addStates(names, "scroll_thumb", "", "_hovered");
        for(int size : new int[]{11, 13, 14, 26})
            addStates(names, "swatch_" + size, "", "_hovered", "_selected", "_random");
        for(int height : new int[]{7, 9, 11})
            addStates(names, "bar_" + height, "_empty", "_filled");
        addStates(names, "bar_7", "_fuel_empty", "_coal", "_ender");
        addStates(names, "lamp", "_green", "_off", "_blue", "_red");
        addStates(names, "dimension", "_overworld", "_nether", "_end", "_modded");
        addStates(names, "icon", "_bin", "_bolt", "_check", "_down", "_find", "_go", "_grip", "_link", "_pen", "_pin", "_plus", "_redstone", "_ring", "_undo", "_warning");
        for(String ornament : new String[]{"lens", "slot_h", "slot_v", "vein_h", "vein_v", "vein_near_left", "vein_near_right", "vein_near_top", "vein_near_bottom"})
            addStates(names, ornament, "_on", "_off");
        return names;
    }

    private static void addAll(List<String> names, String... parts){
        names.addAll(List.of(parts));
    }

    private static void addStates(List<String> names, String part, String... states){
        for(String state : states)
            names.add(part + state);
    }

    public static void sprite(PoseStack poseStack, String part, float x, float y, float width, float height){
        // The sprite's scaling type only applies to whole coordinates, the parts which are drawn between pixels are all stretched.
        // Nine slices are drawn here rather than by Minecraft, which draws their right edge as wide as their left edge.
        TextureAtlasSprite sprite = getGuiSprite(part);
        if(x == (int)x && y == (int)y && width == (int)width && height == (int)height
            && ClientUtils.getMinecraft().getGuiSprites().getSpriteScaling(sprite) instanceof GuiSpriteScaling.NineSlice nineSlice)
            draw(sprite, -1, buffer -> nineSlice(buffer, poseStack, sprite, nineSlice, (int)x, (int)y, (int)width, (int)height));
        else
            quad(poseStack, sprite, x, y, width, height, 0, 0, 1, 1, -1);
    }

    private static void nineSlice(VertexConsumer buffer, PoseStack poseStack, TextureAtlasSprite sprite, GuiSpriteScaling.NineSlice scaling, int x, int y, int width, int height){
        GuiSpriteScaling.NineSlice.Border border = scaling.border();
        int left = Math.min(border.left(), width / 2), right = Math.min(border.right(), width / 2);
        int top = Math.min(border.top(), height / 2), bottom = Math.min(border.bottom(), height / 2);
        // For each column and row: start in the sprite, size in the sprite, start on the screen, size on the screen
        int[][] columns = {{0, left, x, left}, {left, scaling.width() - left - right, x + left, width - left - right}, {scaling.width() - right, right, x + width - right, right}};
        int[][] rows = {{0, top, y, top}, {top, scaling.height() - top - bottom, y + top, height - top - bottom}, {scaling.height() - bottom, bottom, y + height - bottom, bottom}};
        for(int[] column : columns){
            for(int[] row : rows){
                // Edges and the center are tiled
                for(int offsetX = 0; offsetX < column[3]; offsetX += column[1]){
                    for(int offsetY = 0; offsetY < row[3]; offsetY += row[1]){
                        int partWidth = Math.min(column[1], column[3] - offsetX), partHeight = Math.min(row[1], row[3] - offsetY);
                        vertices(buffer, poseStack, sprite, column[2] + offsetX, row[2] + offsetY, partWidth, partHeight,
                            (float)column[0] / scaling.width(), (float)row[0] / scaling.height(),
                            (float)partWidth / scaling.width(), (float)partHeight / scaling.height());
                    }
                }
            }
        }
    }

    private static ResourceLocation getSprite(String part){
        return SPRITES.computeIfAbsent(part, name -> ResourceLocation.fromNamespaceAndPath("wormhole", "gui/parts/" + name));
    }

    private static TextureAtlasSprite getGuiSprite(String part){
        return ClientUtils.getMinecraft().getGuiSprites().getSprite(getSprite(part));
    }

    /**
     * Draws a part of a sprite, the part is given as fractions of the sprite's size.
     */
    private static void quad(PoseStack poseStack, TextureAtlasSprite sprite, float x, float y, float width, float height, float u, float v, float uWidth, float vHeight, int color){
        draw(sprite, color, buffer -> vertices(buffer, poseStack, sprite, x, y, width, height, u, v, uWidth, vHeight));
    }

    /**
     * Draws the given quads of the sprite over everything that has been drawn already.
     */
    private static void draw(TextureAtlasSprite sprite, int color, Consumer<VertexConsumer> quads){
        RenderSystem.setShaderTexture(0, sprite.atlasLocation());
        // The shader with vertex colors leaves out faint pixels, so the color is set for the whole draw call
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        quads.accept(buffer);
        MeshData mesh = buffer.build();
        if(mesh != null)
            BufferUploader.drawWithShader(mesh);
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static void vertices(VertexConsumer buffer, PoseStack poseStack, TextureAtlasSprite sprite, float x, float y, float width, float height, float u, float v, float uWidth, float vHeight){
        float u0 = sprite.getU(u), u1 = sprite.getU(u + uWidth), v0 = sprite.getV(v), v1 = sprite.getV(v + vHeight);
        Matrix4f matrix = poseStack.last().pose();
        buffer.addVertex(matrix, x, y + height, 0).setUv(u0, v1);
        buffer.addVertex(matrix, x + width, y + height, 0).setUv(u1, v1);
        buffer.addVertex(matrix, x + width, y, 0).setUv(u1, v0);
        buffer.addVertex(matrix, x, y, 0).setUv(u0, v0);
    }

    /**
     * Draws something over what has been drawn already, text included.
     */
    public static void onTop(PoseStack poseStack, Runnable rendering){
        poseStack.pushPose();
        // Sprites are drawn over each other in order, but text also compares depth
        poseStack.translate(0, 0, 1);
        rendering.run();
        poseStack.popPose();
    }

    /**
     * @param lit whether the lights in the window are on
     */
    public static void window(PoseStack poseStack, int x, int y, int width, int height, boolean lit){
        sprite(poseStack, "window", x, y, width, height);

        String state = lit ? "_on" : "_off";
        int right = x + width, bottom = y + height;
        // Lines along the edges, smaller windows show a part of them
        int veinWidth = Math.min(VEIN_WIDTH, width - 42), veinHeight = Math.min(VEIN_HEIGHT, height - 42);
        float veinU = (float)veinWidth / VEIN_WIDTH, veinV = (float)veinHeight / VEIN_HEIGHT;
        for(int veinY : new int[]{y + 6, bottom - 7}){
            quad(poseStack, getGuiSprite("vein_h" + state), x + 21, veinY, veinWidth, 1, 0, 0, veinU, 1, -1);
            quad(poseStack, getGuiSprite("vein_h" + state), right - 21 - veinWidth, veinY, veinWidth, 1, 1 - veinU, 0, veinU, 1, -1);
        }
        for(int veinX : new int[]{x + 6, right - 7}){
            quad(poseStack, getGuiSprite("vein_v" + state), veinX, y + 21, 1, veinHeight, 0, 0, 1, veinV, -1);
            quad(poseStack, getGuiSprite("vein_v" + state), veinX, bottom - 21 - veinHeight, 1, veinHeight, 0, 1 - veinV, 1, veinV, -1);
        }
        for(int veinY : new int[]{y + 6, bottom - 7}){
            sprite(poseStack, "vein_near_left" + state, x + 21, veinY, VEIN_NEAR_LENGTH, 1);
            sprite(poseStack, "vein_near_right" + state, right - 21 - VEIN_NEAR_LENGTH, veinY, VEIN_NEAR_LENGTH, 1);
        }
        for(int veinX : new int[]{x + 6, right - 7}){
            sprite(poseStack, "vein_near_top" + state, veinX, y + 21, 1, VEIN_NEAR_LENGTH);
            sprite(poseStack, "vein_near_bottom" + state, veinX, bottom - 21 - VEIN_NEAR_LENGTH, 1, VEIN_NEAR_LENGTH);
        }
        // Corners
        for(int cornerY : new int[]{0, 1}){
            for(int cornerX : new int[]{0, 1}){
                sprite(poseStack, "slot_h" + state, cornerX == 0 ? x + 14 : right - 14 - 4, cornerY == 0 ? y + 5 : bottom - 5 - 3, 4, 3);
                sprite(poseStack, "slot_v" + state, cornerX == 0 ? x + 5 : right - 5 - 3, cornerY == 0 ? y + 14 : bottom - 14 - 4, 3, 4);
                sprite(poseStack, "lens" + state, cornerX == 0 ? x + 3 : right - 3 - 7, cornerY == 0 ? y + 3 : bottom - 3 - 7, 7, 7);
            }
        }
        sprite(poseStack, "clamp_top", x + (width - 38) / 2, y, 38, 9);
        sprite(poseStack, "clamp_top", x + (width - 38) / 2, bottom - 9, 38, 9);
    }

    /**
     * Draws the title bar of a window.
     * @param maxTextWidth space there is for the title
     * @return the x-coordinate where the title's text ends
     */
    public static int title(PoseStack poseStack, int windowX, int windowY, int windowWidth, Component title, int maxTextWidth){
        sprite(poseStack, "title", windowX + 10, windowY + 9, windowWidth - 20, 15);
        text(poseStack, title, windowX + 16, windowY + 13, TEXT, maxTextWidth);
        return windowX + 16 + Math.min(maxTextWidth, width(title));
    }

    public static void icon(PoseStack poseStack, String icon, float x, float y, int color){
        quad(poseStack, getGuiSprite("icon_" + icon), x, y, 7, 7, 0, 0, 1, 1, color);
    }

    public static void lamp(PoseStack poseStack, String color, float x, float y){
        sprite(poseStack, "lamp_" + color, x, y, 5, 5);
    }

    public static void dimension(PoseStack poseStack, ResourceKey<Level> dimension, float x, float y){
        String name = dimension == Level.OVERWORLD ? "overworld" : dimension == Level.NETHER ? "nether" : dimension == Level.END ? "end" : "modded";
        sprite(poseStack, "dimension_" + name, x, y, 8, 8);
    }

    /**
     * Draws a bar for energy.
     * @param filled part of the bar which is filled, between 0 and 1
     */
    public static void bar(PoseStack poseStack, int x, int y, int width, int height, float filled){
        bar(poseStack, "bar_" + height + "_empty", "bar_" + height + "_filled", x, y, width, height, filled);
    }

    /**
     * Draws a bar for how much of the fuel is left.
     * @param fuel   either "coal" or "ender"
     * @param filled part of the bar which is filled, between 0 and 1
     */
    public static void fuelBar(PoseStack poseStack, String fuel, int x, int y, int width, float filled){
        bar(poseStack, "bar_7_fuel_empty", "bar_7_" + fuel, x, y, width, 7, filled);
    }

    private static void bar(PoseStack poseStack, String emptySprite, String filledSprite, int x, int y, int width, int height, float filled){
        sprite(poseStack, emptySprite, x, y, width, height);
        if(filled <= 0)
            return;
        ScreenUtils.withScissor(poseStack, x, y, 1 + Math.max(1, Math.round((width - 2) * Math.min(1, filled))), height,
            () -> sprite(poseStack, filledSprite, x, y, width, height));
    }

    /**
     * Draws the surface of a portal in a frame.
     * @param size  size of the frame, one of 11, 13, 14, 26
     * @param color color of the portal, {@code null} for random
     * @param state one of "", "_hovered", "_selected"
     */
    public static void swatch(PoseStack poseStack, int x, int y, int size, DyeColor color, String state){
        swatch(poseStack, x, y, size, color, PortalSurface.NEW, state);
    }

    public static void swatch(PoseStack poseStack, int x, int y, int size, DyeColor color, PortalSurface portalSurface, String state){
        int inner = size - 2;
        if(color == null)
            sprite(poseStack, "swatch_" + size + "_random", x + 1, y + 1, inner, inner);
        else{
            TextureAtlasSprite surface = getSurface(color, portalSurface);
            for(int offsetX = 0; offsetX < inner; offsetX += 16){
                for(int offsetY = 0; offsetY < inner; offsetY += 16){
                    int width = Math.min(16, inner - offsetX), height = Math.min(16, inner - offsetY);
                    // Small swatches show the center of the surface
                    float u = inner < 16 ? (16 - inner) / 2 / 16f : 0;
                    // Surfaces are see-through, drawing them twice keeps the color clear on dark backgrounds
                    for(int i = 0; i < 2; i++)
                        quad(poseStack, surface, x + 1 + offsetX, y + 1 + offsetY, width, height, u, u, width / 16f, height / 16f, -1);
                }
            }
        }
        sprite(poseStack, "swatch_" + size + state, x, y, size, size);
    }

    /**
     * @param color color of the portal, {@code null} for random
     */
    public static TextureAtlasSprite getSurface(DyeColor color, PortalSurface surface){
        return ClientUtils.getMinecraft().getModelManager().getAtlas(TextureAtlas.LOCATION_BLOCKS)
            .getSprite((surface == PortalSurface.NEW ? NEW_SURFACES : CLASSIC_SURFACES).get(color == null ? DyeColor.WHITE : color));
    }

    public static void text(PoseStack poseStack, FormattedText text, float x, float y, int color){
        MultiBufferSource.BufferSource bufferSource = RenderUtils.getMainBufferSource();
        ClientUtils.getFontRenderer().drawInBatch(Language.getInstance().getVisualOrder(text), x, y, color, true, poseStack.last().pose(), bufferSource, Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
        bufferSource.endBatch();
    }

    /**
     * Draws text which ends in dots when it is wider than the given width.
     */
    public static void text(PoseStack poseStack, FormattedText text, float x, float y, int color, int maxWidth){
        Font font = ClientUtils.getFontRenderer();
        if(font.width(text) > maxWidth){
            int cutoff = maxWidth - font.width(CommonComponents.ELLIPSIS);
            text = cutoff >= 0 ? FormattedText.composite(font.substrByWidth(text, cutoff), CommonComponents.ELLIPSIS) : font.substrByWidth(CommonComponents.ELLIPSIS, Math.max(0, maxWidth));
        }
        text(poseStack, text, x, y, color);
    }

    public static void textRight(PoseStack poseStack, FormattedText text, float right, float y, int color){
        text(poseStack, text, right - ClientUtils.getFontRenderer().width(text), y, color);
    }

    public static void textCentered(PoseStack poseStack, FormattedText text, float center, float y, int color){
        text(poseStack, text, center - ClientUtils.getFontRenderer().width(text) / 2, y, color);
    }

    public static int width(FormattedText text){
        return ClientUtils.getFontRenderer().width(text);
    }

    /**
     * Renders tooltips relative to the screen rather than the window, since they only stay inside the screen that way.
     * @param renderer renders the tooltips for the given mouse position
     */
    public static void tooltips(WidgetRenderContext context, int mouseX, int mouseY, BiConsumer<Integer,Integer> renderer){
        int offsetX = context.windowWidgetXOffset(), offsetY = context.windowWidgetYOffset();
        context.poseStack().pushPose();
        context.poseStack().translate(-offsetX, -offsetY, 0);
        renderer.accept(mouseX + offsetX, mouseY + offsetY);
        context.poseStack().popPose();
    }

    /**
     * @return the lines of the text when it is split to fit in the given width
     */
    public static List<Component> wrap(Component text, int maxWidth){
        List<Component> lines = new ArrayList<>();
        for(FormattedText line : ClientUtils.getFontRenderer().getSplitter().splitLines(text, maxWidth, Style.EMPTY))
            lines.add(Component.literal(line.getString()).withStyle(text.getStyle()));
        return lines;
    }

    /**
     * @return coordinates like "12, 64, 230"
     */
    public static Component position(int x, int y, int z){
        return TextComponents.translation("wormhole.screen.position", x, y, z).get();
    }

    /**
     * @return coordinates and direction like "12, 64, 230 facing north"
     */
    public static Component location(int x, int y, int z, float yaw){
        return TextComponents.translation("wormhole.screen.location", x, y, z, TextComponents.translation("wormhole.direction." + Direction.fromYRot(yaw).getSerializedName()).get()).get();
    }

    /**
     * @return the energy with its unit, or without it when that doesn't fit in the given width
     */
    public static Component energy(int energy, int maxWidth){
        Component text = Component.literal(EnergyFormat.formatEnergyWithUnit(energy));
        return width(text) <= maxWidth ? text : Component.literal(EnergyFormat.formatEnergy(energy));
    }

    /**
     * @return the number of targets like "3 / 5 targets", or just "3 / 5" when that doesn't fit in the given width
     */
    public static Component targetCount(int targets, int capacity, int maxWidth){
        Component text = TextComponents.translation("wormhole.screen.target_count", targets, capacity).get();
        return width(text) <= maxWidth ? text : Component.literal(targets + " / " + capacity);
    }

    /**
     * @return the stored energy and capacity, or just the stored energy when both don't fit in the given width
     */
    public static Component storedEnergy(int energy, int capacity, int maxWidth){
        Component text = Component.literal(EnergyFormat.formatCapacityWithUnit(energy, capacity));
        return width(text) <= maxWidth ? text : Component.literal(EnergyFormat.formatEnergyWithUnit(energy));
    }
}
