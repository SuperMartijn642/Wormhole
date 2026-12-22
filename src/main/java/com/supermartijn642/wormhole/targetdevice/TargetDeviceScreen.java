package com.supermartijn642.wormhole.targetdevice;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.BaseWidget;
import com.supermartijn642.core.gui.widget.ItemBaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.screen.*;
import com.supermartijn642.wormhole.targetdevice.packets.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Created 10/8/2020 by SuperMartijn642
 */
public class TargetDeviceScreen extends ItemBaseWidget {

    private static final int WIDTH = 272, HEIGHT = 184;
    private static final int LEFT = 11, RIGHT = WIDTH - 11;
    private static final int LIST_TOP = 70;

    private final InteractionHand hand;
    private final BlockPos currentPos;
    private final float currentYaw;

    private DeviceTargetList targetList;
    private ColorPopup colorPopup;
    private PartTextField nameField, renameField;

    private UUID selectedId;
    /**
     * Targets which get removed when the screen closes, until then removing them can be undone
     */
    private final Set<UUID> removedIds = new HashSet<>();
    private UUID renamingId;
    private boolean startRenaming;
    private boolean isRenameFieldInView;
    private int targetCount;

    public TargetDeviceScreen(InteractionHand hand, BlockPos pos, float yaw){
        super(0, 0, WIDTH, HEIGHT, hand, stack -> stack.getItem() instanceof TargetDeviceItem);
        this.hand = hand;
        this.currentPos = pos;
        this.currentYaw = yaw;
    }

    @Override
    protected Component getNarrationMessage(ItemStack stack){
        return stack.getHoverName();
    }

    @Override
    protected void addWidgets(ItemStack stack){
        this.targetCount = TargetDeviceItem.getTargets(stack).size();

        // The popup goes first, so it is in front of the other widgets
        this.colorPopup = this.addWidget(new ColorPopup());

        // Current location
        this.nameField = this.addWidget(new PartTextField(LEFT + 5, 47, 167, 14, null, "", PortalTarget.MAX_NAME_LENGTH, text -> {}));
        this.nameField.setSuggestion(ClientUtils.translate("wormhole.target_device.screen.name"));
        this.nameField.onEnter(this::saveTarget);
        this.nameField.setSelected(true);
        this.addWidget(new PartButton(RIGHT - 73, 46, 68, 16, "plus",
            () -> TextComponents.translation("wormhole.target_device.screen.save").get(), this::saveTarget
        ).style("blue").tooltip(this::getSaveProblem).activeWhen(() -> this.getSaveProblem() == null));

        // The rename field goes before the list, so it can be clicked
        this.renameField = this.addWidget(new RenameField());
        this.targetList = this.addWidget(new DeviceTargetList());
    }

    @Override
    protected void update(ItemStack stack){
        super.update(stack);
        // Show new targets
        int targetCount = TargetDeviceItem.getTargets(stack).size();
        if(targetCount > this.targetCount)
            this.targetList.scrollToRow(targetCount - 1);
        this.targetCount = targetCount;
    }

    @Override
    public void discard(){
        this.finishRenaming();
        this.sendRemovals();
        super.discard();
    }

    private ItemStack getDevice(){
        return ClientUtils.getPlayer().getItemInHand(this.hand);
    }

    /**
     * @return the number of targets which stay in the device
     */
    private int getKeptTargetCount(ItemStack device){
        int count = 0;
        for(PortalTarget target : TargetDeviceItem.getTargets(device)){
            if(!this.removedIds.contains(target.id))
                count++;
        }
        return count;
    }

    /**
     * @return the reason why the current location can't be saved, or {@code null} if it can be saved
     */
    private Component getSaveProblem(){
        ItemStack device = this.getDevice();
        if(this.getKeptTargetCount(device) >= TargetDeviceItem.getMaxTargetCount(device))
            return TextComponents.translation("wormhole.screen.no_free_slots").get();
        if(PortalTarget.limitName(this.nameField.getText()).isEmpty())
            return TextComponents.translation("wormhole.target_device.screen.no_name").get();
        return null;
    }

