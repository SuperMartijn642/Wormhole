package com.supermartijn642.wormhole.preview;

import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Message;
import com.supermartijn642.papyrus.api.screen.*;
import com.supermartijn642.papyrus.api.screen.preview.PreviewContext;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.world.item.ItemStack;

import java.lang.ref.WeakReference;
import java.util.List;

class OpenPortalPreview extends WidgetBase {

    private static final int MAX_SIZE = 20;
    private static final int HANDLE_SIZE = 5;
    // This doesn't depend on the zoom, as that changes with the size
    private static final int DRAG_PIXELS_PER_BLOCK = 2;

    private static final int LINE_HEIGHT = 8, AXIS_HEIGHT = 7, BAR_HEIGHT = 4;
    private static final int MIN_SCENE_WIDTH = 40, SCENE_GAP = 6, ICON_GAP = 3, COLUMN_GAP = 6;
    private static final int ONE_LINE_CAPTION_WIDTH = 70;
    private static final int ROW_CONTENT_HEIGHT = 13, NAMED_ROW_CONTENT_HEIGHT = ROW_CONTENT_HEIGHT + LINE_HEIGHT, MAX_ROW_HEIGHT = 26;
    private static final int LONG_ROW_WIDTH = 140;
    private static final int ROW_ICON_SPACE = 24, COLUMN_ICON_SPACE = 32;
    private static final int COLUMN_TEXT_WIDTH = 36;
    private static final int COLUMN_BAR_SPACE = 1 + BAR_HEIGHT + 1 + AXIS_HEIGHT;

    private static final int[] SCALE_TIMES = {20, 60 * 20, 60 * 60 * 20, 24 * 60 * 60 * 20};
    private static final String[] SCALE_LABELS = {"second", "minute", "hour", "day"};

    // Shared between all previews in a screen
    private static int portalWidth = 3, portalHeight = 3;
    private static WeakReference<AnimationClock> portalScreen = new WeakReference<>(null);

    private final PreviewContext values;
    private final boolean showCapacityHint;
    private final int highlightedStorage;
    private final List<ConfigValue<Integer>> capacityValues = List.of(WormholeConfig.stabilizerEnergyCapacity, WormholeConfig.basicEnergyCellCapacity, WormholeConfig.advancedEnergyCellCapacity);
    private final ItemStack[] storages = {new ItemStack(Wormhole.portal_stabilizer), new ItemStack(Wormhole.basic_energy_cell), new ItemStack(Wormhole.advanced_energy_cell)};

    private final PreviewScene scene = new PreviewScene();
    private Rect sceneArea = Rect.EMPTY, captionArea = Rect.EMPTY, barsArea = Rect.EMPTY;
    private Rect headingArea = Rect.EMPTY, hintArea = Rect.EMPTY;
    private boolean storagesInColumns, namesInColumns;
    private int columnIconSize;
    private boolean dragging = false;
    private double dragX, dragY;
    private int dragWidth, dragHeight;

    private boolean outdated = true;
    private int lastWidth, lastHeight, lastCost;
    private final int[] lastCapacities = new int[this.storages.length];
    private final float[] filledFractions = new float[this.storages.length];
    private final String[] names = new String[this.storages.length], capacityTexts = new String[this.storages.length], timeTexts = new String[this.storages.length];
    private final String[] scaleTexts = new String[SCALE_LABELS.length];
    private int capacityWidth, timeWidth;
    private String costText, sizeText, energyText, headingText, hintText;

    public OpenPortalPreview(PreviewContext values, boolean showCapacityHint, int highlightedStorage){
        this.values = values;
        this.showCapacityHint = showCapacityHint;
        this.highlightedStorage = highlightedStorage;
    }

    private static float getScalePosition(int ticks){
        int first = SCALE_TIMES[0], last = SCALE_TIMES[SCALE_TIMES.length - 1];
        return ticks <= first ? 0 : (float)Math.min(1, Math.log((double)ticks / first) / Math.log((double)last / first));
    }

    @Override
    public void attach(ScreenContext context){
        super.attach(context);
        if(portalScreen.get() != context.getClock()){
            portalScreen = new WeakReference<>(context.getClock());
            portalWidth = portalHeight = 3;
        }
        this.outdated = true;
        TextMetrics metrics = context.getText();
        this.headingText = WormholePreviews.text(metrics, "portal.heading");
        this.hintText = WormholePreviews.text(metrics, "portal.capacity_hint", Message.translatable("config.wormhole.energyStorage", "Energy storage"));
        for(int i = 0; i < this.storages.length; i++)
            this.names[i] = WormholePreviews.getName(this.storages[i]);
        for(int i = 0; i < SCALE_LABELS.length; i++)
            this.scaleTexts[i] = WormholePreviews.text(metrics, "portal.scale." + SCALE_LABELS[i]);
    }

