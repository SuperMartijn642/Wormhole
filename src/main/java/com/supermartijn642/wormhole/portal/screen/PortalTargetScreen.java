package com.supermartijn642.wormhole.portal.screen;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.platform.GlStateManager;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.ScreenUtils;
import com.supermartijn642.core.gui.widget.premade.*;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portal.packets.PortalAddTargetPacket;
import com.supermartijn642.wormhole.portal.packets.PortalClearTargetPacket;
import com.supermartijn642.wormhole.portal.packets.PortalMoveTargetPacket;
import com.supermartijn642.wormhole.portal.packets.PortalSelectTargetPacket;
import com.supermartijn642.wormhole.screen.ArrowButton;
import com.supermartijn642.wormhole.screen.WormholeColoredButton;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.item.DyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.dimension.DimensionType;

import java.util.LinkedList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Created 11/3/2020 by SuperMartijn642
 */
public class PortalTargetScreen extends PortalGroupScreen {

    private static final ResourceLocation BACKGROUND = getTexture("select_target_screen/background"), BACKGROUND_WITH_DEVICE = getTexture("select_target_screen/background_with_device");
    private static final ResourceLocation SELECT_HIGHLIGHT = getTexture("select_target_screen/select_highlight"), SELECT_HIGHLIGHT_DEVICE = getTexture("select_target_screen/device_select_highlight");
    private static final ResourceLocation HOVER_HIGHLIGHT = getTexture("select_target_screen/hover_highlight"), HOVER_HIGHLIGHT_DEVICE = getTexture("select_target_screen/device_hover_highlight");
    private static final ResourceLocation LOCATION_ICON = getTexture("select_target_screen/location_icon");
    private static final ResourceLocation ENERGY_ICON = getTexture("select_target_screen/lightning_icon");
    private static final ResourceLocation DIMENSION_ICON = getTexture("select_target_screen/dimension_icon");
    private static final ResourceLocation DIRECTION_ICON = getTexture("select_target_screen/direction_icon");
    private static final ResourceLocation STAR_ICON = getTexture("select_target_screen/star_icon");
    private static final ResourceLocation SEPARATOR = getTexture("select_target_screen/separator");
    private static final ResourceLocation SCROLLBAR_THUMB = getTexture("select_target_screen/scrollbar_thumb"), SCROLLBAR_THUMB_HOVER = getTexture("select_target_screen/scrollbar_thumb_hover");

    private static ResourceLocation getTexture(String name){
        return new ResourceLocation("wormhole", "textures/gui/" + name + ".png");
    }

    private static final int WIDTH = 240, HEIGHT = 185;
    private static final int WIDTH_WITH_DEVICE = 353, HEIGHT_WITH_DEVICE = 185;
    private static final int VISIBLE_ROWS = 10;
    private static final int SCROLLBAR_X = 136, SCROLLBAR_Y = 16, SCROLLBAR_WIDTH = 4, SCROLLBAR_HEIGHT = 160, MIN_THUMB_HEIGHT = 8;

    private final boolean hasTargetDevice;
    public final Hand hand;

    // Scroll offset of the portal target list in pixels
    private int scrollOffset = 0;
    private double scrollRemainder = 0;
    private int selectedPortalTarget;
    private int selectedDeviceTarget = -1;
    private ScrollbarWidget scrollbar;
    private int scrollbarThumbHeight;
    private final List<TargetNameLabel> portalTargetNameLabels = new LinkedList<>();
    private final List<ArrowButton> portalUpArrows = new LinkedList<>();
    private final List<ArrowButton> portalDownArrows = new LinkedList<>();
    private final List<LabelWidget> deviceTargetNameLabels = new LinkedList<>();
    private WormholeColoredButton selectButton, removeButton;
    private PortalTargetEditColorButton colorButton;

