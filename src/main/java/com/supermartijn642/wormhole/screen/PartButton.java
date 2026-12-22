package com.supermartijn642.wormhole.screen;

import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.util.text.ITextComponent;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Button with an icon, text, or both.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PartButton extends AbstractButtonWidget {

    private final String icon;
    private final Supplier<ITextComponent> text;
    private Supplier<String> style = () -> "steel";
    private Supplier<ITextComponent> tooltip = () -> null;
    private BooleanSupplier active = () -> true;
    private BooleanSupplier visible = () -> true;

    /**
     * @param icon name of the icon or {@code null}
     * @param text text on the button or {@code null}, buttons without text need a tooltip
     */
    public PartButton(int x, int y, int width, int height, String icon, Supplier<ITextComponent> text, Runnable onPress){
        super(x, y, width, height, onPress);
        this.icon = icon;
        this.text = text;
    }

    /**
     * @param style one of "blue", "red", "steel"
     */
    public PartButton style(Supplier<String> style){
        this.style = style;
        return this;
    }

    public PartButton style(String style){
        return this.style(() -> style);
    }

    /**
     * @param tooltip tooltip for the button, may supply {@code null}
     */
    public PartButton tooltip(Supplier<ITextComponent> tooltip){
        this.tooltip = tooltip;
        return this;
    }

    public PartButton activeWhen(BooleanSupplier active){
        this.active = active;
        return this;
    }

    public PartButton visibleWhen(BooleanSupplier visible){
        this.visible = visible;
        return this;
    }

    @Override
    protected boolean isClickable(){
        return super.isClickable() && this.visible.getAsBoolean() && this.active.getAsBoolean();
    }

    @Override
    public int width(){
        // Hidden buttons can't be hovered
        return this.visible.getAsBoolean() ? super.width() : 0;
    }

    @Override
    public ITextComponent getNarrationMessage(){
        ITextComponent text = this.text == null ? null : this.text.get();
        return text == null ? this.tooltip.get() : text;
    }

    @Override
    public void render(int mouseX, int mouseY){
        if(this.visible.getAsBoolean())
            draw(this.x, this.y, this.width, this.height, this.icon, this.text == null ? null : this.text.get(), this.style.get(), this.isClickable(), this.isFocused());
        super.render(mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<ITextComponent> tooltips){
        ITextComponent tooltip = this.tooltip.get();
        if(tooltip != null)
            tooltips.accept(tooltip);
    }

    /**
     * Draws a button, also used for the buttons in the rows of a list.
     */
    public static void draw(int x, int y, int width, int height, String icon, ITextComponent text, String style, boolean active, boolean hovered){
        ScreenParts.sprite("button_" + style + (!active ? "_disabled" : hovered ? "_hovered" : ""), x, y, width, height);
        int color = active ? ScreenParts.TEXT : ScreenParts.FAINT;
        int textWidth = text == null ? 0 : Math.min(ScreenParts.width(text), width - (icon == null ? 6 : 17));
        int contentWidth = textWidth + (icon == null ? 0 : 7) + (text == null || icon == null ? 0 : 4);
        int contentX = x + (width - contentWidth) / 2, contentY = y + (height - 7) / 2;
        if(icon != null)
            ScreenParts.icon(icon, contentX, contentY, color);
        if(text != null)
            ScreenParts.text(text, icon == null ? contentX : contentX + 11, contentY, color, textWidth);
    }
}