    @Override
    public void detach(){
        super.detach();
        this.dragging = false;
    }

    @Override
    public int getPreferredWidth(){
        return WormholePreviews.PREFERRED_WIDTH;
    }

    @Override
    public int getPreferredHeight(int width){
        return WormholePreviews.PREFERRED_HEIGHT;
    }

    @Override
    protected void onBoundsChanged(Rect oldBounds){
        this.outdated = true;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY){
        this.update(context.getText());
        this.scene.renderPortal(context, this.sceneArea, portalWidth, portalHeight, this.values.get(WormholeConfig.requireCorners) ? 1 : 0);

        boolean keyboardFocus = this.isFocused() && this.getContext().isKeyboardFocus();
        boolean active = this.dragging || keyboardFocus || this.sceneArea.contains(mouseX, mouseY);
        int handleX = this.scene.getPortalRight(portalWidth) - HANDLE_SIZE / 2 - 1, handleY = this.scene.getPortalTop(portalHeight) - HANDLE_SIZE / 2;
        context.fill(handleX, handleY, HANDLE_SIZE, HANDLE_SIZE, (active ? ThemeColour.AMBER : ThemeColour.TEXT).argb());
        context.outline(handleX, handleY, HANDLE_SIZE, HANDLE_SIZE, 0xff000000);
        if(keyboardFocus)
            context.outline(this.sceneArea.x(), this.sceneArea.y(), this.sceneArea.width(), this.sceneArea.height(), ThemeColour.CYAN.argb());

        Rect caption = this.captionArea;
        int textColor = ThemeColour.TEXT.argb();
        if(caption.width() >= ONE_LINE_CAPTION_WIDTH)
            WormholePreviews.drawSmallText(context, this.costText, caption.x(), caption.y() + 1, caption.width(), true, textColor);
        else{
            WormholePreviews.drawSmallText(context, this.sizeText, caption.x(), caption.y() + 1, caption.width(), true, textColor);
            WormholePreviews.drawSmallText(context, this.energyText, caption.x(), caption.y() + LINE_HEIGHT + 1, caption.width(), true, textColor);
        }
        WormholePreviews.drawSmallText(context, this.headingText, this.headingArea.x(), this.headingArea.y(), this.headingArea.width(), false, textColor);
        WormholePreviews.drawSmallText(context, this.hintText, this.hintArea.x(), this.hintArea.y() + 1, this.hintArea.width(), false, ThemeColour.TEXT_MUTED.argb());

        int highlighted = this.highlightedStorage;
        ConfigValue<?> selected = this.values.getSelected();
        // The list can't be searched for null
        if(highlighted < 0 && selected != null)
            highlighted = this.capacityValues.indexOf(selected);
        if(this.storagesInColumns)
            this.renderColumns(context, highlighted);
        else
            this.renderRows(context, highlighted);
    }