    public PortalTargetScreen(BlockPos pos){
        super(0, 0, pos);

        // set the selected target to the portal's active target if it's not null
        if(this.validateObjectOrClose())
            this.selectedPortalTarget = this.object.getActiveTarget() == null ? -1 : this.object.getActiveTargetIndex();

        // check for a target device
        Hand hand = Hand.MAIN_HAND;
        ItemStack stack = ClientUtils.getPlayer().getItemInHand(Hand.MAIN_HAND);
        if(!(stack.getItem() instanceof TargetDeviceItem)){
            stack = ClientUtils.getPlayer().getItemInHand(Hand.OFF_HAND);
            hand = Hand.OFF_HAND;
        }
        this.hasTargetDevice = stack.getItem() instanceof TargetDeviceItem;
        this.hand = hand;
    }

    public PortalTargetScreen(BlockPos pos, int scrollOffset, int selectedPortalTarget, int selectedDeviceTarget){
        this(pos);
        if(this.validateObjectOrClose())
            this.scrollOffset = Math.min(scrollOffset, this.maxScrollOffset());
        this.selectedPortalTarget = selectedPortalTarget;
        this.selectedDeviceTarget = selectedDeviceTarget;
    }

    @Override
    protected ITextComponent getNarrationMessage(PortalGroup object){
        return TextComponents.translation("wormhole.portal.targets.gui.title").get();
    }

    @Override
    protected int width(PortalGroup object){
        return this.hasTargetDevice ? WIDTH_WITH_DEVICE : WIDTH;
    }

    @Override
    protected int height(PortalGroup object){
        return this.hasTargetDevice ? HEIGHT_WITH_DEVICE : HEIGHT;
    }

    @Override
    protected void addWidgets(PortalGroup group){
        this.addPortalTargetWidgets(group);
        this.updateScrollbar();
        if(this.hasTargetDevice)
            this.addDeviceTargetWidgets();

        this.selectButton = this.addWidget(new WormholeColoredButton(160, 146, 62, 11, TextComponents.translation("wormhole.portal.targets.gui.select").get(), () ->
            Wormhole.CHANNEL.sendToServer(new PortalSelectTargetPacket(this.object, this.selectedPortalTarget))
        ));
        this.removeButton = this.addWidget(new WormholeColoredButton(160, 160, 62, 11, TextComponents.translation("wormhole.portal.targets.gui.remove").get(), () -> {
            if(this.selectedPortalTarget >= 0)
                Wormhole.CHANNEL.sendToServer(new PortalClearTargetPacket(this.object, this.selectedPortalTarget));
            else if(this.selectedDeviceTarget >= 0)
                Wormhole.CHANNEL.sendToServer(new PortalAddTargetPacket(this.object, this.hand, this.selectedDeviceTarget));
        }));
        Supplier<DyeColor> color = () -> {
            PortalTarget target = this.object.getTarget(this.selectedPortalTarget);
            return target == null ? null : target.color;
        };
        this.colorButton = this.addWidget(new PortalTargetEditColorButton(this, 150, 91, () -> this.selectedPortalTarget, color, () -> WormholeClient.openPortalTargetScreen(this.pos, this.scrollOffset, this.selectedPortalTarget, this.selectedDeviceTarget)));

        // back button
        this.addWidget(new ButtonWidget(-35, 5, 30, 15, TextComponents.translation("wormhole.portal.targets.gui.return").get(), () -> WormholeClient.openPortalOverviewScreen(this.pos)));
    }

