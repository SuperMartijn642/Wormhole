package com.supermartijn642.wormhole.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.supermartijn642.core.gui.widget.premade.TextFieldWidget;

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
    public void render(PoseStack poseStack, int mouseX, int mouseY){
        if(!this.visible.getAsBoolean())
            return;
        this.drawBackground(poseStack);
        // Core Lib adds the end of the text in front of the cursor to the start of the text, which only comes out right when the text
        // starts just left of zero, so draw with the field there
        int x = this.x;
        poseStack.pushPose();
        poseStack.translate(x + 5, 0, 0);
        this.x = -5;
        super.render(poseStack, mouseX, mouseY);
        this.x = x;
        poseStack.popPose();
    }

    @Override
    protected void drawBackground(PoseStack poseStack){
        int offset = this.icon == null ? 0 : ICON_SPACE;
        ScreenParts.sprite(poseStack, this.isSelected() || this.isFocused() ? "field_focused" : "field", this.x - offset, this.y, this.width + offset, this.height);
        if(this.icon != null)
            ScreenParts.icon(poseStack, this.icon, this.x - offset + 4, this.y + (this.height - 7) / 2f, ScreenParts.DIM);
    }

    @Override
    public boolean keyPressed(int keyCode, boolean hasBeenHandled){
        if(!hasBeenHandled && this.isSelected() && (keyCode == InputConstants.KEY_RETURN || keyCode == InputConstants.KEY_NUMPADENTER)){
            this.onEnter.run();
            return true;
        }
        // There's nothing to stop typing for in an empty field, so let escape close the screen right away
        if(!hasBeenHandled && this.isSelected() && keyCode == InputConstants.KEY_ESCAPE && this.getText().isEmpty()){
            this.setSelected(false);
            return false;
        }
        return super.keyPressed(keyCode, hasBeenHandled);
    }
}