    private void renderRows(DrawContext context, int highlighted){
        Rect area = this.barsArea;
        int rowHeight = Math.min(MAX_ROW_HEIGHT, (area.height() - AXIS_HEIGHT) / this.storages.length);
        int top = area.y() + (area.height() - AXIS_HEIGHT - this.storages.length * rowHeight) / 2;
        int iconSize = WormholePreviews.iconSize(Math.min(ROW_ICON_SPACE, rowHeight));
        int x = area.x() + iconSize + ICON_GAP, width = Math.max(0, area.right() - x);
        boolean longRows = width >= LONG_ROW_WIDTH, namesAbove = !longRows && rowHeight >= NAMED_ROW_CONTENT_HEIGHT;
        // Leave out the energy when it would get too small to read
        int energyWidth = Math.min(this.capacityWidth, width - this.timeWidth - 4);
        if(energyWidth < this.capacityWidth * 3 / 4)
            energyWidth = 0;
        for(int i = 0; i < this.storages.length; i++){
            int rowY = top + i * rowHeight, y = rowY + (rowHeight - (namesAbove ? NAMED_ROW_CONTENT_HEIGHT : ROW_CONTENT_HEIGHT)) / 2;
            if(i == highlighted)
                context.fill(area.x() - 1, rowY, area.width() + 2, rowHeight, getHighlightColor());
            context.pushAlpha(highlighted < 0 || i == highlighted ? 1 : WormholePreviews.FADED_ALPHA);
            context.item(this.storages[i], area.x(), rowY + (rowHeight - iconSize) / 2, iconSize);
            int nameColor = (i == highlighted ? ThemeColour.AMBER : ThemeColour.TEXT).argb();
            if(namesAbove){
                WormholePreviews.drawSmallText(context, this.names[i], x, y, width, false, nameColor);
                y += NAMED_ROW_CONTENT_HEIGHT - ROW_CONTENT_HEIGHT;
            }
            if(longRows){
                WormholePreviews.drawSmallText(context, this.names[i], x, y, width - energyWidth - this.timeWidth - 12, false, nameColor);
                WormholePreviews.drawSmallText(context, this.capacityTexts[i], area.right() - this.timeWidth - 6 - energyWidth, y, energyWidth, false, ThemeColour.TEXT_MUTED.argb());
            }else
                WormholePreviews.drawSmallText(context, this.capacityTexts[i], x, y, energyWidth, false, ThemeColour.TEXT_MUTED.argb());
            WormholePreviews.drawSmallText(context, this.timeTexts[i], area.right() - this.timeWidth, y, this.timeWidth, false, ThemeColour.TEXT.argb());
            this.renderBar(context, i, i == highlighted, x, y + ROW_CONTENT_HEIGHT - BAR_HEIGHT - 1, width);
            context.popAlpha();
        }
        this.renderScaleLabels(context, x, top + this.storages.length * rowHeight, width);
    }

    private void renderColumns(DrawContext context, int highlighted){
        Rect area = this.barsArea;
        int columnWidth = (area.width() + COLUMN_GAP) / this.storages.length, width = columnWidth - COLUMN_GAP;
        int iconSize = this.columnIconSize, nameHeight = this.namesInColumns ? LINE_HEIGHT : 0;
        int height = nameHeight + iconSize + COLUMN_BAR_SPACE;
        int y = area.y() + Math.max(0, area.height() - height) / 2;
        for(int i = 0; i < this.storages.length; i++){
            int x = area.x() + i * columnWidth, textX = x + iconSize + ICON_GAP, textWidth = x + width - textX;
            if(i == highlighted)
                context.fill(x - 1, y, width + 2, height, getHighlightColor());
            context.pushAlpha(highlighted < 0 || i == highlighted ? 1 : WormholePreviews.FADED_ALPHA);
            if(this.namesInColumns)
                WormholePreviews.drawSmallText(context, this.names[i], x, y + 1, width, false, (i == highlighted ? ThemeColour.AMBER : ThemeColour.TEXT).argb());
            int iconY = y + nameHeight, textY = iconY + (iconSize - 2 * LINE_HEIGHT) / 2;
            context.item(this.storages[i], x, iconY, iconSize);
            WormholePreviews.drawSmallText(context, this.capacityTexts[i], textX, textY + 1, textWidth, false, ThemeColour.TEXT_MUTED.argb());
            WormholePreviews.drawSmallText(context, this.timeTexts[i], textX, textY + LINE_HEIGHT + 1, textWidth, false, ThemeColour.TEXT.argb());
            int barY = iconY + iconSize + 1;
            this.renderBar(context, i, i == highlighted, x, barY, width);
            this.renderScaleLabels(context, x, barY + BAR_HEIGHT, width);
            context.popAlpha();
        }
    }

    private static int getHighlightColor(){
        return 0x30000000 | ThemeColour.CYAN.argb() & 0xffffff;
    }

    private void renderBar(DrawContext context, int storage, boolean highlighted, int x, int y, int width){
        context.fill(x, y, width, BAR_HEIGHT, ThemeColour.SEPARATOR.argb());
        // Times below a second still show the start of the bar, next to the mark of the scale
        if(this.lastCapacities[storage] > 0)
            context.fill(x, y, Math.max(2, Math.round(width * this.filledFractions[storage])), BAR_HEIGHT, (highlighted ? ThemeColour.AMBER : ThemeColour.CYAN).argb());
        for(int time : SCALE_TIMES)
            context.fill(x + Math.round((width - 1) * getScalePosition(time)), y, 1, BAR_HEIGHT, ThemeColour.TEXT_DISABLED.argb());
    }

