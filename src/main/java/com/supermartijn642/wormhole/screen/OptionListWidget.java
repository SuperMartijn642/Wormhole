package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * List of options below each other of which exactly one is selected.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class OptionListWidget<T> extends BaseWidget {

    private static final int ROW_HEIGHT = 15;
    private static final int TOOLTIP_WIDTH = 150;

    private final Component title;
    private final T[] options;
    private final Function<T,Component> names, tooltips;
    private final Supplier<T> getter;
    private final Consumer<T> setter;
    private T hovered;

    /**
     * @param tooltips gives the tooltip of an option, or {@code null} if it doesn't have one
     */
    public OptionListWidget(int x, int y, int width, int height, Component title, T[] options, Function<T,Component> names, Function<T,Component> tooltips, Supplier<T> getter, Consumer<T> setter){
        super(x, y, width, height);
        this.title = title;
        this.options = options;
        this.names = names;
        this.tooltips = tooltips;
        this.getter = getter;
        this.setter = setter;
    }

    @Override
    public Component getNarrationMessage(){
        return this.title;
    }

    private T getOptionAt(int mouseX, int mouseY){
        if(!this.isFocused() || mouseX < this.x + 1 || mouseX >= this.x + this.width - 1 || mouseY < this.y + 1)
            return null;
        int row = (mouseY - this.y - 1) / ROW_HEIGHT;
        return row < this.options.length ? this.options[row] : null;
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        this.hovered = this.getOptionAt(mouseX, mouseY);
        ScreenParts.sprite(graphics, "inset", this.x, this.y, this.width, this.height);
        T selected = this.getter.get();
        int rowY = this.y + 1;
        for(T option : this.options){
            boolean isSelected = option == selected, isHovered = option == this.hovered;
            ScreenParts.sprite(graphics, isSelected ? "row_selected" : isHovered ? "row_hovered" : "row", this.x + 1, rowY, this.width - 2, ROW_HEIGHT);
            ScreenParts.sprite(graphics, "choice_box_" + (isSelected ? "on" : "off") + (isHovered ? "_hovered" : ""), this.x + 6, rowY + 3, 9, 9);
            ScreenParts.text(graphics, this.names.apply(option), this.x + 19, rowY + 3, isSelected || isHovered ? ScreenParts.TEXT : ScreenParts.DIM, this.width - 23);
            rowY += ROW_HEIGHT;
        }
        super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
        Component tooltip = this.hovered == null ? null : this.tooltips.apply(this.hovered);
        if(tooltip != null)
            ScreenParts.wrap(tooltip, TOOLTIP_WIDTH).forEach(tooltips);
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        return this.getOptionAt(mouseX, mouseY) == null ? super.curser(mouseX, mouseY) : CursorTypes.pointingHand();
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        T option = hasBeenHandled ? null : this.getOptionAt(mouseX, mouseY);
        if(option == null)
            return false;
        if(option != this.getter.get()){
            AbstractButtonWidget.playClickSound();
            this.setter.accept(option);
        }
        return true;
    }
}