    @Override
    protected void renderBackground(MatrixStack poseStack, int mouseX, int mouseY, PortalGroup object){
        ScreenUtils.bindTexture(this.hasTargetDevice ? BACKGROUND_WITH_DEVICE : BACKGROUND);
        ScreenUtils.drawTexture(poseStack, 0, 0, this.width(), this.height());

        // draw target select highlight
        GlStateManager._enableAlphaTest();
        int selectedY = 16 + 16 * this.selectedPortalTarget - this.scrollOffset;
        if(this.selectedPortalTarget >= 0 && selectedY > 0 && selectedY < 176){
            ScreenUtils.bindTexture(SELECT_HIGHLIGHT);
            ScreenUtils.withScissor(poseStack, 5, 16, 130, 160, () -> ScreenUtils.drawTexture(poseStack, 5, selectedY, 130, 16));
        }else if(this.hasTargetDevice && this.selectedDeviceTarget >= 0 && this.selectedDeviceTarget < 10){
            ScreenUtils.bindTexture(SELECT_HIGHLIGHT_DEVICE);
            ScreenUtils.drawTexture(poseStack, 242, 16 + 16 * this.selectedDeviceTarget, 106, 16);
        }

        super.renderBackground(poseStack, mouseX, mouseY, object);
    }

    @Override
    protected void render(MatrixStack poseStack, int mouseX, int mouseY, PortalGroup group){
        super.render(poseStack, mouseX, mouseY, group);

        // draw scrollbar thumb over the scrollbar widget's own scroller
        if(this.scrollbar != null && this.canScroll()){
            float thumbY = this.thumbY();
            int thumbHeight = this.scrollbarThumbHeight;
            boolean hovered = (this.dragging && this.focusedWidget == this.scrollbar) || (mouseX >= SCROLLBAR_X && mouseX < SCROLLBAR_X + SCROLLBAR_WIDTH && mouseY >= thumbY && mouseY < thumbY + thumbHeight);
            GlStateManager._enableAlphaTest();
            ScreenUtils.bindTexture(hovered ? SCROLLBAR_THUMB_HOVER : SCROLLBAR_THUMB);
            ScreenUtils.drawTexture(poseStack, SCROLLBAR_X, thumbY, SCROLLBAR_WIDTH, 2, 0, 0, 1, 2 / 8f);
            ScreenUtils.drawTexture(poseStack, SCROLLBAR_X, thumbY + 2, SCROLLBAR_WIDTH, thumbHeight - 4, 0, 2 / 8f, 1, 4 / 8f);
            ScreenUtils.drawTexture(poseStack, SCROLLBAR_X, thumbY + thumbHeight - 2, SCROLLBAR_WIDTH, 2, 0, 6 / 8f, 1, 2 / 8f);
        }

        // draw titles
        ScreenUtils.drawCenteredString(poseStack, TextComponents.translation("wormhole.portal.targets.gui.title").get(), 70, 3, Integer.MAX_VALUE);
        if(this.hasTargetDevice)
            ScreenUtils.drawCenteredString(poseStack, TextComponents.translation("wormhole.target_device.gui.title").get(), 296, 3, Integer.MAX_VALUE);

        // draw hover highlight
        GlStateManager._enableAlphaTest();
        if(mouseX > 5 && mouseX < 135 && mouseY > 16 && mouseY < 176){
            int targetIndex = (mouseY - 16 + this.scrollOffset) / 16;
            if(group.getTarget(targetIndex) != null){
                ScreenUtils.bindTexture(HOVER_HIGHLIGHT);
                ScreenUtils.withScissor(poseStack, 5, 16, 130, 160, () -> ScreenUtils.drawTexture(poseStack, 5, 16 + targetIndex * 16 - this.scrollOffset, 130, 16));
            }
        }else if(this.hasTargetDevice && mouseX > 242 && mouseX < 348 && mouseY > 16 && mouseY < 176){
            int targetIndex = (mouseY - 16) / 16;
            if(this.getFromDeviceTargets(list -> list.size() > targetIndex && list.get(targetIndex) != null, false)){
                ScreenUtils.bindTexture(HOVER_HIGHLIGHT_DEVICE);
                ScreenUtils.drawTexture(poseStack, 242, 16 + targetIndex * 16, 106, 16);
            }
        }

        int activeTarget = group.getActiveTargetIndex();
        // draw target numbers
        int firstTarget = this.scrollOffset / 16, rowOffset = this.scrollOffset % 16;
        ScreenUtils.withScissor(poseStack, 5, 16, 130, 160, () -> {
            for(int count = 0; count < this.portalTargetNameLabels.size() && firstTarget + count < group.getTotalTargetCapacity(); count++){
                if(firstTarget + count != activeTarget)
                    ScreenUtils.drawCenteredString(poseStack, firstTarget + count + 1 + ".", 14, 21 + count * 16 - rowOffset);
                else{
                    GlStateManager._enableAlphaTest();
                    ScreenUtils.bindTexture(STAR_ICON);
                    ScreenUtils.drawTexture(poseStack, 8, 19 + 16 * count - rowOffset, 10, 10);
                }
            }
        });

        // draw target info
        if(this.selectedPortalTarget >= 0 && this.selectedPortalTarget < group.getTotalTargetCapacity()){
            PortalTarget target = group.getTarget(this.selectedPortalTarget);
            if(target != null)
                this.renderTargetInfo(poseStack, group, target, true);
        }else if(this.hasTargetDevice && this.selectedDeviceTarget >= 0 && this.selectedDeviceTarget < 10){
            PortalTarget target = this.getFromDeviceTargets(list -> this.selectedDeviceTarget < list.size() ? list.get(this.selectedDeviceTarget) : null, null);
            if(target != null)
                this.renderTargetInfo(poseStack, group, target, false);
        }

        this.updateSelectRemoveColorButtons(group);
    }