    private void renderScaleLabels(DrawContext context, int x, int y, int width){
        TextMetrics metrics = context.getText();
        for(int i = 0; i < SCALE_TIMES.length; i++){
            int labelWidth = WormholePreviews.smallWidth(metrics, this.scaleTexts[i]);
            int labelX = Math.round(width * getScalePosition(SCALE_TIMES[i])) - labelWidth / 2;
            WormholePreviews.drawSmallText(context, this.scaleTexts[i], x + Math.max(0, Math.min(width - labelWidth, labelX)), y + 1, labelWidth, false, ThemeColour.TEXT_MUTED.argb());
        }
    }

    private void update(TextMetrics metrics){
        setPortalSize(portalWidth, portalHeight, this.values.get(WormholeConfig.maxPortalSize));
        int cost = 0;
        if(this.values.get(WormholeConfig.requirePower))
            cost = PortalGroup.getIdleEnergyCost(portalWidth * portalHeight, this.values.get(WormholeConfig.idlePowerDrain), this.values.get(WormholeConfig.sizePowerDrain));
        boolean changed = this.outdated || cost != this.lastCost || portalWidth != this.lastWidth || portalHeight != this.lastHeight;
        for(int i = 0; i < this.storages.length; i++){
            int capacity = this.values.get(this.capacityValues.get(i));
            changed |= capacity != this.lastCapacities[i];
            this.lastCapacities[i] = capacity;
        }
        if(!changed)
            return;

        this.outdated = false;
        this.lastCost = cost;
        this.lastWidth = portalWidth;
        this.lastHeight = portalHeight;
        this.updateAreas();
        this.sizeText = WormholePreviews.text(metrics, "portal.size", portalWidth, portalHeight);
        this.energyText = WormholePreviews.formatEnergyPerTick(metrics, cost);
        this.costText = cost == 0 ? WormholePreviews.text(metrics, "portal.free", portalWidth, portalHeight) : WormholePreviews.text(metrics, "portal.cost", portalWidth, portalHeight, this.energyText);
        this.capacityWidth = this.timeWidth = 0;
        for(int i = 0; i < this.storages.length; i++){
            int capacity = this.lastCapacities[i];
            if(capacity <= 0){
                this.filledFractions[i] = 0;
                this.timeTexts[i] = WormholePreviews.text(metrics, "portal.no_energy");
            }else if(cost == 0){
                this.filledFractions[i] = 1;
                this.timeTexts[i] = WormholePreviews.text(metrics, "portal.forever");
            }else{
                int time = capacity / cost;
                this.filledFractions[i] = getScalePosition(time);
                this.timeTexts[i] = time < 20 ? WormholePreviews.text(metrics, "portal.less_than_second") : WormholePreviews.formatTime(metrics, time);
            }
            this.capacityTexts[i] = WormholePreviews.formatEnergy(metrics, capacity);
            this.capacityWidth = Math.max(this.capacityWidth, WormholePreviews.smallWidth(metrics, this.capacityTexts[i]));
            this.timeWidth = Math.max(this.timeWidth, WormholePreviews.smallWidth(metrics, this.timeTexts[i]));
        }
    }