    private void saveTarget(){
        if(this.getSaveProblem() != null)
            return;
        this.finishRenaming();
        // The removed targets still take up space
        ItemStack device = this.getDevice();
        if(TargetDeviceItem.getTargets(device).size() >= TargetDeviceItem.getMaxTargetCount(device))
            this.sendRemovals();
        Wormhole.CHANNEL.sendToServer(new TargetDeviceAddPacket(this.hand, PortalTarget.limitName(this.nameField.getText())));
        this.nameField.clear();
    }

    private void sendRemovals(){
        for(PortalTarget target : TargetDeviceItem.getTargets(this.getDevice())){
            if(this.removedIds.contains(target.id))
                Wormhole.CHANNEL.sendToServer(new TargetDeviceRemovePacket(this.hand, target.id));
        }
    }

    private void startRenaming(PortalTarget target){
        // Also finishes renaming the previous target, which would otherwise happen when the field changes to this target
        this.renameField.setSelected(false);
        this.finishRenaming();
        this.renamingId = target.id;
        this.renameField.setTextSuppressed(target.name);
        // The field would lose its focus again if it got it whilst the mouse press is being handled
        this.startRenaming = true;
    }

    private void finishRenaming(){
        UUID id = this.renamingId;
        if(id == null)
            return;
        this.renamingId = null;
        this.startRenaming = false;
        String name = PortalTarget.limitName(this.renameField.getText());
        int index = TargetDeviceItem.getTargetIndex(this.getDevice(), id);
        if(index >= 0 && !name.isEmpty() && !name.equals(TargetDeviceItem.getTargets(this.getDevice()).get(index).name))
            Wormhole.CHANNEL.sendToServer(new TargetDeviceNamePacket(this.hand, id, name));
    }

