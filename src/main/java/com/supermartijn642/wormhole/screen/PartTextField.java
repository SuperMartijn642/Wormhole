package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.premade.TextFieldWidget;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.glfw.GLFW;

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
    private int blinkCounter;

    /**
     * @param icon name of the icon in front of the text or {@code null}
     */
    public PartTextField(int x, int y, int width, int height, String icon, String text, int maxLength, Consumer<String> changeListener){
        super(icon == null ? x : x + ICON_SPACE, y, icon == null ? width : width - ICON_SPACE, height, text, maxLength, changeListener);
        this.icon = icon;
        this.textShadow = true;
        this.drawBackground = false;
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
        this.blinkCounter++;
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
    public void render(MatrixStack poseStack, int mouseX, int mouseY){
        if(!this.visible.getAsBoolean())
            return;
        this.drawBackground(poseStack);
        // Core Lib draws the text behind the cursor over the start of the text on this version, so draw the text here
        FontRenderer font = ClientUtils.getFontRenderer();
        String text = this.getText();
        String shown = font.substrByWidth(text.substring(this.lineScrollOffset), this.width - 8);
        int cursor = this.cursorPosition - this.lineScrollOffset;
        int selection = Math.max(0, Math.min(this.selectionPos - this.lineScrollOffset, shown.length()));
        boolean cursorInView = cursor >= 0 && cursor <= shown.length();
        boolean cursorInText = this.cursorPosition < text.length();
        int left = this.x + 4;
        int top = this.y + (this.height - 8) / 2;
        int textEnd = left;
        if(!shown.isEmpty()){
            String start = cursorInView ? shown.substring(0, cursor) : shown;
            ScreenUtils.drawStringWithShadow(poseStack, start, left, top, this.activeTextColor);
            textEnd = left + font.width(start);
        }

        int cursorX;
        if(!cursorInView)
            cursorX = cursor > 0 ? left + this.width : left;
        else if(cursorInText)
            cursorX = textEnd;
        else
            cursorX = shown.isEmpty() ? left : textEnd + 1;

        if(!shown.isEmpty() && cursorInView && cursor < shown.length())
            ScreenUtils.drawStringWithShadow(poseStack, shown.substring(cursor), textEnd, top, this.activeTextColor);
        if(!this.getSuggestion().isEmpty() && text.isEmpty()){
            String suggestion = font.substrByWidth(this.getSuggestion(), this.width - 8 - font.width("...")) + "...";
            ScreenUtils.drawStringWithShadow(poseStack, suggestion, cursorX, top, this.suggestionTextColor);
        }

        if(this.isSelected() && this.blinkCounter / 8 % 2 == 0 && cursorInView){
            if(cursorInText)
                ScreenUtils.fillRect(poseStack, cursorX - 0.5f, top - 1, 1, font.lineHeight, -3092272);
            else
                ScreenUtils.drawStringWithShadow(poseStack, "_", cursorX, top, this.activeTextColor);
        }

        if(selection != cursor)
            this.drawSelectionBox(poseStack, cursorX, top - 1, left + font.width(shown.substring(0, selection)) - 1, top + 1 + font.lineHeight);
    }

    @Override
    protected void onTextChanged(String oldText, String newText){
        this.blinkCounter = 1;
        super.onTextChanged(oldText, newText);
    }

    @Override
    protected void drawBackground(MatrixStack poseStack){
        int offset = this.icon == null ? 0 : ICON_SPACE;
        ScreenParts.sprite(poseStack, this.isSelected() || this.isFocused() ? "field_focused" : "field", this.x - offset, this.y, this.width + offset, this.height);
        if(this.icon != null)
            ScreenParts.icon(poseStack, this.icon, this.x - offset + 4, this.y + (this.height - 7) / 2f, ScreenParts.DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, boolean hasBeenHandled){
        if(!hasBeenHandled && this.isSelected() && (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER)){
            this.onEnter.run();
            return true;
        }
        // There's nothing to stop typing for in an empty field, so let escape close the screen right away
        if(!hasBeenHandled && this.isSelected() && keyCode == GLFW.GLFW_KEY_ESCAPE && this.getText().isEmpty()){
            this.setSelected(false);
            return false;
        }
        return super.keyPressed(keyCode, hasBeenHandled);
    }
}