    private void updateAreas(){
        Rect bounds = this.getBounds();
        int count = this.storages.length;
        int rowsHeight = count * 16 + AXIS_HEIGHT, largeRowsHeight = count * ROW_ICON_SPACE + AXIS_HEIGHT;
        boolean lowForLargeRows = bounds.height() < largeRowsHeight + LINE_HEIGHT;
        int columnsWidth = bounds.width() - MIN_SCENE_WIDTH - SCENE_GAP;
        int columnWidth = (columnsWidth + COLUMN_GAP) / count - COLUMN_GAP;
        // Next to each other the storages can keep large icons in a low preview, if it is wide enough
        this.storagesInColumns = bounds.height() < rowsHeight + LINE_HEIGHT
            || lowForLargeRows && columnWidth >= ROW_ICON_SPACE + ICON_GAP + COLUMN_TEXT_WIDTH;
        // Columns need all the width they can get for their texts
        int sceneWidth = this.storagesInColumns ? MIN_SCENE_WIDTH : Math.max(MIN_SCENE_WIDTH, bounds.width() * 3 / 10);
        Rect besideScene = bounds.inset(sceneWidth + SCENE_GAP, 0, 0, 0);

        int barsHeight, headingHeight;
        if(this.storagesInColumns){
            headingHeight = bounds.height() >= 16 + COLUMN_BAR_SPACE + LINE_HEIGHT ? LINE_HEIGHT : 0;
            int iconSpace = Math.min(COLUMN_ICON_SPACE, columnWidth - ICON_GAP - COLUMN_TEXT_WIDTH);
            this.columnIconSize = WormholePreviews.iconSize(Math.min(iconSpace, bounds.height() - headingHeight - COLUMN_BAR_SPACE));
            this.namesInColumns = bounds.height() >= headingHeight + LINE_HEIGHT + this.columnIconSize + COLUMN_BAR_SPACE;
            barsHeight = (this.namesInColumns ? LINE_HEIGHT : 0) + this.columnIconSize + COLUMN_BAR_SPACE;
        }else{
            barsHeight = lowForLargeRows ? rowsHeight : largeRowsHeight;
            headingHeight = bounds.height() >= barsHeight + LINE_HEIGHT ? LINE_HEIGHT : 0;
        }
        int hintHeight = this.showCapacityHint && bounds.height() >= barsHeight + 2 * LINE_HEIGHT ? LINE_HEIGHT : 0;
        this.barsArea = besideScene.inset(0, headingHeight, 0, hintHeight);
        // In narrow previews the lines need the space above and below the portal too
        boolean wide = WormholePreviews.hasTextBeside(bounds);
        Rect lines = wide ? besideScene : bounds;
        this.headingArea = headingHeight > 0 ? new Rect(lines.x(), lines.y(), lines.width(), headingHeight) : Rect.EMPTY;
        this.hintArea = hintHeight > 0 ? new Rect(lines.x(), lines.bottom() - hintHeight, lines.width(), hintHeight) : Rect.EMPTY;

        Rect scene = bounds.inset(0, wide ? 0 : headingHeight, bounds.width() - sceneWidth, wide ? 0 : hintHeight);
        int captionHeight = (sceneWidth >= ONE_LINE_CAPTION_WIDTH ? 1 : 2) * LINE_HEIGHT;
        this.sceneArea = scene.inset(0, 0, 0, captionHeight);
        this.captionArea = new Rect(scene.x(), this.sceneArea.bottom(), scene.width(), captionHeight);
    }

    private static void setPortalSize(int width, int height, int maxBlocks){
        int minHeight = Math.min(2, maxBlocks);
        width = Math.min(Math.max(width, 1), MAX_SIZE);
        height = Math.min(Math.max(height, minHeight), MAX_SIZE);
        while(width * height > maxBlocks){
            if(width > 1 && (width >= height || height == minHeight))
                width--;
            else
                height--;
        }
        portalWidth = width;
        portalHeight = height;
    }

    @Override
    public boolean isFocusable(){
        return true;
    }

    @Override
    public boolean mouseClicked(MouseInput input, boolean doubleClick){
        if(!input.isLeft() || !this.sceneArea.contains(input.x(), input.y()))
            return false;
        this.dragging = true;
        this.dragX = input.x();
        this.dragY = input.y();
        this.dragWidth = portalWidth;
        this.dragHeight = portalHeight;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseInput input, double dragX, double dragY){
        if(!this.dragging)
            return false;
        int width = this.dragWidth + (int)Math.round((input.x() - this.dragX) / DRAG_PIXELS_PER_BLOCK);
        int height = this.dragHeight + (int)Math.round((this.dragY - input.y()) / DRAG_PIXELS_PER_BLOCK);
        setPortalSize(width, height, this.values.get(WormholeConfig.maxPortalSize));
        return true;
    }

    @Override
    public boolean mouseReleased(MouseInput input){
        if(!this.dragging)
            return false;
        this.dragging = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY){
        // Keeps the preview in place while dragging
        return this.dragging;
    }

    @Override
    public boolean keyPressed(KeyInput input){
        int width = portalWidth, height = portalHeight;
        if(input.is(Keys.LEFT))
            width--;
        else if(input.is(Keys.RIGHT))
            width++;
        else if(input.is(Keys.DOWN))
            height--;
        else if(input.is(Keys.UP))
            height++;
        else
            return false;
        // Ignore sizes which are too large, rather than making the other side smaller
        int maxBlocks = this.values.get(WormholeConfig.maxPortalSize);
        if(width * height <= maxBlocks || width < portalWidth || height < portalHeight)
            setPortalSize(width, height, maxBlocks);
        this.update(this.getContext().getText());
        this.getContext().narrate(this);
        return true;
    }

    @Override
    public void narrate(Narration narration){
        String title = WormholePreviews.text(this.getContext().getText(), "portal.title");
        narration.title(Message.literal(this.costText == null ? title : title + ", " + this.costText));
        narration.usage(WormholePreviews.message("portal.usage"));
    }
}