    private void renderTargetInfo(MatrixStack poseStack, PortalGroup group, PortalTarget target, boolean showColor){
        ScreenUtils.drawCenteredString(poseStack, target.name, 191, 31, Integer.MAX_VALUE);

        ScreenUtils.bindTexture(SEPARATOR);
        ScreenUtils.drawTexture(poseStack, 153, 41, 77, 1);

        // location
        GlStateManager._enableAlphaTest();
        ScreenUtils.bindTexture(LOCATION_ICON);
        ScreenUtils.drawTexture(poseStack, 150, 47, 9, 9);
        ScreenUtils.drawString(poseStack, "(" + target.x + ", " + target.y + ", " + target.z + ")", 161, 48, Integer.MAX_VALUE);
        // dimension
        Block block = null;
        if(target.dimension.equals(DimensionType.OVERWORLD))
            block = Blocks.GRASS_PATH;
        else if(target.dimension.equals(DimensionType.NETHER))
            block = Blocks.NETHERRACK;
        else if(target.dimension.equals(DimensionType.THE_END))
            block = Blocks.END_STONE;
        if(block == null){
            ScreenUtils.bindTexture(DIMENSION_ICON);
            ScreenUtils.drawTexture(poseStack, 150, 59, 9, 9);
        }else{
            ScreenBlockRenderer.drawBlock(poseStack, block, 154.5, 63.5, 5.5, 45, 40);
        }
        ScreenUtils.drawString(poseStack, target.getDimensionDisplayName(), 161, 60, Integer.MAX_VALUE);
        // direction
        GlStateManager._enableAlphaTest();
        ScreenUtils.bindTexture(DIRECTION_ICON);
        ScreenUtils.drawTexture(poseStack, 148, 69, 13, 13);
        ScreenUtils.drawString(poseStack, TextComponents.translation("wormhole.direction." + Direction.fromYRot(target.yaw)).get(), 161, 72, Integer.MAX_VALUE);

        ScreenUtils.bindTexture(SEPARATOR);
        ScreenUtils.drawTexture(poseStack, 153, 85, 77, 1);

        if(showColor){
            // color
            ScreenUtils.drawString(poseStack, TextComponents.translation("wormhole.color." + (target.color == null ? "random" : target.color.getName())).get(), 161, 92, Integer.MAX_VALUE);

            ScreenUtils.bindTexture(SEPARATOR);
            ScreenUtils.drawTexture(poseStack, 153, 105, 77, 1);
        }

        // energy cost
        GlStateManager._enableAlphaTest();
        ScreenUtils.bindTexture(ENERGY_ICON);
        ScreenUtils.drawTexture(poseStack, 150, showColor ? 111 : 91, 9, 9);
        int cost = PortalGroup.getTeleportCostToTarget(ClientUtils.getWorld(), group.getCenterPos(), target);
        ScreenUtils.drawString(poseStack, EnergyFormat.formatEnergyWithUnit(cost), 161, showColor ? 112 : 92, Integer.MAX_VALUE);
    }

