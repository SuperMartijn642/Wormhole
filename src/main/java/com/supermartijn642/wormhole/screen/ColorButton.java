package com.supermartijn642.wormhole.screen;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Shows the color of a target and opens the color popup.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class ColorButton extends AbstractButtonWidget {

    private static final int SIZE = 26;

    private final Supplier<DyeColor> color;
    private final BooleanSupplier visible;

    public ColorButton(int x, int y, Supplier<DyeColor> color, BooleanSupplier visible, Runnable onPress){
        super(x, y, SIZE, SIZE, onPress);
        this.color = color;
        this.visible = visible;
    }

    @Override
    protected boolean isClickable(){
        return super.isClickable() && this.visible.getAsBoolean();
    }

    @Override
    public int width(){
        // A hidden button can't be hovered
        return this.visible.getAsBoolean() ? super.width() : 0;
    }

    @Override
    public Component getNarrationMessage(){
        return TextComponents.translation("wormhole.screen.color").get();
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        if(this.visible.getAsBoolean()){
            ScreenParts.swatch(graphics, this.x, this.y, SIZE, this.color.get(), this.isFocused() ? "_hovered" : "");
            ScreenParts.sprite(graphics, "swatch_26_mark", this.x + SIZE - 10, this.y + SIZE - 7, 9, 6);
        }
        super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
        DyeColor color = this.color.get();
        tooltips.accept(TextComponents.translation("wormhole.screen.color").get());
        tooltips.accept(TextComponents.translation(color == null ? "wormhole.screen.color.random" : "wormhole.color." + color.getSerializedName()).color(ChatFormatting.GOLD).get());
    }
}
