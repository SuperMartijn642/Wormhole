package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * List of targets which can be scrolled and whose rows can be dragged, within the list or to a linked list.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public abstract class TargetListWidget extends BaseWidget {

    private static final int LEFT_BUTTON = 0;
    private static final int DOUBLE_CLICK_TIME = 250;
    private static final int DRAG_DISTANCE = 3;
    private static final int DRAGGED_WIDTH = 94, DRAGGED_HEIGHT = 18;

    protected final int rowHeight;
    private final boolean alwaysShowTrack;
    private TargetListWidget linkedList;
    private BooleanSupplier visible = () -> true;

    private int scroll;
    private boolean draggingThumb;
    private int thumbOffset;

    private UUID lastPressedId;
    private long lastPressedTime;
    private Entry pressed;
    private int pressedX, pressedY;
    private boolean draggingRow;
    private int mouseX, mouseY;

    public TargetListWidget(int x, int y, int width, int height, int rowHeight, boolean alwaysShowTrack){
        super(x, y, width, height);
        this.rowHeight = rowHeight;
        this.alwaysShowTrack = alwaysShowTrack;
    }

    public TargetListWidget visibleWhen(BooleanSupplier visible){
        this.visible = visible;
        return this;
    }

    @Override
    public int width(){
        // A hidden list can't be hovered
        return this.visible.getAsBoolean() ? super.width() : 0;
    }

    /**
     * Allows rows to be dragged from this list to the given one and the other way around.
     */
    public void link(TargetListWidget list){
        this.linkedList = list;
        list.linkedList = this;
    }

    /**
     * @return the entries in the order they should be shown
     */
    protected abstract List<Entry> getEntries();

    /**
     * @return the number of free rows to show below the entries
     */
    protected int getFreeRows(){
        return 0;
    }

    protected void renderInset(PoseStack poseStack){
        ScreenParts.sprite(poseStack, "inset", this.x, this.y, this.width, this.height);
    }

    @Override
    public Component getNarrationMessage(){
        return TextComponents.translation("wormhole.screen.targets").get();
    }

    protected abstract void renderRow(PoseStack poseStack, Entry entry, int x, int y, int width, int height, boolean hovered, int mouseX, int mouseY);

    /**
     * Called when a row is clicked.
     * @param mouseX x-coordinate relative to the row
     * @param mouseY y-coordinate relative to the row
     * @return whether the row may be dragged from the clicked spot
     */
    protected abstract boolean rowPressed(Entry entry, int rowX, int rowY, int rowWidth, int mouseX, int mouseY, boolean isDoubleClick);

    protected void getRowTooltips(Consumer<Component> tooltips, Entry entry, int rowWidth, int mouseX, int mouseY){
    }

    /**
     * @return whether an entry from the given list can be dropped in this list
     */
    protected abstract boolean canDrop(TargetListWidget source);

    /**
     * Called when an entry is dropped in this list.
     * @param before the entry should end up in front of the entry which has this index now, {@code -1} if the list has no entries
     */
    protected abstract void drop(TargetListWidget source, Entry entry, int before);

    private int getContentHeight(){
        return (this.getEntries().size() + this.getFreeRows()) * this.rowHeight;
    }

    private int getMaxScroll(){
        return Math.max(0, this.getContentHeight() - (this.height - 2));
    }

    private boolean hasTrack(){
        return this.alwaysShowTrack || this.getMaxScroll() > 0;
    }

    protected int getRowWidth(){
        return this.width - (this.hasTrack() ? 8 : 2);
    }

    private int getThumbHeight(){
        int track = this.height - 2;
        return Math.min(track, Math.max(14, track * track / Math.max(1, this.getContentHeight())));
    }

    private int getThumbY(){
        int maxScroll = this.getMaxScroll();
        return this.y + 1 + (maxScroll == 0 ? 0 : this.scroll * (this.height - 2 - this.getThumbHeight()) / maxScroll);
    }

    private void setScroll(int scroll){
        this.scroll = Math.max(0, Math.min(this.getMaxScroll(), scroll));
    }

    /**
     * Scrolls the list so the given row is visible.
     */
    public void scrollToRow(int row){
        int top = row * this.rowHeight;
        if(top < this.scroll)
            this.setScroll(top);
        else if(top + this.rowHeight > this.scroll + this.height - 2)
            this.setScroll(top + this.rowHeight - (this.height - 2));
    }

    /**
     * Scrolls the list so the given target is visible, does nothing if the list doesn't show the target.
     */
    public void scrollToTarget(UUID id){
        List<Entry> entries = this.getEntries();
        for(int row = 0; row < entries.size(); row++){
            if(entries.get(row).target.id.equals(id)){
                this.scrollToRow(row);
                return;
            }
        }
    }

    protected int getRowY(int row){
        return this.y + 1 + row * this.rowHeight - this.scroll;
    }

    private boolean contains(int mouseX, int mouseY){
        return this.visible.getAsBoolean() && mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    private int getRowAt(int mouseX, int mouseY){
        if(!this.isFocused() || mouseX < this.x + 1 || mouseX >= this.x + 1 + this.getRowWidth() || mouseY < this.y + 1 || mouseY >= this.y + this.height - 1)
            return -1;
        return (mouseY - this.y - 1 + this.scroll) / this.rowHeight;
    }

    private Entry getEntryAt(int mouseX, int mouseY){
        int row = this.getRowAt(mouseX, mouseY);
        List<Entry> entries = this.getEntries();
        return row >= 0 && row < entries.size() ? entries.get(row) : null;
    }

    /**
     * @return the entry for the given target, its index may have changed since the row was pressed
     */
    private Entry findEntry(UUID id){
        for(Entry entry : this.getEntries()){
            if(entry.target.id.equals(id))
                return entry;
        }
        return null;
    }

    private boolean isOverThumb(int mouseX, int mouseY){
        int thumbY = this.getThumbY();
        return this.getMaxScroll() > 0 && mouseX >= this.x + this.width - 6 && mouseX < this.x + this.width - 1 && mouseY >= thumbY && mouseY < thumbY + this.getThumbHeight();
    }

    /**
     * @return the row between whose top and the row above the dragged row will end up
     */
    private int getDropRow(int mouseY){
        return Math.max(0, Math.min(this.getEntries().size(), Math.round((float)(mouseY - this.y - 1 + this.scroll) / this.rowHeight)));
    }

    /**
     * @return the list from which a row is dragged over this list right now, {@code null} if there is none
     */
    private TargetListWidget getDragSource(){
        TargetListWidget source = this.draggingRow ? this : this.linkedList != null && this.linkedList.draggingRow ? this.linkedList : null;
        return source != null && this.canDrop(source) ? source : null;
    }

    @Override
    public void update(){
        super.update();
        // Scroll when a row is dragged to the top or bottom of the list
        if(this.getDragSource() != null && this.mouseX >= this.x && this.mouseX < this.x + this.width){
            if(this.mouseY < this.y + 8 && this.mouseY > this.y - 20)
                this.setScroll(this.scroll - 5);
            else if(this.mouseY >= this.y + this.height - 8 && this.mouseY < this.y + this.height + 20)
                this.setScroll(this.scroll + 5);
        }
        this.setScroll(this.scroll);
    }

    @Override
    public void render(WidgetRenderContext context, int mouseX, int mouseY){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        this.followMouse(mouseX, mouseY);
        this.setScroll(this.scroll);
        if(!this.visible.getAsBoolean())
            return;

        PoseStack poseStack = context.poseStack();
        this.renderInset(poseStack);

        // Rows
        List<Entry> entries = this.getEntries();
        int rows = entries.size() + this.getFreeRows();
        int rowWidth = this.getRowWidth();
        int bottom = this.y + this.height - 1;
        int hoveredRow = this.draggingRow || this.draggingThumb ? -1 : this.getRowAt(mouseX, mouseY);
        ScreenUtils.withScissor(poseStack, this.x + 1, this.y + 1, this.width - 2, this.height - 2, () -> {
            for(int row = this.scroll / this.rowHeight; row < rows; row++){
                int rowY = this.getRowY(row);
                if(rowY >= bottom)
                    break;
                // Don't leave a gap of a single pixel at the bottom
                int height = rowY + this.rowHeight == bottom - 1 ? this.rowHeight + 1 : this.rowHeight;
                if(row < entries.size())
                    this.renderRow(poseStack, entries.get(row), this.x + 1, rowY, rowWidth, height, row == hoveredRow, mouseX, mouseY);
                else{
                    ScreenParts.sprite(poseStack, "row_empty", this.x + 1, rowY, rowWidth, height);
                    ScreenParts.textCentered(poseStack, TextComponents.translation("wormhole.screen.free").get(), this.x + 1 + rowWidth / 2, rowY + (this.rowHeight - 8) / 2, ScreenParts.FAINT);
                }
            }
        });

        // Scrollbar
        if(this.hasTrack()){
            ScreenParts.sprite(poseStack, "scroll_track", this.x + this.width - 6, this.y + 1, 5, this.height - 2);
            if(this.getMaxScroll() > 0){
                boolean hovered = this.draggingThumb || this.isFocused() && this.isOverThumb(mouseX, mouseY);
                ScreenParts.sprite(poseStack, "scroll_thumb" + (hovered ? "_hovered" : ""), this.x + this.width - 6, this.getThumbY(), 5, this.getThumbHeight());
            }
        }
        super.render(context, mouseX, mouseY);
    }

    @Override
    public void renderForeground(WidgetRenderContext context, int mouseX, int mouseY){
        if(this.contains(mouseX, mouseY) && this.getDragSource() != null){
            int lineY = Math.max(this.y + 1, Math.min(this.y + this.height - 1, this.getRowY(this.getDropRow(mouseY))));
            ScreenParts.sprite(context.poseStack(), "drop_marker", this.x + 1, lineY - 2, this.getRowWidth(), 5);
        }
        super.renderForeground(context, mouseX, mouseY);
    }

    @Override
    public void renderOverlay(WidgetRenderContext context, int mouseX, int mouseY){
        if(this.draggingRow){
            int x = mouseX - 10, y = mouseY - DRAGGED_HEIGHT / 2;
            PoseStack poseStack = context.poseStack();
            ScreenParts.onTop(poseStack, () -> {
                ScreenParts.sprite(poseStack, "row_dragged", x, y, DRAGGED_WIDTH, DRAGGED_HEIGHT);
                ScreenParts.swatch(poseStack, x + 3, y + 3, 11, this.pressed.target.color, "");
                if(this.linkedList != null && this.linkedList.contains(mouseX, mouseY) && !this.linkedList.canDrop(this))
                    ScreenParts.text(poseStack, TextComponents.translation("wormhole.screen.no_free_slots").get(), x + 17, y + 5, ScreenParts.WARNING, DRAGGED_WIDTH - 21);
                else
                    ScreenParts.text(poseStack, Component.literal(this.pressed.target.name), x + 17, y + 5, ScreenParts.TEXT, DRAGGED_WIDTH - 21);
            });
        }
        super.renderOverlay(context, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
        Entry entry = this.draggingRow || this.draggingThumb ? null : this.getEntryAt(this.mouseX, this.mouseY);
        if(entry != null)
            this.getRowTooltips(tooltips, entry, this.getRowWidth(), this.mouseX - this.x - 1, this.mouseY - this.getRowY(this.getRowAt(this.mouseX, this.mouseY)));
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        UUID lastPressedId = this.lastPressedId;
        this.lastPressedId = null;
        if(super.mousePressed(mouseX, mouseY, button, hasBeenHandled))
            return true;
        if(hasBeenHandled || !this.isFocused() || button != LEFT_BUTTON)
            return false;

        if(this.isOverThumb(mouseX, mouseY)){
            this.draggingThumb = true;
            this.thumbOffset = mouseY - this.getThumbY();
            return true;
        }
        Entry entry = this.getEntryAt(mouseX, mouseY);
        if(entry == null)
            return false;
        this.lastPressedId = entry.target.id;
        long time = Util.getMillis();
        boolean isDoubleClick = time - this.lastPressedTime < DOUBLE_CLICK_TIME && entry.target.id.equals(lastPressedId);
        this.lastPressedTime = time;
        int rowY = this.getRowY(this.getRowAt(mouseX, mouseY));
        if(this.rowPressed(entry, this.x + 1, rowY, this.getRowWidth(), mouseX - this.x - 1, mouseY - rowY, isDoubleClick)){
            this.pressed = entry;
            this.pressedX = mouseX;
            this.pressedY = mouseY;
        }
        return true;
    }

    /**
     * Widgets don't get told when the mouse moves, so this is called whenever the list is drawn.
     */
    private void followMouse(int mouseX, int mouseY){
        if(this.draggingThumb){
            int space = this.height - 2 - this.getThumbHeight();
            if(space > 0)
                this.setScroll(Math.round((float)(mouseY - this.thumbOffset - this.y - 1) * this.getMaxScroll() / space));
        }else if(this.pressed != null && (Math.abs(mouseX - this.pressedX) > DRAG_DISTANCE || Math.abs(mouseY - this.pressedY) > DRAG_DISTANCE))
            this.draggingRow = true;
    }

    @Override
    public boolean mouseReleased(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        if(button != LEFT_BUTTON)
            return super.mouseReleased(mouseX, mouseY, button, hasBeenHandled);
        // The mouse may have moved since the list was drawn
        this.followMouse(mouseX, mouseY);
        this.draggingThumb = false;
        Entry entry = this.pressed == null ? null : this.findEntry(this.pressed.target.id);
        boolean wasDragging = this.draggingRow;
        this.pressed = null;
        this.draggingRow = false;
        if(wasDragging){
            TargetListWidget list = this.contains(mouseX, mouseY) ? this : this.linkedList;
            if(entry != null && list != null && list.contains(mouseX, mouseY) && list.canDrop(this)){
                List<Entry> entries = list.getEntries();
                int row = list.getDropRow(mouseY);
                int before = row < entries.size() ? entries.get(row).index : entries.isEmpty() ? -1 : entries.get(entries.size() - 1).index + 1;
                if(list != this || before != entry.index && before != entry.index + 1)
                    list.drop(this, entry, before);
            }
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button, hasBeenHandled);
    }

    @Override
    public boolean mouseScrolled(int mouseX, int mouseY, double scrollAmount, boolean hasBeenHandled){
        if(!hasBeenHandled && this.contains(mouseX, mouseY) && this.getMaxScroll() > 0){
            this.setScroll(this.scroll - (int)Math.round(scrollAmount * this.rowHeight));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollAmount, hasBeenHandled);
    }

    public static class Entry {

        /**
         * Index of the target in the portal or device
         */
        public final int index;
        public final PortalTarget target;

        public Entry(int index, PortalTarget target){
            this.index = index;
            this.target = target;
        }
    }
}
