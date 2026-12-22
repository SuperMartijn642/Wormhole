package com.supermartijn642.wormhole.portal.screen;

import com.mojang.blaze3d.systems.RenderSystem;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.screen.ScreenParts;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.function.Supplier;

/**
 * 3D preview of a portal which can be dragged to rotate it.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalPreviewWidget extends BaseWidget {

    private static final float DEFAULT_PITCH = (float)Math.toRadians(20), DEFAULT_YAW = (float)Math.toRadians(-30);
    private static final float DEFAULT_FLAT_PITCH = (float)Math.toRadians(45);
    private static final float MAX_PITCH = (float)Math.toRadians(90);
    private static final float DRAG_SPEED = (float)Math.toRadians(1.5);
    private static final int DOUBLE_CLICK_TIME = 250;

    private final Supplier<PortalGroup> group;
    private float pitch, yaw;
    private boolean rotating;
    private int lastMouseX, lastMouseY;
    private long lastPressedTime;

    public PortalPreviewWidget(int x, int y, int width, int height, Supplier<PortalGroup> group){
        super(x, y, width, height);
        this.group = group;
        this.resetRotation();
    }

    /**
     * Shows the front of the portal.
     */
    private void resetRotation(){
        PortalShape shape = this.group.get().shape;
        this.pitch = shape.minCorner.getY() == shape.maxCorner.getY() ? DEFAULT_FLAT_PITCH : DEFAULT_PITCH;
        this.yaw = DEFAULT_YAW + (shape.minCorner.getX() == shape.maxCorner.getX() ? (float)Math.PI / 2 : 0);
    }

    @Override
    public Component getNarrationMessage(){
        return TextComponents.translation("wormhole.portal.screen.preview").get();
    }

    @Override
    public void render(WidgetRenderContext context, int mouseX, int mouseY){
        this.followMouse(mouseX, mouseY);
        ScreenParts.sprite(context.poseStack(), "inset", this.x, this.y, this.width, this.height);
        super.render(context, mouseX, mouseY);
    }

    @Override
    public void renderForeground(WidgetRenderContext context, int mouseX, int mouseY){
        int width = this.width - 2, height = this.height - 2;
        ScreenUtils.withScissor(context.poseStack(), this.x + 1, this.y + 1, width, height,
            () -> PortalRendererHelper.drawPortal(context.poseStack(), this.group.get().shape, this.x + 1, this.y + 1, width, height, this.pitch, this.yaw));
        // The preview is drawn in front of the screen, its depth would hide the text of popups and tooltips
        RenderSystem.getDevice().createCommandEncoder().clearDepthTexture(Minecraft.getInstance().getMainRenderTarget().getDepthTexture(), 1);
        super.renderForeground(context, mouseX, mouseY);
    }

    /**
     * Widgets don't get told when the mouse moves, so this is called whenever the preview is drawn.
     */
    private void followMouse(int mouseX, int mouseY){
        if(this.rotating){
            this.yaw += (mouseX - this.lastMouseX) * DRAG_SPEED;
            this.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, this.pitch + (mouseY - this.lastMouseY) * DRAG_SPEED));
        }
        this.lastMouseX = mouseX;
        this.lastMouseY = mouseY;
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        if(!hasBeenHandled && this.isFocused()){
            long time = Util.getMillis();
            if(time - this.lastPressedTime < DOUBLE_CLICK_TIME)
                this.resetRotation();
            this.lastPressedTime = time;
            this.rotating = true;
            this.lastMouseX = mouseX;
            this.lastMouseY = mouseY;
            return true;
        }
        return super.mousePressed(mouseX, mouseY, button, hasBeenHandled);
    }

    @Override
    public boolean mouseReleased(int mouseX, int mouseY, int button, boolean hasBeenHandled){
        // The mouse may have moved since the preview was drawn
        this.followMouse(mouseX, mouseY);
        this.rotating = false;
        return super.mouseReleased(mouseX, mouseY, button, hasBeenHandled);
    }
}
