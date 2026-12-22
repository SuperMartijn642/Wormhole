package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Dropdown to pick one of a portal's targets, its options are shown above it. Add it before other widgets, so it goes first for the mouse.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TargetDropdown extends BaseWidget {

    private static final int ROW_HEIGHT = 15, MAX_ROWS = 7;
    private static final int NONE = -1;

    private final Supplier<List<PortalTarget>> targets;
    private final Supplier<UUID> getter;
    private final Consumer<UUID> setter;
    private BooleanSupplier visible = () -> true;
    private boolean open;
    /**
     * First target which is shown
     */
    private int scroll;

    public TargetDropdown(int x, int y, int width, int height, Supplier<List<PortalTarget>> targets, Supplier<UUID> getter, Consumer<UUID> setter){
        super(x, y, width, height);
        this.targets = targets;
        this.getter = getter;
        this.setter = setter;
    }

    public TargetDropdown visibleWhen(BooleanSupplier visible){
        this.visible = visible;
        return this;
    }

    private int getRows(){
        return Math.min(MAX_ROWS, this.targets.get().size());
    }

    private int getPopupHeight(){
        return this.getRows() * ROW_HEIGHT + 6;
    }

    private int getPopupY(){
        return this.y - this.getPopupHeight();
    }

    private boolean isOverButton(int mouseX, int mouseY){
        return this.isFocused() && mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    /**
     * @return whether the options are shown and cover the given position
     */
    public boolean covers(int mouseX, int mouseY){
        return this.open && mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.getPopupY() && mouseY < this.y;
    }

    private int getOptionAt(int mouseX, int mouseY){
        int relativeY = mouseY - this.getPopupY() - 3;
        if(!this.covers(mouseX, mouseY) || mouseX < this.x + 3 || mouseX >= this.x + this.width - 3 || relativeY < 0 || relativeY >= this.getRows() * ROW_HEIGHT)
            return NONE;
        return this.scroll + relativeY / ROW_HEIGHT;
    }

    private void setScroll(int scroll){
        this.scroll = Math.max(0, Math.min(this.targets.get().size() - this.getRows(), scroll));
    }

    private PortalTarget getSelected(){
        UUID id = this.getter.get();
        return this.targets.get().stream().filter(target -> target.id.equals(id)).findFirst().orElse(null);
    }

    // The options are part of the widget's area while they are shown

    @Override
    public int top(){
        return this.open ? this.getPopupY() : super.top();
    }

    @Override
    public int height(){
        return this.open ? this.getPopupHeight() + super.height() : super.height();
    }

    @Override
    public int width(){
        return this.visible.getAsBoolean() ? super.width() : 0;
    }

    @Override
    public Component getNarrationMessage(){
        PortalTarget selected = this.getSelected();
        return selected == null ? TextComponents.translation("wormhole.screen.choose_target").get() : Component.literal(selected.name);
    }

    @Override
    public void update(){
        super.update();
        if(!this.visible.getAsBoolean() || this.targets.get().isEmpty())
            this.open = false;
        this.setScroll(this.scroll);
    }

    @Override
    public void render(WidgetRenderContext context, int mouseX, int mouseY){
        if(this.visible.getAsBoolean()){
            PoseStack poseStack = context.poseStack();
            boolean isEmpty = this.targets.get().isEmpty();
            ScreenParts.sprite(poseStack, "dropdown" + (this.open ? "_open" : !isEmpty && this.isOverButton(mouseX, mouseY) ? "_hovered" : ""), this.x, this.y, this.width, this.height);
            PortalTarget selected = this.getSelected();
            Component text = isEmpty ? TextComponents.translation("wormhole.portal.screen.no_targets").get() : this.getNarrationMessage();
            ScreenParts.text(poseStack, text, this.x + 6, this.y + 4, selected == null ? ScreenParts.DIM : ScreenParts.TEXT, this.width - 20);
            ScreenParts.icon(poseStack, "down", this.x + this.width - 10, this.y + 4, isEmpty ? ScreenParts.FAINT : ScreenParts.DIM);
        }
        super.render(context, mouseX, mouseY);
    }

    @Override
    public void renderForeground(WidgetRenderContext context, int mouseX, int mouseY){
        if(this.open && this.visible.getAsBoolean()){
            this.setScroll(this.scroll);
            List<PortalTarget> targets = this.targets.get();
            int rows = this.getRows(), top = this.getPopupY(), hovered = this.getOptionAt(mouseX, mouseY);
            boolean hasTrack = targets.size() > rows;
            int rowWidth = this.width - (hasTrack ? 12 : 6);
            PoseStack poseStack = context.poseStack();
            ScreenParts.onTop(poseStack, () -> {
                ScreenParts.sprite(poseStack, "popup", this.x, top, this.width, this.getPopupHeight());
                for(int row = 0; row < rows; row++){
                    PortalTarget target = targets.get(this.scroll + row);
                    boolean isSelected = target.id.equals(this.getter.get());
                    int rowY = top + 3 + row * ROW_HEIGHT;
                    if(isSelected || this.scroll + row == hovered)
                        ScreenParts.sprite(poseStack, isSelected ? "row_selected" : "row_hovered", this.x + 3, rowY, rowWidth, ROW_HEIGHT);
                    ScreenParts.swatch(poseStack, this.x + 6, rowY + 2, 11, target.color, "");
                    ScreenParts.text(poseStack, Component.literal(target.name), this.x + 20, rowY + 4, ScreenParts.TEXT, rowWidth - 19);
                }
                if(hasTrack){
                    int track = rows * ROW_HEIGHT, thumb = Math.max(14, track * rows / targets.size());
                    ScreenParts.sprite(poseStack, "scroll_track", this.x + this.width - 8, top + 3, 5, track);
                    ScreenParts.sprite(poseStack, "scroll_thumb", this.x + this.width - 8, top + 3 + this.scroll * (track - thumb) / (targets.size() - rows), 5, thumb);
                }
            });
        }
        super.renderForeground(context, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        boolean isClickable = this.isOverButton(mouseX, mouseY) ? !this.targets.get().isEmpty() : this.getOptionAt(mouseX, mouseY) != NONE;
        return isClickable ? CursorTypes.pointingHand() : super.curser(mouseX, mouseY);
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        if(!this.visible.getAsBoolean() || hasBeenHandled){
            this.open = false;
            return false;
        }
        if(this.covers(mouseX, mouseY)){
            int option = this.getOptionAt(mouseX, mouseY);
            if(option != NONE){
                AbstractButtonWidget.playClickSound();
                this.open = false;
                UUID id = this.targets.get().get(option).id;
                if(!id.equals(this.getter.get()))
                    this.setter.accept(id);
            }
            return true;
        }
        if(this.isOverButton(mouseX, mouseY) && !this.targets.get().isEmpty()){
            AbstractButtonWidget.playClickSound();
            this.open = !this.open;
            PortalTarget selected = this.getSelected();
            this.setScroll(selected == null ? 0 : this.targets.get().indexOf(selected) - MAX_ROWS / 2);
            return true;
        }
        this.open = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(int mouseX, int mouseY, double scrollAmount, boolean hasBeenHandled){
        if(!hasBeenHandled && this.covers(mouseX, mouseY)){
            this.setScroll(this.scroll - (int)Math.signum(scrollAmount));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollAmount, hasBeenHandled);
    }

    @Override
    public boolean keyPressed(int keyCode, boolean hasBeenHandled){
        if(this.open && !hasBeenHandled && keyCode == InputConstants.KEY_ESCAPE){
            this.open = false;
            return true;
        }
        return super.keyPressed(keyCode, hasBeenHandled);
    }
}