    private void addPortalTargetWidgets(PortalGroup group){
        int portalCapacity = group.getTotalTargetCapacity();

        // Clip the rows to the list area whilst they are scrolled
        ScissorWidget list = this.addWidget(ScissorWidget.create(5, 16, 130, 160));

        // One extra row for when the list is scrolled in between two rows
        for(int count = 0; count < Math.min(VISIBLE_ROWS + 1, portalCapacity); count++){
            final int index = count;
            int y = 18 + index * 16;
            this.portalTargetNameLabels.add(list.addWidget(new TargetNameLabel(20, y, 102, 12, () -> {
                PortalTarget target = this.object.getTarget(index + this.scrollOffset / 16);
                return (target == null ? TextComponents.empty() : TextComponents.string(target.name)).get();
            })));
            // up arrow
            ArrowButton upArrowButton = new ArrowButton(123, y + 1, true, () -> {
                int targetIndex = this.scrollOffset / 16 + index;
                if(this.selectedPortalTarget == targetIndex)
                    this.selectedPortalTarget -= 1;
                else if(this.selectedPortalTarget == targetIndex - 1)
                    this.selectedPortalTarget += 1;
                Wormhole.CHANNEL.sendToServer(new PortalMoveTargetPacket(this.object, targetIndex, true));
            });
            this.portalUpArrows.add(list.addWidget(upArrowButton));
            // down arrow
            ArrowButton downArrowButton = new ArrowButton(123, y + 6, false, () -> {
                int targetIndex = this.scrollOffset / 16 + index;
                if(this.selectedPortalTarget == targetIndex)
                    this.selectedPortalTarget += 1;
                else if(this.selectedPortalTarget == targetIndex + 1)
                    this.selectedPortalTarget -= 1;
                Wormhole.CHANNEL.sendToServer(new PortalMoveTargetPacket(this.object, targetIndex, false));
            });
            this.portalDownArrows.add(list.addWidget(downArrowButton));
        }

        this.setScrollOffset(this.scrollOffset);
    }

    private void addDeviceTargetWidgets(){
        ItemStack stack = ClientUtils.getPlayer().getItemInHand(this.hand);
        if(stack.isEmpty() || !(stack.getItem() instanceof TargetDeviceItem))
            return;
        int deviceCapacity = TargetDeviceItem.getMaxTargetCount(stack);

        for(int count = 0; count < Math.min(10, deviceCapacity); count++){
            final int index = count;
            int y = 18 + index * 16;
            this.deviceTargetNameLabels.add(this.addWidget(new LabelWidget(244, y, 102, 12, () -> {
                PortalTarget target = getFromDeviceTargets(list -> list.size() > index ? list.get(index) : null, null);
                return (target == null ? TextComponents.empty() : TextComponents.string(target.name)).get();
            })));
        }
    }

    @Override
    public void update(PortalGroup group){
        super.update(group);

        // Clamp the scroll offset and resize the scrollbar in case the capacity changed
        this.setScrollOffset(this.scrollOffset);
        this.updateScrollbar();
    }

