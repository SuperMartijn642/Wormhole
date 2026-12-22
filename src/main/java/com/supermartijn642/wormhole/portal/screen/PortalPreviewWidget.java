package com.supermartijn642.wormhole.portal.screen;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.screen.ScreenParts;
import net.minecraft.client.input.MouseButtonInfo;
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

    private final Supplier<PortalGroup> group;
    private final PortalRendererHelper.RenderState renderState = new PortalRendererHelper.RenderState();
    private float pitch, yaw;
    private boolean rotating;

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
    public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        ScreenParts.sprite(graphics, "inset", this.x, this.y, this.width, this.height);
        super.render(context, graphics, mouseX, mouseY);
    }

    @Override
    public void renderForeground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
        PortalRendererHelper.updateState(this.renderState, this.group.get().shape);
        int width = this.width - 2, height = this.height - 2;
        graphics.pushScissor(this.x + 1, this.y + 1, width, height);
        graphics.submitFeatures(this.x + 1, this.y + 1, width, height,
            (poseStack, output) -> PortalRendererHelper.submitPortal(poseStack, output, this.renderState, width, height, this.pitch, this.yaw));
        graphics.popScissor();
        super.renderForeground(context, graphics, mouseX, mouseY);
    }

    @Override
    public boolean mousePressed(int mouseX, int mouseY, MouseButtonInfo info, boolean isDoubleClick, boolean hasBeenHandled){
        if(!hasBeenHandled && this.isFocused()){
            if(isDoubleClick)
                this.resetRotation();
            this.rotating = true;
            return true;
        }
        return super.mousePressed(mouseX, mouseY, info, isDoubleClick, hasBeenHandled);
    }

    @Override
    public boolean mouseDragged(int mouseX, int mouseY, MouseButtonInfo info, double deltaX, double deltaY, boolean hasBeenHandled){
        if(this.rotating){
            this.yaw += (float)deltaX * DRAG_SPEED;
            this.pitch = Math.max(-MAX_PITCH, Math.min(MAX_PITCH, this.pitch + (float)deltaY * DRAG_SPEED));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, info, deltaX, deltaY, hasBeenHandled);
    }

    @Override
    public boolean mouseReleased(int mouseX, int mouseY, MouseButtonInfo info, boolean hasBeenHandled){
        this.rotating = false;
        return super.mouseReleased(mouseX, mouseY, info, hasBeenHandled);
    }
}
