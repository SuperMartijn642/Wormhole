package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.TextFieldWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PartTextField extends TextFieldWidget {

    private static final int ICON_SPACE = 11;

    private final String icon;
    private Runnable onEnter = () -> {};
    private Runnable onDeselect = () -> {};
    private BooleanSupplier visible = () -> true;
    private boolean wasSelected;

    /**
     * @param icon name of the icon in front of the text or {@code null}
     */
    public PartTextField(int x, int y, int width, int height, String icon, String text, int maxLength, Consumer<String> changeListener){
        super(icon == null ? x : x + ICON_SPACE, y, icon == null ? width : width - ICON_SPACE, height, text, maxLength, changeListener);
        this.icon = icon;
        this.textShadow = true;
        this.setTextColors(ScreenParts.TEXT, ScreenParts.FAINT, ScreenParts.FAINT);
    }

    /**
     * @param onEnter called when enter is pressed whilst typing
     */
    public PartTextField onEnter(Runnable onEnter){
        this.onEnter = onEnter;
        return this;
    }

    /**
     * @param onDeselect called when the player stops typing in the field
     */
    public PartTextField onDeselect(Runnable onDeselect){
        this.onDeselect = onDeselect;
        return this;
    }

    public PartTextField visibleWhen(BooleanSupplier visible){
        this.visible = visible;
        return this;
    }

    public void setPosition(int x, int y){
        this.x = this.icon == null ? x : x + ICON_SPACE;
        this.y = y;
    }

    /**
     * @return whether the field is visible and covers the given position
     */
    public boolean covers(int mouseX, int mouseY){
        return this.visible.getAsBoolean() && mouseX >= this.x && mouseX < this.x + this.width && mouseY >= this.y && mouseY < this.y + this.height;
    }

    /**
     * Selects the field with the cursor behind the text.
     */
    public void startTyping(){
        this.setSelected(true);
        this.cursorPosition = this.selectionPos = this.getText().length();
        this.moveLineOffsetToCursor();
    }

    @Override
    public int width(){
        // A hidden field can't be hovered
        return this.visible.getAsBoolean() ? super.width() : 0;
    }

    @Override
    public void setSelected(boolean selected){
        super.setSelected(selected);
        this.checkDeselected();
    }

    @Override
    public void update(){
        super.update();
        if(this.isSelected() && !this.visible.getAsBoolean())
            super.setSelected(false);
        this.checkDeselected();
    }

    private void checkDeselected(){
        boolean wasSelected = this.wasSelected;
        this.wasSelected = this.isSelected();
        if(wasSelected && !this.wasSelected)
            this.onDeselect.run();
    }

    @Override
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        if(this.visible.getAsBoolean())
            super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    protected void drawBackground(GuiGraphicsHelper graphics){
        int offset = this.icon == null ? 0 : ICON_SPACE;
        ScreenParts.sprite(graphics, this.isSelected() || this.isFocused() ? "field_focused" : "field", this.x - offset, this.y, this.width + offset, this.height);
        if(this.icon != null)
            ScreenParts.icon(graphics, this.icon, this.x - offset + 4, this.y + (this.height - 7) / 2f, ScreenParts.DIM);
    }

    /**
     * The original reads past the end of the text when the cursor is behind the last word.
     */
    @Override
    protected int getEndOfWord(int fromIndex, boolean left){
        String text = this.getText();
        int index = Math.max(0, Math.min(text.length(), fromIndex));
        if(left){
            while(index > 0 && text.charAt(index - 1) == ' ')
                index--;
            while(index > 0 && text.charAt(index - 1) != ' ')
                index--;
        }else{
            while(index < text.length() && text.charAt(index) == ' ')
                index++;
            while(index < text.length() && text.charAt(index) != ' ')
                index++;
        }
        return index;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        int cursor = this.cursorPosition;
        boolean isPressed = super.mousePressed(mouseX, mouseY, info, isDoubleClick, hasBeenHandled);
        // The original selects only up to the start of the word
        if(isPressed && isDoubleClick && info.button() == InputConstants.MOUSE_BUTTON_LEFT && cursor < this.getText().length() && this.getText().charAt(cursor) != ' ')
            this.cursorPosition = this.getEndOfWord(cursor, false);
        return isPressed;
    }

    @Override
    public boolean keyPressed(KeyEvent event, boolean hasBeenHandled){
        if(!hasBeenHandled && this.isSelected() && (event.keycode() == InputConstants.KEYCODE_RETURN || event.keycode() == InputConstants.KEYCODE_NUMPADENTER)){
            this.onEnter.run();
            return true;
        }
        // There's nothing to stop typing for in an empty field, so let escape close the screen right away
        if(!hasBeenHandled && this.isSelected() && event.isEscape() && this.getText().isEmpty()){
            this.setSelected(false);
            return false;
        }
        return super.keyPressed(event, hasBeenHandled);
    }
}