    private void updateScrollbar(){
        int thumbHeight = this.canScroll() ? Math.max(MIN_THUMB_HEIGHT, SCROLLBAR_HEIGHT * VISIBLE_ROWS / this.object.getTotalTargetCapacity()) : 0;
        if(thumbHeight == this.scrollbarThumbHeight)
            return;

        // The scroller height of the scrollbar widget is fixed, so replace it when the thumb height changes
        if(this.scrollbar != null)
            this.removeWidget(this.scrollbar);
        this.scrollbar = null;
        this.scrollbarThumbHeight = thumbHeight;
        if(thumbHeight > 0){
            this.scrollbar = this.addWidget(ScrollbarWidget.builder(SCROLLBAR_HEIGHT)
                .position(SCROLLBAR_X, SCROLLBAR_Y)
                .width(SCROLLBAR_WIDTH)
                .scrollerHeight(thumbHeight)
                .scrollValue(() -> this.scrollOffset, () -> 0, this::maxScrollOffset)
                .onChange(value -> this.setScrollOffset((int)Math.round(value)))
                .scrollWheelValueChange(0)
                .scroller(SCROLLBAR_THUMB)
                .noBackground()
                .build());
        }
    }

    private void updateRowPositions(){
        int rowOffset = this.scrollOffset % 16;
        for(int i = 0; i < this.portalTargetNameLabels.size(); i++){
            int y = 18 + i * 16 - rowOffset;
            this.portalTargetNameLabels.get(i).setY(y);
            this.portalUpArrows.get(i).setY(y + 1);
            this.portalDownArrows.get(i).setY(y + 6);
        }
    }

    private void updateArrowButtons(PortalGroup group){
        int capacity = group.getTotalTargetCapacity();
        for(int i = 0; i < this.portalUpArrows.size() && i < this.portalDownArrows.size(); i++){
            final int index = i + this.scrollOffset / 16;
            boolean hasTarget = group.getTarget(index) != null;
            this.portalUpArrows.get(i).active = index > 0 && hasTarget;
            this.portalDownArrows.get(i).active = index < capacity - 1 && hasTarget;
        }
    }

    private void updateSelectRemoveColorButtons(PortalGroup group){
        if(this.selectedPortalTarget >= 0){
            boolean notEmpty = group.getTarget(this.selectedPortalTarget) != null;
            this.selectButton.setVisible();
            this.selectButton.setColorGreen();
            this.selectButton.setText(TextComponents.translation("wormhole.portal.targets.gui.select").get());
            this.selectButton.setActive(notEmpty && group.getActiveTargetIndex() != this.selectedPortalTarget);
            this.removeButton.setVisible();
            this.removeButton.setColorRed();
            this.removeButton.setText(TextComponents.translation("wormhole.portal.targets.gui.remove").get());
            this.removeButton.setActive(notEmpty);
            this.colorButton.visible = notEmpty;
        }else if(this.selectedDeviceTarget >= 0){
            boolean notEmpty = this.getFromDeviceTargets(targets -> targets.size() > this.selectedDeviceTarget && targets.get(this.selectedDeviceTarget) != null, false);
            this.selectButton.setInvisible();
            this.removeButton.setVisible();
            this.removeButton.setColorWhite();
            this.removeButton.setText(TextComponents.translation("wormhole.portal.targets.gui.add").get());
            this.removeButton.setActive(notEmpty);
            this.colorButton.visible = false;
        }else{
            this.selectButton.setInvisible();
            this.removeButton.setInvisible();
            this.colorButton.visible = false;
        }
    }

