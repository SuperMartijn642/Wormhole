package com.supermartijn642.wormhole.preview;

import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayRenderer;
import net.minecraft.world.item.ItemStack;

import java.text.NumberFormat;

public class WormholePreviews {

    static final int PREFERRED_WIDTH = 150, PREFERRED_HEIGHT = 100;
    static final float SMALL_TEXT_SCALE = 0.75f;
    static final float FADED_ALPHA = 0.5f;

    private static final int WIDE_WIDTH = 200;
    private static final int LOW_HEIGHT = 60;
    private static final int MILLION = 1000000;

    public static Widget teleportCost(PreviewContext context){
        return new TeleportCostPreview(context);
    }

    public static Widget openPortal(PreviewContext context){
        return new OpenPortalPreview(context, true, -1);
    }

    public static Widget energyStorage(PreviewContext context){
        return new OpenPortalPreview(context, false, -1);
    }

    public static Widget stabilizerEnergy(PreviewContext context){
        return new OpenPortalPreview(context, false, 0);
    }

    public static Widget basicCellEnergy(PreviewContext context){
        return new OpenPortalPreview(context, false, 1);
    }

    public static Widget advancedCellEnergy(PreviewContext context){
        return new OpenPortalPreview(context, false, 2);
    }

    public static Widget largestPortal(PreviewContext context){
        return LargestSizePreview.create(context, false);
    }

    public static Widget largestDisplay(PreviewContext context){
        return LargestSizePreview.create(context, true);
    }

    public static Widget corners(PreviewContext context){
        return CornersPreview.create(context);
    }

    public static Widget dimensionalCore(PreviewContext context){
        return new DimensionalCorePreview(context);
    }

    public static Widget targets(PreviewContext context){
        return new TargetsOverviewPreview(context);
    }

    public static Widget basicDeviceTargets(PreviewContext context){
        return new TargetsPreview(context, WormholeConfig.basicDeviceTargetCount, new ItemStack(Wormhole.target_device));
    }

    public static Widget advancedDeviceTargets(PreviewContext context){
        return new TargetsPreview(context, WormholeConfig.advancedDeviceTargetCount, new ItemStack(Wormhole.advanced_target_device));
    }

    public static Widget stabilizerTargets(PreviewContext context){
        return new TargetsPreview(context, WormholeConfig.stabilizerTargetCapacity, new ItemStack(Wormhole.portal_stabilizer));
    }

    public static Widget basicCellTargets(PreviewContext context){
        return new TargetsPreview(context, WormholeConfig.basicTargetCellCapacity, new ItemStack(Wormhole.basic_target_cell));
    }

    public static Widget advancedCellTargets(PreviewContext context){
        return new TargetsPreview(context, WormholeConfig.advancedTargetCellCapacity, new ItemStack(Wormhole.advanced_target_cell));
    }

    public static Widget generators(PreviewContext context){
        return new GeneratorsPreview(context);
    }

    public static Widget coalGenerator(PreviewContext context){
        return new GeneratorPreview(context, false);
    }

    public static Widget enderGenerator(PreviewContext context){
        return new GeneratorPreview(context, true);
    }

    static boolean hasTextBeside(Rect bounds){
        return bounds.width() >= WIDE_WIDTH || isLow(bounds);
    }

    static boolean isLow(Rect bounds){
        return bounds.height() < LOW_HEIGHT;
    }

    static Message message(String key, Object... arguments){
        String translationKey = "wormhole.config_preview." + key;
        return Message.translatable(translationKey, translationKey, arguments);
    }

    static String text(TextMetrics metrics, String key, Object... arguments){
        return metrics.translate(message(key, arguments));
    }

    static String formatNumber(TextMetrics metrics, double number){
        // Numbers which would be rounded to 1000 million are shown as a billion
        if(number >= 999.95 * MILLION)
            return text(metrics, "number.billions", formatFraction(number / 1000 / MILLION));
        if(number >= MILLION)
            return text(metrics, "number.millions", formatFraction(number / MILLION));
        return formatFraction(number);
    }

    static String formatFraction(double number){
        NumberFormat format = NumberFormat.getNumberInstance(PortalDisplayRenderer.getLanguageLocale());
        format.setMaximumFractionDigits(1);
        // Minecraft's default font doesn't have non-breaking spaces
        return format.format(number).replace('\u00A0', ' ').replace('\u202F', ' ');
    }

    static String formatEnergy(TextMetrics metrics, int energy){
        return energy < MILLION ? EnergyFormat.formatEnergyWithUnit(energy) : formatNumber(metrics, energy) + " " + EnergyFormat.formatUnit();
    }

    static String formatEnergyPerTick(TextMetrics metrics, int energy){
        return energy < MILLION ? EnergyFormat.formatEnergyPerTick(energy) : formatNumber(metrics, energy) + " " + EnergyFormat.formatUnitPerTick();
    }

    static String formatTime(TextMetrics metrics, int ticks){
        if(ticks < 20)
            return text(metrics, "time.less_than_second");
        double seconds = ticks / 20d;
        if(seconds < 60)
            return text(metrics, "time.seconds", formatNumber(metrics, seconds));
        if(seconds < 3600)
            return text(metrics, "time.minutes", formatNumber(metrics, seconds / 60));
        return text(metrics, "time.hours", formatNumber(metrics, seconds / 3600));
    }

    static void drawText(DrawContext context, String text, int x, int y, int width, float scale, boolean centered, int color){
        int textWidth = context.getText().width(text);
        if(width <= 0 || textWidth == 0)
            return;
        float fittingScale = Math.min(scale, (float)width / textWidth);
        context.pushTransform();
        context.translate(centered ? x + Math.round((width - textWidth * fittingScale) / 2) : x, y + (scale - fittingScale) * 4);
        context.scale(fittingScale, fittingScale);
        context.text(text, 0, 0, color, true);
        context.popTransform();
    }

    static void drawSmallText(DrawContext context, String text, int x, int y, int width, boolean centered, int color){
        drawText(context, text, x, y, width, SMALL_TEXT_SCALE, centered, color);
    }

    static int smallWidth(TextMetrics metrics, String text){
        return (int)Math.ceil(metrics.width(text) * SMALL_TEXT_SCALE);
    }

    static int iconSize(int space){
        return space >= 48 ? 48 : space >= 32 ? 32 : space >= 24 ? 24 : 16;
    }

    static final int SMALL_LINE_HEIGHT = 8;

    static void drawNamedIcon(DrawContext context, ItemStack stack, String name, int x, int y, int width, int iconSize, boolean allowTwoLines){
        context.item(stack, x + (width - iconSize) / 2, y, iconSize);
        drawName(context, name, x, y + iconSize + 1, width, true, allowTwoLines, ThemeColour.TEXT.argb());
    }

    static void drawName(DrawContext context, String name, int x, int y, int width, boolean centered, boolean allowTwoLines, int color){
        int space = name.lastIndexOf(' ');
        if(allowTwoLines && space > 0 && smallWidth(context.getText(), name) > width){
            drawSmallText(context, name.substring(0, space), x, y, width, centered, color);
            drawSmallText(context, name.substring(space + 1), x, y + SMALL_LINE_HEIGHT, width, centered, color);
        }else
            drawSmallText(context, name, x, y, width, centered, color);
    }

    static String getName(ItemStack stack){
        return stack.getHoverName().getString();
    }
}
