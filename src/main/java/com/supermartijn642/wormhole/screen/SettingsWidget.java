package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * List of settings, one per row with its label on the left and its control on the right.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class SettingsWidget extends BaseWidget {

    private static final int ROW_HEIGHT = 22;
    private static final int CONTROL_HEIGHT = 14;
    private static final int SWITCH_WIDTH = 24;
    private static final int OPTION_HEIGHT = 14;
    private static final int MAX_OPTION_WIDTH = 60;
    private static final int TOOLTIP_WIDTH = 150;
    private static final int NONE = -1;

    private final Component title;
    private final List<Row> rows = new ArrayList<>();
    private BooleanSupplier visible = () -> true;
    /**
     * Dropdown whose options are shown, {@code null} if all are closed
     */
    private Dropdown<?> openDropdown;
    /**
     * Tooltip of the label under the mouse, {@code null} if there is none
     */
    private Component hoveredTooltip;

    public SettingsWidget(int x, int y, int width, int height, Component title){
        super(x, y, width, height);
        this.title = title;
    }

    public SettingsWidget visibleWhen(BooleanSupplier visible){
        this.visible = visible;
        return this;
    }

    /**
     * Adds a setting whose options are all shown next to each other.
     */
    public <T> Row addChoice(Component label, T[] options, Function<T,Component> names, Supplier<T> getter, Consumer<T> setter){
        return this.addRow(new Choice<>(label, options, names, getter, setter));
    }

    /**
     * Adds a setting whose options are shown when it is clicked.
     */
    public <T> Row addDropdown(Component label, int width, T[] options, Function<T,Component> names, Supplier<T> getter, Consumer<T> setter){
        return this.addRow(new Dropdown<>(label, width, options, names, getter, setter));
    }

    public Row addSwitch(Component label, BooleanSupplier getter, Consumer<Boolean> setter){
        return this.addRow(new Switch(label, getter, setter));
    }

    private Row addRow(Row row){
        row.y = this.y + 1 + this.rows.size() * ROW_HEIGHT;
        this.rows.add(row);
        return row;
    }

    /**
     * @return the x-coordinate where the controls end
     */
    private int getControlRight(){
        return this.x + this.width - 6;
    }

    private Row getRowAt(int mouseX, int mouseY){
        if(!this.isFocused() || mouseX < this.x + 1 || mouseX >= this.x + this.width - 1 || mouseY < this.y + 1 || mouseY >= this.y + this.height - 1)
            return null;
        int row = (mouseY - this.y - 1) / ROW_HEIGHT;
        return row < this.rows.size() ? this.rows.get(row) : null;
    }

    private boolean isOverPopup(int mouseX, int mouseY){
        return this.openDropdown != null && this.isFocused() && this.openDropdown.isOverPopup(mouseX, mouseY);
    }

    @Override
    public int width(){
        // Hidden settings can't be hovered
        return this.visible.getAsBoolean() ? super.width() : 0;
    }

    @Override
    public Component getNarrationMessage(){
        return this.title;
    }

    @Override
    public void update(){
        super.update();
        if(!this.visible.getAsBoolean())
            this.openDropdown = null;
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        if(this.visible.getAsBoolean()){
            ScreenParts.sprite(graphics, "inset", this.x, this.y, this.width, this.height);
            Row hoveredRow = this.isOverPopup(mouseX, mouseY) ? null : this.getRowAt(mouseX, mouseY);
            for(Row row : this.rows){
                int height = Math.min(ROW_HEIGHT, this.y + this.height - 1 - row.y);
                boolean hovered = row == hoveredRow;
                ScreenParts.sprite(graphics, hovered ? "row_hovered" : "row", this.x + 1, row.y, this.width - 2, height);
                ScreenParts.text(graphics, row.label, this.x + 6, row.y + 7, ScreenParts.TEXT, row.getLeft() - this.x - 10);
                row.render(graphics, hovered ? row.getOptionAt(mouseX, mouseY) : NONE);
            }
        }
        super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    public void renderForeground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        if(this.visible.getAsBoolean() && this.openDropdown != null){
            graphics.nextStratum();
            this.openDropdown.renderPopup(graphics, this.isFocused() ? this.openDropdown.getPopupOptionAt(mouseX, mouseY) : NONE);
        }
        super.renderForeground(context, graphics, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
        // The row with an open dropdown doesn't need its tooltip, it would cover the options
        if(this.openDropdown == null && this.hoveredTooltip != null)
            ScreenParts.wrap(this.hoveredTooltip, TOOLTIP_WIDTH).forEach(tooltips);
    }

    @Override
    public void renderBackground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        Row row = this.getRowAt(mouseX, mouseY);
        this.hoveredTooltip = row == null || row.tooltip == null || mouseX >= row.getLeft() ? null : row.tooltip;
        super.renderBackground(context, graphics, mouseX, mouseY);
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        boolean isOverControl;
        if(this.isOverPopup(mouseX, mouseY))
            isOverControl = this.openDropdown.getPopupOptionAt(mouseX, mouseY) != NONE;
        else{
            Row row = this.getRowAt(mouseX, mouseY);
            isOverControl = row != null && row.getOptionAt(mouseX, mouseY) != NONE;
        }
        return isOverControl ? CursorTypes.pointingHand() : super.curser(mouseX, mouseY);
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        if(!this.visible.getAsBoolean())
            return false;

        Dropdown<?> openDropdown = this.openDropdown;
        if(this.isOverPopup(mouseX, mouseY)){
            int option = openDropdown.getPopupOptionAt(mouseX, mouseY);
            if(option != NONE){
                AbstractButtonWidget.playClickSound();
                this.openDropdown = null;
                openDropdown.pick(option);
            }
            return true;
        }
        this.openDropdown = null;
        if(hasBeenHandled)
            return false;

        Row row = this.getRowAt(mouseX, mouseY);
        int option = row == null ? NONE : row.getOptionAt(mouseX, mouseY);
        if(option == NONE)
            return false;
        // Clicking an open dropdown only closes it
        if(row == openDropdown)
            AbstractButtonWidget.playClickSound();
        else if(row.press(option))
            AbstractButtonWidget.playClickSound();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event, boolean hasBeenHandled){
        if(this.openDropdown != null && !hasBeenHandled && event.isEscape()){
            this.openDropdown = null;
            return true;
        }
        return super.keyPressed(event, hasBeenHandled);
    }

    public abstract static class Row {

        private final Component label;
        private Component tooltip;
        protected int y;

        private Row(Component label){
            this.label = label;
        }

        /**
         * Adds a tooltip which is shown when hovering the label.
         */
        public Row tooltip(String translationKey){
            this.tooltip = TextComponents.translation(translationKey).get();
            return this;
        }

        /**
         * Adds something which is drawn in front of the options, only for choices.
         */
        public Row decoration(int width, Decoration decoration){
            throw new UnsupportedOperationException("Only choices can have a decoration!");
        }

        /**
         * @return the x-coordinate where the row's control starts
         */
        protected abstract int getLeft();

        protected abstract void render(GuiGraphicsHelper graphics, int hoveredOption);

        /**
         * @return the index of the option at the given position, or {@link #NONE} if there's nothing to click there
         */
        protected abstract int getOptionAt(int mouseX, int mouseY);

        /**
         * @return whether pressing the option did anything
         */
        protected abstract boolean press(int option);
    }

    public interface Decoration {

        void render(GuiGraphicsHelper graphics, int x, int y);
    }

    private class Choice<T> extends Row {

        private final T[] options;
        private final Component[] names;
        private final int width;
        private final Supplier<T> getter;
        private final Consumer<T> setter;
        private int decorationWidth;
        private Decoration decoration;

        private Choice(Component label, T[] options, Function<T,Component> names, Supplier<T> getter, Consumer<T> setter){
            super(label);
            this.options = options;
            this.names = new Component[options.length];
            int width = 0;
            for(int i = 0; i < options.length; i++){
                this.names[i] = names.apply(options[i]);
                width += this.getOptionWidth(i);
            }
            this.width = width;
            this.getter = getter;
            this.setter = setter;
        }

        private int getOptionWidth(int option){
            return Math.min(ScreenParts.width(this.names[option]) + 10, MAX_OPTION_WIDTH);
        }

        @Override
        public Row decoration(int width, Decoration decoration){
            this.decorationWidth = width;
            this.decoration = decoration;
            return this;
        }

        @Override
        protected int getLeft(){
            return SettingsWidget.this.getControlRight() - this.width - this.decorationWidth;
        }

        @Override
        protected void render(GuiGraphicsHelper graphics, int hoveredOption){
            if(this.decoration != null)
                this.decoration.render(graphics, this.getLeft(), this.y + 4);
            T value = this.getter.get();
            int optionX = SettingsWidget.this.getControlRight() - this.width;
            for(int i = 0; i < this.options.length; i++){
                boolean isSelected = this.options[i] == value;
                String part = i == 0 ? "choice_left" : i == this.options.length - 1 ? "choice_right" : "choice_middle";
                ScreenParts.sprite(graphics, part + (isSelected ? "_selected" : i == hoveredOption ? "_hovered" : ""), optionX, this.y + 4, this.getOptionWidth(i), CONTROL_HEIGHT);
                ScreenParts.text(graphics, this.names[i], optionX + 5, this.y + 7, isSelected ? ScreenParts.TEXT : ScreenParts.DIM, MAX_OPTION_WIDTH - 10);
                optionX += this.getOptionWidth(i);
            }
        }

        @Override
        protected int getOptionAt(int mouseX, int mouseY){
            if(mouseY < this.y + 4 || mouseY >= this.y + 4 + CONTROL_HEIGHT)
                return NONE;
            int optionX = SettingsWidget.this.getControlRight() - this.width;
            for(int i = 0; i < this.options.length; i++){
                if(mouseX >= optionX && mouseX < optionX + this.getOptionWidth(i))
                    return i;
                optionX += this.getOptionWidth(i);
            }
            return NONE;
        }

        @Override
        protected boolean press(int option){
            if(this.options[option] == this.getter.get())
                return false;
            this.setter.accept(this.options[option]);
            return true;
        }
    }

    private class Dropdown<T> extends Row {

        private final int width;
        private final T[] options;
        private final Component[] names;
        private final Supplier<T> getter;
        private final Consumer<T> setter;

        private Dropdown(Component label, int width, T[] options, Function<T,Component> names, Supplier<T> getter, Consumer<T> setter){
            super(label);
            this.width = width;
            this.options = options;
            this.names = new Component[options.length];
            for(int i = 0; i < options.length; i++)
                this.names[i] = names.apply(options[i]);
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        protected int getLeft(){
            return SettingsWidget.this.getControlRight() - this.width;
        }

        @Override
        protected void render(GuiGraphicsHelper graphics, int hoveredOption){
            boolean isOpen = SettingsWidget.this.openDropdown == this;
            int left = this.getLeft();
            ScreenParts.sprite(graphics, "dropdown" + (isOpen ? "_open" : hoveredOption == NONE ? "" : "_hovered"), left, this.y + 4, this.width, CONTROL_HEIGHT);
            T value = this.getter.get();
            for(int i = 0; i < this.options.length; i++){
                if(this.options[i] == value)
                    ScreenParts.text(graphics, this.names[i], left + 6, this.y + 7, ScreenParts.TEXT, this.width - 18);
            }
            ScreenParts.icon(graphics, "down", left + this.width - 10, this.y + 7, ScreenParts.DIM);
        }

        @Override
        protected int getOptionAt(int mouseX, int mouseY){
            return mouseX >= this.getLeft() && mouseX < this.getLeft() + this.width && mouseY >= this.y + 4 && mouseY < this.y + 4 + CONTROL_HEIGHT ? 0 : NONE;
        }

        @Override
        protected boolean press(int option){
            SettingsWidget.this.openDropdown = this;
            return true;
        }

        private void pick(int option){
            if(this.options[option] != this.getter.get())
                this.setter.accept(this.options[option]);
        }

        private int getPopupHeight(){
            return 6 + this.options.length * OPTION_HEIGHT;
        }

        private int getPopupY(){
            // Goes above the row if there's not enough space below it
            int below = this.y + 4 + CONTROL_HEIGHT;
            return below + this.getPopupHeight() <= SettingsWidget.this.y + SettingsWidget.this.height ? below : this.y + 4 - this.getPopupHeight();
        }

        private boolean isOverPopup(int mouseX, int mouseY){
            return mouseX >= this.getLeft() && mouseX < this.getLeft() + this.width && mouseY >= this.getPopupY() && mouseY < this.getPopupY() + this.getPopupHeight();
        }

        private int getPopupOptionAt(int mouseX, int mouseY){
            int relativeY = mouseY - this.getPopupY() - 3;
            if(mouseX < this.getLeft() + 3 || mouseX >= this.getLeft() + this.width - 3 || relativeY < 0 || relativeY >= this.options.length * OPTION_HEIGHT)
                return NONE;
            return relativeY / OPTION_HEIGHT;
        }

        private void renderPopup(GuiGraphicsHelper graphics, int hoveredOption){
            int left = this.getLeft(), top = this.getPopupY();
            ScreenParts.sprite(graphics, "popup", left, top, this.width, this.getPopupHeight());
            T value = this.getter.get();
            for(int i = 0; i < this.options.length; i++){
                boolean isSelected = this.options[i] == value;
                int optionY = top + 3 + i * OPTION_HEIGHT;
                if(isSelected || i == hoveredOption)
                    ScreenParts.sprite(graphics, isSelected ? "row_selected" : "row_hovered", left + 3, optionY, this.width - 6, OPTION_HEIGHT);
                ScreenParts.text(graphics, this.names[i], left + 7, optionY + 3, ScreenParts.TEXT, this.width - 12);
            }
        }
    }

    private class Switch extends Row {

        private final BooleanSupplier getter;
        private final Consumer<Boolean> setter;

        private Switch(Component label, BooleanSupplier getter, Consumer<Boolean> setter){
            super(label);
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        protected int getLeft(){
            return SettingsWidget.this.getControlRight() - SWITCH_WIDTH;
        }

        @Override
        protected void render(GuiGraphicsHelper graphics, int hoveredOption){
            ScreenParts.sprite(graphics, (this.getter.getAsBoolean() ? "switch_on" : "switch_off") + (hoveredOption == NONE ? "" : "_hovered"), this.getLeft(), this.y + 4, SWITCH_WIDTH, CONTROL_HEIGHT);
        }

        @Override
        protected int getOptionAt(int mouseX, int mouseY){
            return mouseX >= this.getLeft() && mouseX < this.getLeft() + SWITCH_WIDTH && mouseY >= this.y + 4 && mouseY < this.y + 4 + CONTROL_HEIGHT ? 0 : NONE;
        }

        @Override
        protected boolean press(int option){
            this.setter.accept(!this.getter.getAsBoolean());
            return true;
        }
    }
}