    @Override
    protected void renderTooltips(MatrixStack poseStack, int mouseX, int mouseY, PortalGroup group){
        // location
        if(mouseX >= 149 && mouseX <= 160 && mouseY >= 46 && mouseY <= 57)
            ScreenUtils.drawTooltip(poseStack, TextComponents.translation("wormhole.target.location").get(), mouseX, mouseY);
            // dimension
        else if(mouseX >= 149 && mouseX <= 160 && mouseY >= 58 && mouseY <= 69)
            ScreenUtils.drawTooltip(poseStack, TextComponents.translation("wormhole.target.dimension").get(), mouseX, mouseY);
            // direction
        else if(mouseX >= 149 && mouseX <= 160 && mouseY >= 70 && mouseY <= 81)
            ScreenUtils.drawTooltip(poseStack, TextComponents.translation("wormhole.target.direction").get(), mouseX, mouseY);
            // energy
        else if(mouseX >= 149 && mouseX <= 160 && (this.selectedPortalTarget >= 0 ? mouseY >= 110 && mouseY <= 121 : mouseY >= 90 && mouseY <= 101))
            ScreenUtils.drawTooltip(poseStack, TextComponents.translation("wormhole.target.teleport_cost").get(), mouseX, mouseY);

        super.renderTooltips(poseStack, mouseX, mouseY, group);
    }

    public <T> T getFromDeviceTargets(Function<List<PortalTarget>,T> function, T other){
        ItemStack stack = ClientUtils.getPlayer().getItemInHand(this.hand);
        if(!stack.isEmpty() && stack.getItem() instanceof TargetDeviceItem)
            return function.apply(TargetDeviceItem.getTargets(stack));
        return other;
    }

    private boolean canScroll(){
        return this.object.getTotalTargetCapacity() > VISIBLE_ROWS;
    }

    private int maxScrollOffset(){
        return Math.max(0, this.object.getTotalTargetCapacity() - VISIBLE_ROWS) * 16;
    }

    private float thumbY(){
        return SCROLLBAR_Y + (SCROLLBAR_HEIGHT - this.scrollbarThumbHeight) * (float)this.scrollOffset / this.maxScrollOffset();
    }

    private void setScrollOffset(int offset){
        this.scrollOffset = Math.min(Math.max(0, offset), this.maxScrollOffset());
        this.updateRowPositions();
        this.updateArrowButtons(this.object);
    }

    private void scroll(int amount){
        this.setScrollOffset(this.scrollOffset + amount * 16);
    }

    @Override
    protected boolean mouseScrolled(int mouseX, int mouseY, double scrollAmount, boolean hasBeenHandled, PortalGroup object){
        if(!hasBeenHandled && mouseX >= 5 && mouseX <= SCROLLBAR_X + SCROLLBAR_WIDTH && mouseY >= 16 && mouseY <= 183){
            this.scrollRemainder -= scrollAmount;
            int amount = (int)this.scrollRemainder;
            this.scrollRemainder -= amount;
            if(amount != 0)
                this.scroll(amount);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollAmount, hasBeenHandled, object);
    }

    @Override
    protected boolean mousePressed(int mouseX, int mouseY, int button, boolean hasBeenHandled, PortalGroup group){
        hasBeenHandled |= super.mousePressed(mouseX, mouseY, button, hasBeenHandled, group);

        if(button == 0){
            if(mouseX > 5 && mouseX < 135 && mouseY > 16 && mouseY < 176){
                int targetIndex = (mouseY - 16 + this.scrollOffset) / 16;
                if(group.getTarget(targetIndex) != null){
                    AbstractButtonWidget.playClickSound();
                    this.selectedPortalTarget = targetIndex;
                    this.selectedDeviceTarget = -1;
                }
                return true;
            }else if(this.hasTargetDevice && mouseX > 242 && mouseX < 348 && mouseY > 16 && mouseY < 176){
                int targetIndex = (mouseY - 16) / 16;
                if(this.getFromDeviceTargets(list -> list.size() > targetIndex && list.get(targetIndex) != null, false)){
                    AbstractButtonWidget.playClickSound();
                    this.selectedPortalTarget = -1;
                    this.selectedDeviceTarget = targetIndex;
                }
                return true;
            }
        }

        return hasBeenHandled;
    }

    private static class TargetNameLabel extends LabelWidget {

        public TargetNameLabel(int x, int y, int width, int height, Supplier<ITextComponent> text){
            super(x, y, width, height, text);
        }

        public void setY(int y){
            this.y = y;
        }
    }
}
