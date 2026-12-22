package com.supermartijn642.wormhole.screen;

import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.network.chat.Component;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Tab in the title bar of a screen.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TabButton extends AbstractButtonWidget {

    private final Component text;
    private final BooleanSupplier selected;

    /**
     * @param selected whether the tab is the one being shown
     */
    public TabButton(int x, int y, int width, int height, Component text, BooleanSupplier selected, Runnable onPress){
        super(x, y, width, height, onPress);
        this.text = text;
        this.selected = selected;
    }

    @Override
    protected boolean isClickable(){
        return super.isClickable() && !this.selected.getAsBoolean();
    }

    @Override
    public Component getNarrationMessage(){
        return this.text;
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        boolean isSelected = this.selected.getAsBoolean();
        ScreenParts.sprite(graphics, "tab" + (isSelected ? "_selected" : this.isFocused() ? "_hovered" : ""), this.x, this.y, this.width, this.height);
        int textWidth = Math.min(this.width - 6, ScreenParts.width(this.text));
        ScreenParts.text(graphics, this.text, this.x + (this.width - textWidth) / 2, this.y + 4, isSelected ? ScreenParts.TEXT : ScreenParts.DIM, this.width - 6);
        super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
    }
}
