package com.supermartijn642.wormhole.screen;

import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalSurface;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.IResource;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.IMetadataSectionSerializer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.JsonUtils;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.DimensionType;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
     * Core Lib gives keys the codes newer versions of the game use
     */
    public static final int KEY_ESCAPE = 256;

    /**
     * Order of the colors in the color popup
     */
    public static final EnumDyeColor[] COLORS = {
        EnumDyeColor.WHITE, EnumDyeColor.SILVER, EnumDyeColor.GRAY, EnumDyeColor.BLACK, EnumDyeColor.BROWN, EnumDyeColor.RED, EnumDyeColor.ORANGE, EnumDyeColor.YELLOW,
        EnumDyeColor.LIME, EnumDyeColor.GREEN, EnumDyeColor.CYAN, EnumDyeColor.LIGHT_BLUE, EnumDyeColor.BLUE, EnumDyeColor.PURPLE, EnumDyeColor.MAGENTA, EnumDyeColor.PINK
    };

    private static final int VEIN_WIDTH = 135, VEIN_HEIGHT = 100;
    private static final int VEIN_NEAR_LENGTH = 28;

    /**
     * Reads how a part is stretched from its metadata file, the same way newer versions of the game do for gui sprites
     */
    private static final IMetadataSectionSerializer<NineSlice> SCALING_SECTION = new IMetadataSectionSerializer<NineSlice>() {
        @Override
        public String getSectionName(){
            return "gui";
        }

        @Override
        public NineSlice deserialize(JsonElement json, Type type, JsonDeserializationContext context){
            JsonObject scaling = JsonUtils.getJsonObject(json.getAsJsonObject(), "scaling");
            if(!JsonUtils.getString(scaling, "type").equals("nine_slice"))
                return null;
            int width = JsonUtils.getInt(scaling, "width"), height = JsonUtils.getInt(scaling, "height");
            JsonElement border = scaling.get("border");
            if(border.isJsonPrimitive()){
                int size = border.getAsInt();
                return new NineSlice(width, height, size, size, size, size);
            }
            JsonObject sides = border.getAsJsonObject();
            return new NineSlice(width, height, JsonUtils.getInt(sides, "left"), JsonUtils.getInt(sides, "top"),
                JsonUtils.getInt(sides, "right"), JsonUtils.getInt(sides, "bottom"));
        }
    };

    private static final String ELLIPSIS = "...";
    private static final Map<String,ResourceLocation> TEXTURES = new HashMap<>();
    private static final Map<ResourceLocation,Optional<NineSlice>> NINE_SLICES = new HashMap<>();
    private static final Map<EnumDyeColor,ResourceLocation> NEW_SURFACES = new EnumMap<>(EnumDyeColor.class);
    private static final Map<EnumDyeColor,ResourceLocation> CLASSIC_SURFACES = new EnumMap<>(EnumDyeColor.class);
    private static final FloatBuffer MODEL_VIEW_MATRIX = BufferUtils.createFloatBuffer(16);

    static{
        // The resource manager uses the same serializer as the resource pack repository
        ClientUtils.getMinecraft().getResourcePackRepository().rprMetadataSerializer.registerMetadataSectionType(SCALING_SECTION, NineSlice.class);
        for(EnumDyeColor color : EnumDyeColor.values()){
            NEW_SURFACES.put(color, new ResourceLocation("wormhole", "portal/new/portal_" + colorName(color)));
            CLASSIC_SURFACES.put(color, new ResourceLocation("wormhole", "portal/portal_" + colorName(color)));
        }
    }

    /**
     * @return the name of the color as textures and translation keys use it
     */
    public static String colorName(EnumDyeColor color){
        // Light gray is still called silver
        return color == EnumDyeColor.SILVER ? "light_gray" : color.getName();
    }

    public static void sprite(String part, float x, float y, float width, float height){
        // The scaling type only applies to whole coordinates, the parts which are drawn between pixels are all stretched
        Region region = getPart(part);
        Optional<NineSlice> scaling = getNineSlice(region.texture());
        if(x == (int)x && y == (int)y && width == (int)width && height == (int)height && scaling.isPresent())
            draw(region, -1, buffer -> nineSlice(buffer, region, scaling.get(), (int)x, (int)y, (int)width, (int)height));
        else
            quad(region, x, y, width, height, 0, 0, 1, 1, -1);
    }

    private static void nineSlice(BufferBuilder buffer, Region region, NineSlice scaling, int x, int y, int width, int height){
        int left = Math.min(scaling.left(), width / 2), right = Math.min(scaling.right(), width / 2);
        int top = Math.min(scaling.top(), height / 2), bottom = Math.min(scaling.bottom(), height / 2);
        // For each column and row: start in the sprite, size in the sprite, start on the screen, size on the screen
        int[][] columns = {{0, left, x, left}, {left, scaling.width() - left - right, x + left, width - left - right}, {scaling.width() - right, right, x + width - right, right}};
        int[][] rows = {{0, top, y, top}, {top, scaling.height() - top - bottom, y + top, height - top - bottom}, {scaling.height() - bottom, bottom, y + height - bottom, bottom}};
        for(int[] column : columns){
            for(int[] row : rows){
                // Edges and the center are tiled
                for(int offsetX = 0; offsetX < column[3]; offsetX += column[1]){
                    for(int offsetY = 0; offsetY < row[3]; offsetY += row[1]){
                        int partWidth = Math.min(column[1], column[3] - offsetX), partHeight = Math.min(row[1], row[3] - offsetY);
                        vertices(buffer, region, column[2] + offsetX, row[2] + offsetY, partWidth, partHeight,
                            (float)column[0] / scaling.width(), (float)row[0] / scaling.height(),
                            (float)partWidth / scaling.width(), (float)partHeight / scaling.height());
                    }
                }
            }
        }
    }

    /**
     * @return the whole texture of a part, each part is drawn from its own file since there is no atlas for gui sprites
     */
    private static Region getPart(String part){
        return new Region(TEXTURES.computeIfAbsent(part, name -> new ResourceLocation("wormhole", "textures/gui/parts/" + name + ".png")), 0, 1, 0, 1);
    }

    private static Optional<NineSlice> getNineSlice(ResourceLocation texture){
        return NINE_SLICES.computeIfAbsent(texture, location -> {
            try(IResource resource = ClientUtils.getMinecraft().getResourceManager().getResource(location)){
                return Optional.ofNullable(resource.getMetadata("gui"));
            }catch(FileNotFoundException e){
                return Optional.empty();
            }catch(IOException | RuntimeException e){
                Wormhole.LOGGER.error("Failed to read the metadata of '" + location + "'", e);
                return Optional.empty();
            }
        });
    }

    /**
     * Has to be called when resources are reloaded, since resource packs can change how parts are stretched.
     */
    public static void clearCache(){
        NINE_SLICES.clear();
    }

    /**
     * Draws a part of a sprite, the part is given as fractions of the sprite's size.
     */
    private static void quad(Region region, float x, float y, float width, float height, float u, float v, float uWidth, float vHeight, int color){
        draw(region, color, buffer -> vertices(buffer, region, x, y, width, height, u, v, uWidth, vHeight));
    }

    /**
     * Draws the given quads of the sprite over everything that has been drawn already.
     */
    private static void draw(Region region, int color, Consumer<BufferBuilder> quads){
        boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        boolean depthTest = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        // Items and tooltips can leave lighting on, which would shade the sprites
        GlStateManager.disableLighting();
        ClientUtils.getTextureManager().bindTexture(region.texture());
        GlStateManager.color((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, (color >>> 24) / 255f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA, GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);
        // The alpha test leaves out faint pixels
        GlStateManager.disableAlpha();
        GlStateManager.disableDepth();
        BufferBuilder buffer = Tessellator.getInstance().getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        quads.accept(buffer);
        Tessellator.getInstance().draw();
        if(lighting)
            GlStateManager.enableLighting();
        if(depthTest)
            GlStateManager.enableDepth();
        if(alphaTest)
            GlStateManager.enableAlpha();
        if(!blend)
            GlStateManager.disableBlend();
        GlStateManager.color(1, 1, 1, 1);
    }

    private static void vertices(BufferBuilder buffer, Region region, float x, float y, float width, float height, float u, float v, float uWidth, float vHeight){
        float regionWidth = region.u1() - region.u0(), regionHeight = region.v1() - region.v0();
        float u0 = region.u0() + regionWidth * u, u1 = region.u0() + regionWidth * (u + uWidth);
        float v0 = region.v0() + regionHeight * v, v1 = region.v0() + regionHeight * (v + vHeight);
        buffer.pos(x, y + height, 0).tex(u0, v1).endVertex();
        buffer.pos(x + width, y + height, 0).tex(u1, v1).endVertex();
        buffer.pos(x + width, y, 0).tex(u1, v0).endVertex();
        buffer.pos(x, y, 0).tex(u0, v0).endVertex();
    }

    /**
     * Draws something over what has been drawn already, text included.
     */
    public static void onTop(Runnable rendering){
        GlStateManager.pushMatrix();
        // Sprites are drawn over each other in order, but text also compares depth
        GlStateManager.translate(0, 0, 1);
        rendering.run();
        GlStateManager.popMatrix();
    }

    /**
     * @param lit whether the lights in the window are on
     */
    public static void window(int x, int y, int width, int height, boolean lit){
        sprite("window", x, y, width, height);

        String state = lit ? "_on" : "_off";
        int right = x + width, bottom = y + height;
        // Lines along the edges, smaller windows show a part of them
        int veinWidth = Math.min(VEIN_WIDTH, width - 42), veinHeight = Math.min(VEIN_HEIGHT, height - 42);
        float veinU = (float)veinWidth / VEIN_WIDTH, veinV = (float)veinHeight / VEIN_HEIGHT;
        for(int veinY : new int[]{y + 6, bottom - 7}){
            quad(getPart("vein_h" + state), x + 21, veinY, veinWidth, 1, 0, 0, veinU, 1, -1);
            quad(getPart("vein_h" + state), right - 21 - veinWidth, veinY, veinWidth, 1, 1 - veinU, 0, veinU, 1, -1);
        }
        for(int veinX : new int[]{x + 6, right - 7}){
            quad(getPart("vein_v" + state), veinX, y + 21, 1, veinHeight, 0, 0, 1, veinV, -1);
            quad(getPart("vein_v" + state), veinX, bottom - 21 - veinHeight, 1, veinHeight, 0, 1 - veinV, 1, veinV, -1);
        }
        for(int veinY : new int[]{y + 6, bottom - 7}){
            sprite("vein_near_left" + state, x + 21, veinY, VEIN_NEAR_LENGTH, 1);
            sprite("vein_near_right" + state, right - 21 - VEIN_NEAR_LENGTH, veinY, VEIN_NEAR_LENGTH, 1);
        }
        for(int veinX : new int[]{x + 6, right - 7}){
            sprite("vein_near_top" + state, veinX, y + 21, 1, VEIN_NEAR_LENGTH);
            sprite("vein_near_bottom" + state, veinX, bottom - 21 - VEIN_NEAR_LENGTH, 1, VEIN_NEAR_LENGTH);
        }
        // Corners
        for(int cornerY : new int[]{0, 1}){
            for(int cornerX : new int[]{0, 1}){
                sprite("slot_h" + state, cornerX == 0 ? x + 14 : right - 14 - 4, cornerY == 0 ? y + 5 : bottom - 5 - 3, 4, 3);
                sprite("slot_v" + state, cornerX == 0 ? x + 5 : right - 5 - 3, cornerY == 0 ? y + 14 : bottom - 14 - 4, 3, 4);
                sprite("lens" + state, cornerX == 0 ? x + 3 : right - 3 - 7, cornerY == 0 ? y + 3 : bottom - 3 - 7, 7, 7);
            }
        }
        sprite("clamp_top", x + (width - 38) / 2, y, 38, 9);
        sprite("clamp_top", x + (width - 38) / 2, bottom - 9, 38, 9);
    }

    /**
     * Draws the title bar of a window.
     * @param maxTextWidth space there is for the title
     * @return the x-coordinate where the title's text ends
     */
    public static int title(int windowX, int windowY, int windowWidth, ITextComponent title, int maxTextWidth){
        sprite("title", windowX + 10, windowY + 9, windowWidth - 20, 15);
        text(title, windowX + 16, windowY + 13, TEXT, maxTextWidth);
        return windowX + 16 + Math.min(maxTextWidth, width(title));
    }

    public static void icon(String icon, float x, float y, int color){
        quad(getPart("icon_" + icon), x, y, 7, 7, 0, 0, 1, 1, color);
    }

    public static void lamp(String color, float x, float y){
        sprite("lamp_" + color, x, y, 5, 5);
    }

    /**
     * @param dimension id of the dimension
     */
    public static void dimension(int dimension, float x, float y){
        String name = dimension == DimensionType.OVERWORLD.getId() ? "overworld" : dimension == DimensionType.NETHER.getId() ? "nether" : dimension == DimensionType.THE_END.getId() ? "end" : "modded";
        sprite("dimension_" + name, x, y, 8, 8);
    }

    /**
     * Draws a bar for energy.
     * @param filled part of the bar which is filled, between 0 and 1
     */
    public static void bar(int x, int y, int width, int height, float filled){
        bar("bar_" + height + "_empty", "bar_" + height + "_filled", x, y, width, height, filled);
    }

    /**
     * Draws a bar for how much of the fuel is left.
     * @param fuel   either "coal" or "ender"
     * @param filled part of the bar which is filled, between 0 and 1
     */
    public static void fuelBar(String fuel, int x, int y, int width, float filled){
        bar("bar_7_fuel_empty", "bar_7_" + fuel, x, y, width, 7, filled);
    }

    private static void bar(String emptySprite, String filledSprite, int x, int y, int width, int height, float filled){
        sprite(emptySprite, x, y, width, height);
        if(filled <= 0)
            return;
        withScissor(x, y, 1 + Math.max(1, Math.round((width - 2) * Math.min(1, filled))), height,
            () -> sprite(filledSprite, x, y, width, height));
    }

    /**
     * Like {@link ScreenUtils#withScissor}, with coordinates relative to the window rather than the screen.
     */
    public static void withScissor(int x, int y, int width, int height, Runnable rendering){
        // Core Lib takes coordinates on the screen
        int[] offset = windowOffset();
        ScreenUtils.withScissor(offset[0] + x, offset[1] + y, width, height, rendering);
    }

    /**
     * @return the x and y position of the window on the screen, widget screens move it there with the model view matrix
     */
    private static int[] windowOffset(){
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, MODEL_VIEW_MATRIX);
        // The matrix is stored column by column
        return new int[]{Math.round(MODEL_VIEW_MATRIX.get(12)), Math.round(MODEL_VIEW_MATRIX.get(13))};
    }

    /**
     * Draws the surface of a portal in a frame.
     * @param size  size of the frame, one of 11, 13, 14, 26
     * @param color color of the portal, {@code null} for random
     * @param state one of "", "_hovered", "_selected"
     */
    public static void swatch(int x, int y, int size, EnumDyeColor color, String state){
        swatch(x, y, size, color, PortalSurface.NEW, state);
    }

    public static void swatch(int x, int y, int size, EnumDyeColor color, PortalSurface portalSurface, String state){
        int inner = size - 2;
        if(color == null)
            sprite("swatch_" + size + "_random", x + 1, y + 1, inner, inner);
        else{
            TextureAtlasSprite sprite = getSurface(color, portalSurface);
            Region surface = new Region(TextureMap.LOCATION_BLOCKS_TEXTURE, sprite.getMinU(), sprite.getMaxU(), sprite.getMinV(), sprite.getMaxV());
            for(int offsetX = 0; offsetX < inner; offsetX += 16){
                for(int offsetY = 0; offsetY < inner; offsetY += 16){
                    int width = Math.min(16, inner - offsetX), height = Math.min(16, inner - offsetY);
                    // Small swatches show the center of the surface
                    float u = inner < 16 ? (16 - inner) / 2 / 16f : 0;
                    // Surfaces are see-through, drawing them twice keeps the color clear on dark backgrounds
                    for(int i = 0; i < 2; i++)
                        quad(surface, x + 1 + offsetX, y + 1 + offsetY, width, height, u, u, width / 16f, height / 16f, -1);
                }
            }
        }
        sprite("swatch_" + size + state, x, y, size, size);
    }

    /**
     * @param color color of the portal, {@code null} for random
     */
    public static TextureAtlasSprite getSurface(EnumDyeColor color, PortalSurface surface){
        return ClientUtils.getMinecraft().getTextureMapBlocks()
            .getAtlasSprite((surface == PortalSurface.NEW ? NEW_SURFACES : CLASSIC_SURFACES).get(color == null ? EnumDyeColor.WHITE : color).toString());
    }

    public static void text(ITextComponent text, float x, float y, int color){
        draw(text.getFormattedText(), x, y, color);
    }

    /**
     * Draws text which ends in dots when it is wider than the given width.
     */
    public static void text(ITextComponent text, float x, float y, int color, int maxWidth){
        FontRenderer font = ClientUtils.getFontRenderer();
        String string = text.getFormattedText();
        if(font.getStringWidth(string) > maxWidth){
            int cutoff = maxWidth - font.getStringWidth(ELLIPSIS);
            // The dots don't take over the formatting of the text
            string = cutoff >= 0 ? font.trimStringToWidth(string, cutoff) + TextFormatting.RESET + ELLIPSIS : font.trimStringToWidth(ELLIPSIS, Math.max(0, maxWidth));
        }
        draw(string, x, y, color);
    }

    private static void draw(String text, float x, float y, int color){
        ClientUtils.getFontRenderer().drawStringWithShadow(text, x, y, color);
    }

    public static void textRight(ITextComponent text, float right, float y, int color){
        text(text, right - width(text), y, color);
    }

    public static void textCentered(ITextComponent text, float center, float y, int color){
        text(text, center - width(text) / 2, y, color);
    }

    public static int width(ITextComponent text){
        return ClientUtils.getFontRenderer().getStringWidth(text.getFormattedText());
    }

    /**
     * Renders tooltips relative to the screen rather than the window, since they only stay inside the screen that way.
     * @param renderer renders the tooltips for the given mouse position
     */
    public static void tooltips(int mouseX, int mouseY, BiConsumer<Integer,Integer> renderer){
        // The window is moved to its position by the model view matrix
        int[] offset = windowOffset();
        GlStateManager.pushMatrix();
        GlStateManager.translate(-offset[0], -offset[1], 0);
        renderer.accept(mouseX + offset[0], mouseY + offset[1]);
        GlStateManager.popMatrix();
    }

    /**
     * @return the lines of the text when it is split to fit in the given width
     */
    public static List<ITextComponent> wrap(ITextComponent text, int maxWidth){
        List<ITextComponent> lines = new ArrayList<>();
        for(String line : ClientUtils.getFontRenderer().listFormattedStringToWidth(text.getUnformattedText(), maxWidth))
            lines.add(new TextComponentString(line).setStyle(text.getStyle().createShallowCopy()));
        return lines;
    }

    /**
     * @return coordinates like "12, 64, 230"
     */
    public static ITextComponent position(int x, int y, int z){
        return TextComponents.translation("wormhole.screen.position", x, y, z).get();
    }

    /**
     * @return coordinates and direction like "12, 64, 230 facing north"
     */
    public static ITextComponent location(int x, int y, int z, float yaw){
        return TextComponents.translation("wormhole.screen.location", x, y, z, TextComponents.translation("wormhole.direction." + EnumFacing.fromAngle(yaw).getName()).get()).get();
    }

    /**
     * @return the energy with its unit, or without it when that doesn't fit in the given width
     */
    public static ITextComponent energy(int energy, int maxWidth){
        ITextComponent text = new TextComponentString(EnergyFormat.formatEnergyWithUnit(energy));
        return width(text) <= maxWidth ? text : new TextComponentString(EnergyFormat.formatEnergy(energy));
    }

    /**
     * @return the number of targets like "3 / 5 targets", or just "3 / 5" when that doesn't fit in the given width
     */
    public static ITextComponent targetCount(int targets, int capacity, int maxWidth){
        ITextComponent text = TextComponents.translation("wormhole.screen.target_count", targets, capacity).get();
        return width(text) <= maxWidth ? text : new TextComponentString(targets + " / " + capacity);
    }

    /**
     * @return the stored energy and capacity, or just the stored energy when both don't fit in the given width
     */
    public static ITextComponent storedEnergy(int energy, int capacity, int maxWidth){
        ITextComponent text = new TextComponentString(EnergyFormat.formatCapacityWithUnit(energy, capacity));
        return width(text) <= maxWidth ? text : new TextComponentString(EnergyFormat.formatEnergyWithUnit(energy));
    }

    /**
     * Region of a texture, as the coordinates of its edges
     */
    private static final class Region {

        private final ResourceLocation texture;
        private final float u0, u1, v0, v1;

        private Region(ResourceLocation texture, float u0, float u1, float v0, float v1){
            this.texture = texture;
            this.u0 = u0;
            this.u1 = u1;
            this.v0 = v0;
            this.v1 = v1;
        }

        public ResourceLocation texture(){
            return this.texture;
        }

        public float u0(){
            return this.u0;
        }

        public float u1(){
            return this.u1;
        }

        public float v0(){
            return this.v0;
        }

        public float v1(){
            return this.v1;
        }

        @Override
        public boolean equals(Object o){
            if(this == o)
                return true;
            if(!(o instanceof Region))
                return false;
            Region other = (Region)o;
            return Objects.equals(this.texture, other.texture) && Float.compare(this.u0, other.u0) == 0 && Float.compare(this.u1, other.u1) == 0
                && Float.compare(this.v0, other.v0) == 0 && Float.compare(this.v1, other.v1) == 0;
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.texture, this.u0, this.u1, this.v0, this.v1);
        }
    }

    /**
     * Size of a part and of the borders which aren't tiled
     */
    private static final class NineSlice implements IMetadataSection {

        private final int width, height, left, top, right, bottom;

        private NineSlice(int width, int height, int left, int top, int right, int bottom){
            this.width = width;
            this.height = height;
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }

        public int width(){
            return this.width;
        }

        public int height(){
            return this.height;
        }

        public int left(){
            return this.left;
        }

        public int top(){
            return this.top;
        }

        public int right(){
            return this.right;
        }

        public int bottom(){
            return this.bottom;
        }

        @Override
        public boolean equals(Object o){
            if(this == o)
                return true;
            if(!(o instanceof NineSlice))
                return false;
            NineSlice other = (NineSlice)o;
            return this.width == other.width && this.height == other.height && this.left == other.left && this.top == other.top
                && this.right == other.right && this.bottom == other.bottom;
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.width, this.height, this.left, this.top, this.right, this.bottom);
        }
    }
}