    @Override
    protected void renderBackground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, ItemStack device){
        this.targetList.positionRenameField();
        if(this.startRenaming){
            this.startRenaming = false;
            this.nameField.setSelected(false);
            this.renameField.startTyping();
        }
        // The list keeps its focus as long as the mouse is over it, also when something is in front of it
        BaseWidget front = this.colorPopup.covers(mouseX, mouseY) ? this.colorPopup : this.renameField.covers(mouseX, mouseY) ? this.renameField : null;
        if(front != null && this.focusedWidget != null && this.focusedWidget != front && !this.dragging){
            this.focusedWidget.setFocused(false);
            this.focusedWidget = null;
        }

        ScreenParts.window(graphics, 0, 0, WIDTH, HEIGHT, true);
        Component count = ScreenParts.targetCount(this.getKeptTargetCount(device), Math.max(0, TargetDeviceItem.getMaxTargetCount(device)), WIDTH - 40 - ScreenParts.width(device.getHoverName()));
        ScreenParts.title(graphics, 0, 0, WIDTH, device.getHoverName(), WIDTH - 40 - ScreenParts.width(count));
        ScreenParts.textRight(graphics, count, WIDTH - 16, 13, ScreenParts.DIM);
        this.renderCurrentLocation(graphics);
        super.renderBackground(context, graphics, mouseX, mouseY, device);
    }

    @Override
    protected void renderTooltips(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, ItemStack device){
        ScreenParts.tooltips(context, graphics, mouseX, mouseY, (x, y) -> super.renderTooltips(context, graphics, x, y, device));
    }

    private void renderCurrentLocation(GuiGraphicsHelper graphics){
        ScreenParts.sprite(graphics, "plate", LEFT, 28, RIGHT - LEFT, 38);
        ScreenParts.text(graphics, TextComponents.translation("wormhole.target_device.screen.here").get(), LEFT + 6, 33, ScreenParts.LIGHT, 120);
        ScreenParts.dimension(graphics, ClientUtils.getWorld().dimension(), RIGHT - 116, 33);
        int x = this.currentPos.getX(), y = this.currentPos.getY(), z = this.currentPos.getZ();
        Component direction = TextComponents.translation("wormhole.direction." + Direction.fromYRot(this.currentYaw).getSerializedName()).get();
        Component location = TextComponents.translation("wormhole.target_device.screen.location", x, y, z, direction).get();
        if(ScreenParts.width(location) > 100)
            location = ScreenParts.position(x, y, z);
        ScreenParts.text(graphics, location, RIGHT - 105, 33, ScreenParts.DIM, 100);
    }

    /**
     * Field on top of the row whose target is being renamed.
     */
    private class RenameField extends PartTextField {

        public RenameField(){
            super(0, 0, 108, 14, null, "", PortalTarget.MAX_NAME_LENGTH, text -> {});
            this.onEnter(() -> this.setSelected(false)).onDeselect(TargetDeviceScreen.this::finishRenaming)
                .visibleWhen(() -> TargetDeviceScreen.this.renamingId != null && TargetDeviceScreen.this.isRenameFieldInView);
        }

        @Override
        public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
            // The list is drawn after this field
        }

        @Override
        public void renderForeground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
            super.render(context, graphics, mouseX, mouseY);
            super.renderForeground(context, graphics, mouseX, mouseY);
        }
    }

    private class DeviceTargetList extends TargetListWidget {

        public DeviceTargetList(){
            super(LEFT, LIST_TOP, RIGHT - LEFT, 103, 20, false);
        }

        public void positionRenameField(){
            int row = TargetDeviceScreen.this.renamingId == null ? -1 : TargetDeviceItem.getTargetIndex(TargetDeviceScreen.this.getDevice(), TargetDeviceScreen.this.renamingId);
            int y = this.getRowY(row);
            TargetDeviceScreen.this.isRenameFieldInView = row >= 0 && y > this.y - 3 && y + 17 < this.y + this.height;
            TargetDeviceScreen.this.renameField.setPosition(this.x + 27, y + 3);
        }

        @Override
        protected List<Entry> getEntries(){
            List<Entry> entries = new ArrayList<>();
            for(PortalTarget target : TargetDeviceItem.getTargets(TargetDeviceScreen.this.getDevice()))
                entries.add(new Entry(entries.size(), target));
            return entries;
        }

        @Override
        protected int getFreeRows(){
            ItemStack device = TargetDeviceScreen.this.getDevice();
            return Math.max(0, TargetDeviceItem.getMaxTargetCount(device) - TargetDeviceItem.getTargets(device).size());
        }

        private int getNameWidth(int rowWidth){
            return rowWidth - 111 - 28 - 16;
        }

        /**
         * @return what is at the given position in the row
         */
        private RowPart getPartAt(Entry entry, int rowWidth, int mouseX, int mouseY){
            if(TargetDeviceScreen.this.removedIds.contains(entry.target.id))
                return mouseX >= rowWidth - 52 && mouseX < rowWidth - 3 && mouseY >= 3 && mouseY < 17 ? RowPart.UNDO : RowPart.NONE;
            if(mouseX >= 11 && mouseX < 24 && mouseY >= 3 && mouseY < 16)
                return RowPart.COLOR;
            int penX = 28 + Math.min(this.getNameWidth(rowWidth), ScreenParts.width(Component.literal(entry.target.name))) + 4;
            if(mouseX >= penX - 2 && mouseX < penX + 9 && mouseY >= 4 && mouseY < 15)
                return RowPart.PEN;
            if(entry.target.id.equals(TargetDeviceScreen.this.selectedId) && mouseX >= rowWidth - 18 && mouseX < rowWidth - 3 && mouseY >= 2 && mouseY < 17)
                return RowPart.BIN;
            return RowPart.NONE;
        }

        @Override
        protected void renderRow(GuiGraphicsHelper graphics, Entry entry, int x, int y, int width, int height, boolean hovered, int mouseX, int mouseY){
            PortalTarget target = entry.target;
            RowPart part = hovered ? this.getPartAt(entry, width, mouseX - x, mouseY - y) : RowPart.NONE;
            Component name = Component.literal(target.name);
            int nameWidth = this.getNameWidth(width);

            if(TargetDeviceScreen.this.removedIds.contains(target.id)){
                ScreenParts.sprite(graphics, "row_removed", x, y, width, height);
                ScreenParts.swatch(graphics, x + 11, y + 3, 13, target.color, "");
                ScreenParts.text(graphics, name, x + 28, y + 6, ScreenParts.DIM, nameWidth);
                PartButton.draw(graphics, x + width - 52, y + 3, 49, 14, "undo", TextComponents.translation("wormhole.target_device.screen.undo").get(), "steel", true, part == RowPart.UNDO);
                return;
            }

            boolean isSelected = target.id.equals(TargetDeviceScreen.this.selectedId);
            ScreenParts.sprite(graphics, isSelected ? "row_selected" : hovered ? "row_hovered" : "row", x, y, width, height);
            ScreenParts.icon(graphics, "grip", x + 3, y + 6, ScreenParts.FAINT);
            ScreenParts.swatch(graphics, x + 11, y + 3, 13, target.color, part == RowPart.COLOR ? "_hovered" : "");
            if(!target.id.equals(TargetDeviceScreen.this.renamingId)){
                ScreenParts.text(graphics, name, x + 28, y + 6, ScreenParts.TEXT, nameWidth);
                if(isSelected || hovered)
                    ScreenParts.icon(graphics, "pen", x + 28 + Math.min(nameWidth, ScreenParts.width(name)) + 4, y + 6, part == RowPart.PEN ? ScreenParts.TEXT : ScreenParts.DIM);
            }
            ScreenParts.dimension(graphics, target.dimension, x + width - 111, y + 6);
            ScreenParts.text(graphics, ScreenParts.position(target.x, target.y, target.z), x + width - 100, y + 6, ScreenParts.DIM, 80);
            if(isSelected)
                PartButton.draw(graphics, x + width - 18, y + 2, 15, 15, "bin", null, "red", true, part == RowPart.BIN);
        }

        @Override
        protected boolean rowPressed(Entry entry, int rowX, int rowY, int rowWidth, int mouseX, int mouseY, boolean isDoubleClick){
            PortalTarget target = entry.target;
            RowPart part = this.getPartAt(entry, rowWidth, mouseX, mouseY);
            if(part == RowPart.UNDO)
                TargetDeviceScreen.this.removedIds.remove(target.id);
            if(!TargetDeviceScreen.this.removedIds.contains(target.id))
                TargetDeviceScreen.this.selectedId = target.id;
            else
                return false;

            if(part == RowPart.BIN){
                TargetDeviceScreen.this.removedIds.add(target.id);
                TargetDeviceScreen.this.selectedId = null;
            }else if(part == RowPart.PEN || part == RowPart.NONE && isDoubleClick)
                TargetDeviceScreen.this.startRenaming(target);
            else if(part == RowPart.COLOR){
                int popupY = rowY + 18 + ColorPopup.HEIGHT <= HEIGHT - 4 ? rowY + 18 : rowY - ColorPopup.HEIGHT + 1;
                TargetDeviceScreen.this.colorPopup.open(rowX + 8, popupY, target.color,
                    color -> Wormhole.CHANNEL.sendToServer(new TargetDeviceColorPacket(TargetDeviceScreen.this.hand, target.id, color)));
            }
            if(part != RowPart.NONE)
                AbstractButtonWidget.playClickSound();
            return part == RowPart.NONE;
        }

        @Override
        protected void getRowTooltips(Consumer<Component> tooltips, Entry entry, int rowWidth, int mouseX, int mouseY){
            if(TargetDeviceScreen.this.colorPopup.isOpen())
                return;
            RowPart part = this.getPartAt(entry, rowWidth, mouseX, mouseY);
            if(part == RowPart.COLOR)
                tooltips.accept(TextComponents.translation("wormhole.screen.color").get());
            else if(part == RowPart.PEN)
                tooltips.accept(TextComponents.translation("wormhole.screen.rename").get());
            else if(part == RowPart.BIN)
                tooltips.accept(TextComponents.translation("wormhole.screen.remove").get());
            else if(part == RowPart.NONE && mouseX >= rowWidth - 113 && mouseX < rowWidth - 18){
                PortalTarget target = entry.target;
                tooltips.accept(ScreenParts.location(target.x, target.y, target.z, target.yaw));
                tooltips.accept(target.getDimensionDisplayName());
            }
        }

        @Override
        protected boolean canDrop(TargetListWidget source){
            return source == this;
        }

        @Override
        protected void drop(TargetListWidget source, Entry entry, int before){
            Wormhole.CHANNEL.sendToServer(new TargetDeviceMovePacket(TargetDeviceScreen.this.hand, entry.target.id, before));
        }
    }

    private enum RowPart {
        NONE, COLOR, PEN, BIN, UNDO
    }
}
