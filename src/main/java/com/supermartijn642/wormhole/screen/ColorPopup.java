package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.CursorTypes;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

import java.util.function.Consumer;

/**
 * Popup to pick the color of a target. Add it before other widgets, so it goes first for the mouse.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class ColorPopup extends BaseWidget {

    public static final int WIDTH = 132, HEIGHT = 60;

    private static final int COLUMNS = 8;
    private static final int RANDOM = ScreenParts.COLORS.length;
    private static final int NONE = -1;

    private boolean open;
    /**
     * Whether the popup was opened by the mouse press which is being handled right now
     */
    private boolean justOpened;
    /**
     * Whether the popup was closed by the mouse press which is being handled right now
     */
    private boolean justClosed;
    private DyeColor selected;
    private Consumer<DyeColor> onPick;

    public ColorPopup(){
        super(0, 0, WIDTH, HEIGHT);
    }

    /**
     * Opens the popup, or closes it if it was already open at the given position.
     * @param selected the current color, {@code null} for random
     * @param onPick   receives the picked color, {@code null} for random
     */
    public void open(int x, int y, DyeColor selected, Consumer<DyeColor> onPick){
        if((this.open || this.justClosed) && this.x == x && this.y == y){
            this.close();
            return;
        }
        this.x = x;
        this.y = y;
        this.selected = selected;
        this.onPick = onPick;
        this.open = true;
        this.justOpened = true;
    }

    public void close(){
        this.open = false;
    }

    public boolean isOpen(){
        return this.open;
    }

    @Override
    public int width(){
        return this.open ? super.width() : 0;
    }

    /**
     * @return whether the popup is open and covers the given position
     */
    public boolean covers(int mouseX, int mouseY){
        return this.open && mouseX >= this.x && mouseX < this.x + WIDTH && mouseY >= this.y && mouseY < this.y + HEIGHT;
    }

    @Override
    public Component getNarrationMessage(){
        return TextComponents.translation("wormhole.screen.color").get();
    }

    @Override
    public void update(){
        super.update();
        this.justOpened = false;
        this.justClosed = false;
    }

    /**
     * @return index of the color at the given position, {@link #RANDOM}, or {@link #NONE}
     */
    private int getColorAt(int mouseX, int mouseY){
        if(!this.open || !this.isFocused())
            return NONE;
        int relativeX = mouseX - this.x - 7, relativeY = mouseY - this.y - 7;
        if(relativeX < 0 || relativeY < 0)
            return NONE;
        if(relativeY < 30)
            return relativeX < COLUMNS * 15 ? relativeX / 15 + relativeY / 15 * COLUMNS : NONE;
        return relativeY >= 33 && relativeY < 46 && relativeX < WIDTH - 14 ? RANDOM : NONE;
    }

    @Override
    public void renderForeground(WidgetRenderContext context, int mouseX, int mouseY){
        if(this.open){
            int hovered = this.getColorAt(mouseX, mouseY);
            PoseStack poseStack = context.poseStack();
            ScreenParts.onTop(poseStack, () -> {
                ScreenParts.sprite(poseStack, "popup", this.x, this.y, WIDTH, HEIGHT);
                for(int i = 0; i < ScreenParts.COLORS.length; i++){
                    DyeColor color = ScreenParts.COLORS[i];
                    String state = color == this.selected ? "_selected" : i == hovered ? "_hovered" : "";
                    ScreenParts.swatch(poseStack, this.x + 7 + i % COLUMNS * 15, this.y + 7 + i / COLUMNS * 15, 13, color, state);
                }
                ScreenParts.swatch(poseStack, this.x + 7, this.y + 40, 13, null, this.selected == null ? "_selected" : hovered == RANDOM ? "_hovered" : "");
                ScreenParts.text(poseStack, TextComponents.translation("wormhole.screen.color.random").get(), this.x + 25, this.y + 43, ScreenParts.TEXT, WIDTH - 32);
            });
        }
        super.renderForeground(context, mouseX, mouseY);
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips){
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        return this.getColorAt(mouseX, mouseY) == NONE ? super.curser(mouseX, mouseY) : CursorTypes.pointingHand();
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        if(!this.open)
            return false;
        if(this.justOpened){
            this.justOpened = false;
            return false;
        }
        if(!this.isFocused()){
            this.close();
            this.justClosed = true;
            return false;
        }
        int index = this.getColorAt(mouseX, mouseY);
        if(index != NONE){
            AbstractButtonWidget.playClickSound();
            this.close();
            this.onPick.accept(index == RANDOM ? null : ScreenParts.COLORS[index]);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, boolean hasBeenHandled){
        if(this.open && !hasBeenHandled && keyCode == InputConstants.KEY_ESCAPE){
            this.close();
            return true;
        }
        return super.keyPressed(keyCode, hasBeenHandled);
    }
}
