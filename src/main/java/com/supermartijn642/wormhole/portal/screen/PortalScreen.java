package com.supermartijn642.wormhole.portal.screen;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.EnergyFormat;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.ObjectBaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.core.gui.widget.premade.AbstractButtonWidget;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.portal.*;
import com.supermartijn642.wormhole.portal.packets.*;
import com.supermartijn642.wormhole.screen.*;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import com.supermartijn642.wormhole.targetdevice.packets.TargetDeviceMovePacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.*;
import java.util.function.Consumer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalScreen extends ObjectBaseWidget<PortalGroup> {

    private static final int WIDTH = 312, HEIGHT = 216;
    /**
     * Left column with the preview or the target device
     */
    private static final int SIDE = 11, SIDE_WIDTH = 90;
    /**
     * Edges of the target list and the selected target
     */
    private static final int LEFT = 107, RIGHT = WIDTH - 11;
    private static final int TOP = 29;
    private static final int PANEL_TOP = 152;
    private static final int MIN_TARGETS_FOR_SEARCH = 11, SEARCH_WIDTH = 114;
    private static final int TABS_LEFT = 191;
    private static final long NOTICE_TIME = 2000;

    private final BlockPos pos;
    /**
     * Hand with a target device, {@code null} if the player doesn't hold one
     */
    private final InteractionHand deviceHand;

    private PortalTargetList targetList;
    private ColorPopup colorPopup;
    private PartTextField searchField, nameField, portalNameField;
    private RenameButton renameButton;

    private boolean showSettings;
    private boolean startRenaming, renaming;
    private final PendingChange<PortalSettings> changedSettings = new PendingChange<>();

    private int selectedIndex;
    private UUID selectedId;
    private PortalTarget selected;
    private Set<UUID> targetIds;
    private String shownName, sentName;
    private String search = "";
    private long portalNoticeTime, deviceNoticeTime;
    private int mouseX, mouseY;

    public PortalScreen(BlockPos pos){
        super(0, 0, WIDTH, HEIGHT, true);
        this.pos = pos;
        this.deviceHand = isTargetDevice(InteractionHand.MAIN_HAND) ? InteractionHand.MAIN_HAND : isTargetDevice(InteractionHand.OFF_HAND) ? InteractionHand.OFF_HAND : null;
    }

    private static boolean isTargetDevice(InteractionHand hand){
        return ClientUtils.getPlayer().getItemInHand(hand).getItem() instanceof TargetDeviceItem;
    }

    @Override
    protected PortalGroup getObject(PortalGroup oldObject){
        return PortalGroupCapability.get(ClientUtils.getWorld()).getGroup(this.pos);
    }

    @Override
    protected boolean validateObject(PortalGroup group){
        return group != null;
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        // The original doesn't check whether the portal still exists
        return this.validateObjectOrClose() ? super.curser(mouseX, mouseY) : null;
    }

    @Override
    protected Component getNarrationMessage(PortalGroup group){
        return group.getDisplayName();
    }

    @Override
    protected void addWidgets(PortalGroup group){
        this.selectedIndex = Math.max(0, group.getActiveTargetIndex());

        // The popup goes first, so it is in front of the other widgets
        this.colorPopup = this.addWidget(new ColorPopup());

        // Title bar
        this.renameButton = this.addWidget(new RenameButton());
        this.portalNameField = this.addWidget(new PartTextField(12, 10, TABS_LEFT - 16, 13, null, "", PortalTarget.MAX_NAME_LENGTH, text -> {}));
        this.portalNameField.onEnter(() -> this.portalNameField.setSelected(false)).onDeselect(this::finishRenaming).visibleWhen(() -> this.renaming);
        this.addWidget(new TabButton(TABS_LEFT, 9, 54, 15, TextComponents.translation("wormhole.screen.targets").get(), () -> !this.showSettings, () -> this.showTab(false)));
        this.addWidget(new TabButton(TABS_LEFT + 54, 9, 56, 15, TextComponents.translation("wormhole.portal.screen.settings").get(), () -> this.showSettings, () -> this.showTab(true)));

        // Preview or target device
        this.targetList = new PortalTargetList();
        if(this.deviceHand == null)
            this.addWidget(new PortalPreviewWidget(SIDE, TOP, SIDE_WIDTH, SIDE_WIDTH, () -> this.object));
        else{
            DeviceTargetList deviceList = this.addWidget(new DeviceTargetList());
            this.targetList.link(deviceList);
        }
        if(WormholeConfig.requirePower.get())
            this.addWidget(new EnergyBarWidget(SIDE, TOP + 110, SIDE_WIDTH, 11, 25, () -> this.object.getStoredEnergy(), () -> this.object.getEnergyCapacity()));
        this.addWidget(new PartButton(SIDE, TOP + 160, SIDE_WIDTH, 16, null,
            () -> TextComponents.translation("wormhole.portal.screen." + (this.object.isWaitingForEnergy() ? "stay_closed" : "close")).get(),
            () -> Wormhole.CHANNEL.sendToServer(new PortalDeactivatePacket(this.object))
        ).style("red").visibleWhen(() -> this.object.isActive() || this.object.isWaitingForEnergy())
            .tooltip(() -> this.object.isWaitingForEnergy() ? TextComponents.translation("wormhole.portal.screen.stay_closed.info").get() : null));

        // Targets
        this.searchField = this.addWidget(new PartTextField(LEFT, TOP, SEARCH_WIDTH, 14, "find", "", PortalTarget.MAX_NAME_LENGTH, text -> this.search = text.trim().toLowerCase(Locale.ROOT)));
        this.searchField.setSuggestion(ClientUtils.translate("wormhole.screen.search"));
        this.searchField.visibleWhen(this::isSearchVisible);
        this.addWidget(this.targetList);
        this.targetList.visibleWhen(() -> !this.showSettings);

        // Selected target
        this.addWidget(new ColorButton(LEFT + 5, PANEL_TOP + 6, () -> this.selected == null ? null : this.selected.color, this::isSelectedVisible, this::openColorPopup) {
            @Override
            protected void getTooltips(Consumer<Component> tooltips){
                // The tooltip would be on top of the popup
                if(!PortalScreen.this.colorPopup.isOpen())
                    super.getTooltips(tooltips);
            }
        });
        this.nameField = this.addWidget(new PartTextField(LEFT + 35, PANEL_TOP + 6, 123, 13, null, "", PortalTarget.MAX_NAME_LENGTH, text -> {}));
        this.nameField.onEnter(() -> this.nameField.setSelected(false)).onDeselect(this::sendName).visibleWhen(this::isSelectedVisible);
        this.addWidget(new PartButton(RIGHT - 34, PANEL_TOP + 5, 29, 15, "bin", null,
            () -> Wormhole.CHANNEL.sendToServer(new PortalClearTargetPacket(this.object, this.selectedId))
        ).style("steel").tooltip(() -> TextComponents.translation("wormhole.screen.remove").get()).visibleWhen(this::isSelectedVisible));
        this.addWidget(new PartButton(RIGHT - 67, PANEL_TOP + 34, 62, 14, "go",
            () -> TextComponents.translation("wormhole.portal.screen.open").get(),
            () -> this.openTarget(this.selectedId)
        ).style("blue").tooltip(() -> this.selected == null ? null : this.getOpenProblem(this.selected))
            .activeWhen(() -> this.selected != null && this.getOpenProblem(this.selected) == null)
            .visibleWhen(this::isSelectedVisible));

        this.addSettings();

        this.refreshSelection(group);
        this.targetList.scrollToTarget(this.selectedId);
        this.targetIds = getTargetIds(group);
    }

    private static Set<UUID> getTargetIds(PortalGroup group){
        Set<UUID> ids = new LinkedHashSet<>();
        for(int i = 0; i < group.getTotalTargetCapacity(); i++){
            PortalTarget target = group.getTarget(i);
            if(target != null)
                ids.add(target.id);
        }
        return ids;
    }

    private void addSettings(){
        SettingsWidget settings = this.addWidget(new SettingsWidget(LEFT, TOP, RIGHT - LEFT, 176, TextComponents.translation("wormhole.portal.screen.settings").get()));
        settings.visibleWhen(() -> this.showSettings);
        settings.addChoice(settingLabel("surface"), PortalSurface.values(), value -> optionName("surface", value),
            () -> this.getSettings().surface, value -> this.changeSettings(this.getSettings().withSurface(value))
        ).decoration(32, (graphics, x, y) -> {
            PortalSurface surface = this.getSettings().surface;
            PortalTarget target = this.object.getActiveTarget();
            DyeColor color = target == null || target.color == null ? DyeColor.BLUE : target.color;
            ScreenParts.swatch(graphics, x, y, 14, color, PortalSurface.NEW, surface == PortalSurface.NEW ? "_selected" : "");
            ScreenParts.swatch(graphics, x + 15, y, 14, color, PortalSurface.CLASSIC, surface == PortalSurface.CLASSIC ? "_selected" : "");
        }).tooltip("wormhole.portal.settings.surface.info");
        settings.addChoice(settingLabel("light"), new PortalLight[]{PortalLight.OFF, PortalLight.DIM, PortalLight.BRIGHT}, value -> optionName("light", value),
            () -> this.getSettings().light, value -> this.changeSettings(this.getSettings().withLight(value))
        ).tooltip("wormhole.portal.settings.light.info");
        settings.addDropdown(settingLabel("after_trip"), 86, PortalSettings.AfterTrip.values(), value -> optionName("after_trip", value),
            () -> this.getSettings().afterTrip, value -> this.changeSettings(this.getSettings().withAfterTrip(value))
        ).tooltip("wormhole.portal.settings.after_trip.info");
        settings.addDropdown(settingLabel("close_delay"), 62, PortalSettings.CloseDelay.values(), value -> optionName("close_delay", value),
            () -> this.getSettings().closeDelay, value -> this.changeSettings(this.getSettings().withCloseDelay(value))
        ).tooltip("wormhole.portal.settings.close_delay.info");
        settings.addSwitch(settingLabel("reopen_when_charged"),
            () -> this.getSettings().reopenWhenCharged, value -> this.changeSettings(this.getSettings().withReopenWhenCharged(value))
        ).tooltip("wormhole.portal.settings.reopen_when_charged.info");
        settings.addSwitch(settingLabel("keep_speed"),
            () -> this.getSettings().keepSpeed, value -> this.changeSettings(this.getSettings().withKeepSpeed(value))
        ).tooltip("wormhole.portal.settings.keep_speed.info");
        settings.addSwitch(settingLabel("sounds"),
            () -> this.getSettings().sounds, value -> this.changeSettings(this.getSettings().withSounds(value))
        ).tooltip("wormhole.portal.settings.sounds.info");
        settings.addSwitch(settingLabel("particles"),
            () -> this.getSettings().particles, value -> this.changeSettings(this.getSettings().withParticles(value))
        ).tooltip("wormhole.portal.settings.particles.info");
    }

    private static Component settingLabel(String setting){
        return TextComponents.translation("wormhole.portal.settings." + setting).get();
    }

    private static Component optionName(String setting, StringRepresentable option){
        return TextComponents.translation("wormhole.portal.settings." + setting + "." + option.getSerializedName()).get();
    }

    @Override
    protected void update(PortalGroup group){
        super.update(group);
        this.refreshSelection(group);
        if(!this.hasSearch() && !this.search.isEmpty())
            this.searchField.clear();
        // Show new targets
        Set<UUID> targetIds = getTargetIds(group);
        for(UUID id : targetIds){
            if(!this.targetIds.contains(id))
                this.targetList.scrollToTarget(id);
        }
        this.targetIds = targetIds;
    }

    @Override
    public void discard(){
        if(this.object != null){
            this.sendName();
            if(this.renaming)
                this.finishRenaming();
        }
        super.discard();
    }

    private void showTab(boolean settings){
        this.sendName();
        this.colorPopup.close();
        this.showSettings = settings;
    }

    private boolean hasSearch(){
        return this.targetList.getTargetCount() >= MIN_TARGETS_FOR_SEARCH;
    }

    private boolean isSearchVisible(){
        return !this.showSettings && this.hasSearch();
    }

    private boolean isSelectedVisible(){
        return !this.showSettings && this.selected != null;
    }

    /**
     * @return the settings of the portal, including changes the server hasn't answered yet
     */
    private PortalSettings getSettings(){
        return this.changedSettings.get(this.object.getSettings());
    }

    private void changeSettings(PortalSettings settings){
        if(settings.equals(this.getSettings()))
            return;
        this.changedSettings.set(settings);
        Wormhole.CHANNEL.sendToServer(new PortalSettingsPacket(this.object, settings));
    }

    /**
     * Removes the name when nothing was entered, the portal is then called after its position again.
     */
    private void finishRenaming(){
        this.renaming = false;
        this.changeSettings(this.getSettings().withName(this.portalNameField.getText()));
    }

    private Component getTitle(PortalGroup group){
        String name = this.getSettings().name;
        return name.isEmpty() ? group.getDefaultName() : Component.literal(name);
    }

    /**
     * Finds the selected target again after targets have been changed.
     */
    private void refreshSelection(PortalGroup group){
        PortalTarget target = group.getTarget(this.selectedIndex);
        if(target == null || !target.id.equals(this.selectedId)){
            // Select the target which took the place of the selected target if it's gone
            int index = -1;
            for(int i = 0; i < group.getTotalTargetCapacity(); i++){
                target = group.getTarget(i);
                if(target == null)
                    continue;
                if(target.id.equals(this.selectedId)){
                    index = i;
                    break;
                }
                if(index < this.selectedIndex)
                    index = i;
            }
            target = group.getTarget(index);
            this.selectedIndex = Math.max(0, index);
        }
        this.setSelected(this.selectedIndex, target);
    }

    private void setSelected(int index, PortalTarget target){
        UUID id = target == null ? null : target.id;
        boolean isSame = id != null && id.equals(this.selectedId);
        this.selectedIndex = index;
        this.selectedId = id;
        this.selected = target;
        if(target == null || isSame && target.name.equals(this.shownName))
            return;
        this.shownName = target.name;
        this.sentName = null;
        if(!isSame || !this.nameField.isSelected())
            this.nameField.setTextSuppressed(target.name);
        // Don't let the player continue typing in the name of another target
        if(!isSame)
            this.nameField.setSelected(false);
    }

    private void sendName(){
        if(this.selected == null)
            return;
        String name = PortalTarget.limitName(this.nameField.getText());
        if(name.isEmpty())
            this.nameField.setTextSuppressed(this.sentName == null ? this.selected.name : this.sentName);
        else if(!name.equals(this.sentName == null ? this.selected.name : this.sentName)){
            this.sentName = name;
            Wormhole.CHANNEL.sendToServer(new PortalNameTargetPacket(this.object, this.selectedId, name));
        }
    }

    private void openTarget(UUID target){
        Wormhole.CHANNEL.sendToServer(new PortalOpenTargetPacket(this.object, target));
    }

    private void openColorPopup(){
        UUID target = this.selected.id;
        this.colorPopup.open(LEFT + 5, PANEL_TOP - 56, this.selected.color,
            color -> Wormhole.CHANNEL.sendToServer(new PortalColorTargetPacket(this.object, target, color)));
    }

    private boolean isOpenTo(PortalTarget target){
        PortalTarget activeTarget = this.object.isActive() ? this.object.getActiveTarget() : null;
        return activeTarget != null && activeTarget.id.equals(target.id);
    }

    /**
     * @return the reason why the portal can't be opened to the given target, or {@code null} if it can be opened
     */
    private Component getOpenProblem(PortalTarget target){
        if(this.isOpenTo(target))
            return TextComponents.translation("wormhole.portal.screen.already_open").get();
        TravelProblem problem = this.object.getOpenProblem(target);
        return problem == null ? null : problem.getMessage();
    }

    private int getTeleportCost(PortalTarget target){
        return PortalGroup.getTeleportCostToTarget(ClientUtils.getWorld(), this.object.getCenterPos(), target);
    }

    private ItemStack getDevice(){
        ItemStack stack = this.deviceHand == null ? ItemStack.EMPTY : ClientUtils.getPlayer().getItemInHand(this.deviceHand);
        return stack.getItem() instanceof TargetDeviceItem ? stack : ItemStack.EMPTY;
    }

    private boolean hasDeviceSpaceLeft(){
        ItemStack device = this.getDevice();
        return !device.isEmpty() && TargetDeviceItem.getTargets(device).size() < TargetDeviceItem.getMaxTargetCount(device);
    }

    @Override
    protected void renderBackground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, PortalGroup group){
        this.mouseX = mouseX;
        this.mouseY = mouseY;
        // The list keeps its focus as long as the mouse is over it, also when the popup is in front of it
        if(this.colorPopup.covers(mouseX, mouseY) && this.focusedWidget != null && this.focusedWidget != this.colorPopup && !this.dragging){
            this.focusedWidget.setFocused(false);
            this.focusedWidget = null;
        }
        // Done here instead of in the button, as the click on the button would deselect the field again
        if(this.startRenaming){
            this.startRenaming = false;
            this.renaming = true;
            this.portalNameField.setSuggestion(group.getDefaultName().getString());
            this.portalNameField.setTextSuppressed(this.getSettings().name);
            this.portalNameField.startTyping();
        }
        ScreenParts.window(graphics, 0, 0, WIDTH, HEIGHT, group.isActive());
        int titleEnd = ScreenParts.title(graphics, 0, 0, WIDTH, this.renaming ? Component.empty() : this.getTitle(group), TABS_LEFT - 34);
        this.renameButton.setX(titleEnd + 2);
        if(!this.showSettings)
            ScreenParts.sprite(graphics, "plate", LEFT, PANEL_TOP, RIGHT - LEFT, 53);
        super.renderBackground(context, graphics, mouseX, mouseY, group);
    }

    @Override
    protected void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, PortalGroup group){
        if(this.deviceHand != null)
            this.renderDeviceHeader(graphics);
        super.render(context, graphics, mouseX, mouseY, group);
        this.renderStatus(graphics, group);
        if(this.showSettings)
            return;

        // Target count
        boolean isFull = System.currentTimeMillis() - this.portalNoticeTime < NOTICE_TIME;
        Component count = isFull ? TextComponents.translation("wormhole.screen.no_free_slots").get() :
            ScreenParts.targetCount(this.targetList.getTargetCount(), group.getTotalTargetCapacity(), RIGHT - LEFT - SEARCH_WIDTH - 6);
        ScreenParts.textRight(graphics, count, RIGHT, TOP + 3, isFull ? ScreenParts.WARNING : ScreenParts.DIM);
        if(!this.isSearchVisible())
            ScreenParts.text(graphics, TextComponents.translation("wormhole.screen.targets").get(), LEFT, TOP + 3, ScreenParts.TEXT);

        // Text when there's nothing in the list
        int listCenter = LEFT + (RIGHT - LEFT) / 2;
        if(this.targetList.getTargetCount() == 0){
            ScreenParts.textCentered(graphics, TextComponents.translation("wormhole.portal.screen.no_targets").get(), listCenter, TOP + 56, ScreenParts.TEXT);
            ScreenParts.textCentered(graphics, TextComponents.translation("wormhole.portal.screen.no_targets.hint" + (this.deviceHand == null ? "" : ".device")).get(), listCenter, TOP + 69, ScreenParts.DIM);
        }else if(this.targetList.getEntries().isEmpty())
            ScreenParts.textCentered(graphics, TextComponents.translation("wormhole.screen.no_results").get(), listCenter, TOP + 62, ScreenParts.DIM);

        if(this.selected != null)
            this.renderSelected(graphics, this.selected);
    }

    @Override
    protected void renderTooltips(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, PortalGroup group){
        ScreenParts.tooltips(context, graphics, mouseX, mouseY, (x, y) -> super.renderTooltips(context, graphics, x, y, group));
    }

    private void renderDeviceHeader(GuiGraphicsHelper graphics){
        ItemStack device = this.getDevice();
        ScreenParts.sprite(graphics, "inset", SIDE, TOP, SIDE_WIDTH, SIDE_WIDTH);
        ScreenParts.sprite(graphics, "row", SIDE + 1, TOP + 1, SIDE_WIDTH - 2, 14);
        if(System.currentTimeMillis() - this.deviceNoticeTime < NOTICE_TIME)
            ScreenParts.text(graphics, TextComponents.translation("wormhole.screen.no_free_slots").get(), SIDE + 5, TOP + 4, ScreenParts.WARNING, SIDE_WIDTH - 10);
        else{
            ScreenParts.text(graphics, TextComponents.translation("wormhole.portal.screen.device").get(), SIDE + 5, TOP + 4, ScreenParts.TEXT);
            Component count = TextComponents.string(TargetDeviceItem.getTargets(device).size() + " / " + Math.max(0, TargetDeviceItem.getMaxTargetCount(device))).get();
            ScreenParts.textRight(graphics, count, SIDE + SIDE_WIDTH - 5, TOP + 4, ScreenParts.DIM);
        }
    }

    private void renderStatus(GuiGraphicsHelper graphics, PortalGroup group){
        boolean requirePower = WormholeConfig.requirePower.get();
        boolean isLow = this.isLowOnEnergy(group);
        String status = isLow ? "low_energy" : group.isActive() ? "open" : "closed";
        ScreenParts.lamp(graphics, isLow ? "red" : group.isActive() ? "green" : "off", SIDE, TOP + 98);
        ScreenParts.text(graphics, TextComponents.translation("wormhole.portal.screen.status." + status).get(), SIDE + 9, TOP + 97,
            isLow ? ScreenParts.WARNING : group.isActive() ? ScreenParts.GREEN : ScreenParts.DIM, SIDE_WIDTH - 9);
        if(!requirePower)
            return;

        ScreenParts.icon(graphics, "bolt", SIDE, TOP + 140, ScreenParts.GOLD);
        ScreenParts.text(graphics, Component.literal(EnergyFormat.formatEnergyPerTick(group.getIdleEnergyCost())), SIDE + 10, TOP + 140, ScreenParts.DIM, SIDE_WIDTH - 10);
    }

    /**
     * @return whether the portal can't open, or can't teleport anything whilst it is open
     */
    private boolean isLowOnEnergy(PortalGroup group){
        if(!WormholeConfig.requirePower.get())
            return false;
        int energy = group.getStoredEnergy();
        PortalTarget target = group.isActive() ? group.getActiveTarget() : null;
        return energy < group.getIdleEnergyCost() || target != null && energy < this.getTeleportCost(target);
    }

    private void renderSelected(GuiGraphicsHelper graphics, PortalTarget target){
        ScreenParts.icon(graphics, "pin", LEFT + 36, PANEL_TOP + 24, ScreenParts.DIM);
        ScreenParts.text(graphics, ScreenParts.location(target.x, target.y, target.z, target.yaw), LEFT + 47, PANEL_TOP + 24, ScreenParts.DIM, RIGHT - LEFT - 52);
        ScreenParts.dimension(graphics, target.dimension, LEFT + 5, PANEL_TOP + 37);
        boolean requirePower = WormholeConfig.requirePower.get();
        ScreenParts.text(graphics, target.getDimensionDisplayName(), LEFT + 16, PANEL_TOP + 37, ScreenParts.DIM, this.getDimensionWidth());
        if(requirePower){
            int cost = this.getTeleportCost(target);
            ScreenParts.icon(graphics, "ring", LEFT + 78, PANEL_TOP + 37, ScreenParts.LIGHT);
            ScreenParts.text(graphics, ScreenParts.energy(cost, 37), LEFT + 88, PANEL_TOP + 37, this.getCostColor(target, cost), 37);
        }
    }

    private int getDimensionWidth(){
        return WormholeConfig.requirePower.get() ? 59 : 108;
    }

    private int getCostColor(PortalTarget target, int cost){
        return cost > this.object.getStoredEnergy() || this.object.getTargetProblem(target) != null ? ScreenParts.WARNING : ScreenParts.DIM;
    }

    @Override
    protected void getTooltips(Consumer<Component> tooltips, PortalGroup group){
        super.getTooltips(tooltips, group);
        if(this.isSelectedVisible() && this.isMouseIn(LEFT + 5, PANEL_TOP + 35, 11 + this.getDimensionWidth(), 11)){
            Component dimension = this.selected.getDimensionDisplayName();
            if(ScreenParts.width(dimension) > this.getDimensionWidth())
                tooltips.accept(dimension);
        }
        if(!WormholeConfig.requirePower.get())
            return;
        if(this.isMouseIn(SIDE, TOP + 96, SIDE_WIDTH, 11) && this.isLowOnEnergy(group))
            tooltips.accept(TextComponents.translation("wormhole.portal.screen." + (group.isActive() ? "not_enough_energy_to_teleport" : "not_enough_energy")).get());
        else if(this.isMouseIn(SIDE, TOP + 138, SIDE_WIDTH, 11))
            tooltips.accept(TextComponents.translation("wormhole.portal.screen.idle_cost").get());
        else if(this.isSelectedVisible() && this.isMouseIn(LEFT + 76, PANEL_TOP + 35, 49, 11)){
            String cost = EnergyFormat.formatEnergyWithUnit(this.getTeleportCost(this.selected));
            tooltips.accept(TextComponents.translation("wormhole.portal.screen.teleport_cost", TextComponents.string(cost).color(ChatFormatting.GOLD).get()).get());
            TravelProblem problem = group.getTargetProblem(this.selected);
            if(problem != null)
                tooltips.accept(problem.getMessage());
        }
    }

    private boolean isMouseIn(int x, int y, int width, int height){
        return this.mouseX >= x && this.mouseX < x + width && this.mouseY >= y && this.mouseY < y + height;
    }

    /**
     * Pen behind the title.
     */
    private class RenameButton extends AbstractButtonWidget {

        public RenameButton(){
            super(0, 11, 11, 11, () -> PortalScreen.this.startRenaming = true);
        }

        public void setX(int x){
            this.x = x;
        }

        @Override
        protected boolean isClickable(){
            return super.isClickable() && !PortalScreen.this.renaming;
        }

        @Override
        public int width(){
            return PortalScreen.this.renaming ? 0 : super.width();
        }

        @Override
        public Component getNarrationMessage(){
            return TextComponents.translation("wormhole.screen.rename").get();
        }

        @Override
        public void render(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY){
            if(!PortalScreen.this.renaming)
                ScreenParts.icon(graphics, "pen", this.x + 2, this.y + 2, this.isFocused() ? ScreenParts.TEXT : ScreenParts.DIM);
            super.render(context, graphics, mouseX, mouseY);
        }

        @Override
        protected void getTooltips(Consumer<Component> tooltips){
            tooltips.accept(this.getNarrationMessage());
        }
    }

    private class PortalTargetList extends TargetListWidget {

        public PortalTargetList(){
            super(LEFT, TOP + 17, RIGHT - LEFT, 102, 20, true);
        }

        public int getTargetCount(){
            int count = 0;
            for(int i = 0; i < PortalScreen.this.object.getTotalTargetCapacity(); i++){
                if(PortalScreen.this.object.getTarget(i) != null)
                    count++;
            }
            return count;
        }

        @Override
        protected List<Entry> getEntries(){
            List<Entry> entries = new ArrayList<>();
            for(int i = 0; i < PortalScreen.this.object.getTotalTargetCapacity(); i++){
                PortalTarget target = PortalScreen.this.object.getTarget(i);
                if(target != null && target.name.toLowerCase(Locale.ROOT).contains(PortalScreen.this.search))
                    entries.add(new Entry(i, target));
            }
            return entries;
        }

        private boolean isOverOpenButton(int rowWidth, int mouseX, int mouseY){
            // The button is 21 pixels from the edge of the list
            int buttonX = rowWidth - 14;
            return mouseX >= buttonX && mouseX < buttonX + 13 && mouseY >= 3 && mouseY < 16;
        }

        @Override
        protected void renderRow(GuiGraphicsHelper graphics, Entry entry, int x, int y, int width, int height, boolean hovered, int mouseX, int mouseY){
            PortalTarget target = entry.target;
            boolean isSelected = target.id.equals(PortalScreen.this.selectedId);
            boolean isOpen = PortalScreen.this.isOpenTo(target);
            ScreenParts.sprite(graphics, isSelected ? "row_selected" : hovered ? "row_hovered" : "row", x, y, width, height);
            ScreenParts.icon(graphics, "grip", x + 3, y + 6, ScreenParts.FAINT);
            ScreenParts.swatch(graphics, x + 11, y + 3, 13, target.color, "");

            boolean requirePower = WormholeConfig.requirePower.get();
            int dimensionX = x + width - (requirePower ? 65 : 28);
            Component name = Component.literal(target.name);
            int nameWidth = dimensionX - x - 28 - (isOpen ? 13 : 4);
            ScreenParts.text(graphics, name, x + 28, y + 6, isOpen ? ScreenParts.LIGHT : ScreenParts.TEXT, nameWidth);
            if(isOpen)
                ScreenParts.lamp(graphics, "green", x + 28 + Math.min(nameWidth, ScreenParts.width(name)) + 4, y + 7);
            ScreenParts.dimension(graphics, target.dimension, dimensionX, y + 6);
            if(requirePower){
                int cost = PortalScreen.this.getTeleportCost(target);
                ScreenParts.textRight(graphics, ScreenParts.energy(cost, 37), x + width - 17, y + 6, PortalScreen.this.getCostColor(target, cost));
            }
            PartButton.draw(graphics, x + width - 14, y + 3, 13, 13, "go", null, isSelected ? "blue" : "steel",
                PortalScreen.this.getOpenProblem(target) == null, hovered && this.isOverOpenButton(width, mouseX - x, mouseY - y));
        }

        @Override
        protected boolean rowPressed(Entry entry, int rowX, int rowY, int rowWidth, int mouseX, int mouseY, boolean isDoubleClick){
            if(PortalScreen.this.deviceHand != null && Screen.hasShiftDown()){
                if(PortalScreen.this.hasDeviceSpaceLeft())
                    Wormhole.CHANNEL.sendToServer(new PortalCopyTargetPacket(PortalScreen.this.object, PortalScreen.this.deviceHand, entry.target.id, -1));
                else
                    PortalScreen.this.deviceNoticeTime = System.currentTimeMillis();
                AbstractButtonWidget.playClickSound();
                return false;
            }

            if(!entry.target.id.equals(PortalScreen.this.selectedId)){
                PortalScreen.this.sendName();
                PortalScreen.this.setSelected(entry.index, entry.target);
            }
            boolean isOverButton = this.isOverOpenButton(rowWidth, mouseX, mouseY);
            if((isOverButton || isDoubleClick) && PortalScreen.this.getOpenProblem(entry.target) == null){
                PortalScreen.this.openTarget(entry.target.id);
                AbstractButtonWidget.playClickSound();
            }
            return !isOverButton;
        }

        @Override
        protected void getRowTooltips(Consumer<Component> tooltips, Entry entry, int rowWidth, int mouseX, int mouseY){
            if(this.isOverOpenButton(rowWidth, mouseX, mouseY)){
                Component problem = PortalScreen.this.getOpenProblem(entry.target);
                tooltips.accept(problem == null ? TextComponents.translation("wormhole.portal.screen.open").get() : problem);
            }else if(PortalScreen.this.deviceHand != null)
                tooltips.accept(TextComponents.translation(PortalScreen.this.hasDeviceSpaceLeft() ? "wormhole.portal.screen.copy_to_device" : "wormhole.portal.screen.device_full").get());
        }

        @Override
        protected boolean canDrop(TargetListWidget source){
            return source == this || PortalScreen.this.object.hasTargetSpaceLeft();
        }

        @Override
        protected void drop(TargetListWidget source, Entry entry, int before){
            Wormhole.CHANNEL.sendToServer(source == this ?
                new PortalMoveTargetPacket(PortalScreen.this.object, entry.target.id, before) :
                new PortalAddTargetPacket(PortalScreen.this.object, PortalScreen.this.deviceHand, entry.target.id, before));
        }
    }

    private class DeviceTargetList extends TargetListWidget {

        public DeviceTargetList(){
            super(SIDE, TOP + 15, SIDE_WIDTH, SIDE_WIDTH - 15, 18, false);
        }

        @Override
        protected void renderInset(GuiGraphicsHelper graphics){
            // The screen draws the inset together with the header
        }

        @Override
        protected List<Entry> getEntries(){
            List<Entry> entries = new ArrayList<>();
            for(PortalTarget target : TargetDeviceItem.getTargets(PortalScreen.this.getDevice()))
                entries.add(new Entry(entries.size(), target));
            return entries;
        }

        @Override
        protected int getFreeRows(){
            ItemStack device = PortalScreen.this.getDevice();
            return Math.max(0, TargetDeviceItem.getMaxTargetCount(device) - TargetDeviceItem.getTargets(device).size());
        }

        @Override
        protected void renderRow(GuiGraphicsHelper graphics, Entry entry, int x, int y, int width, int height, boolean hovered, int mouseX, int mouseY){
            ScreenParts.sprite(graphics, hovered ? "row_hovered" : "row", x, y, width, height);
            ScreenParts.swatch(graphics, x + 3, y + 3, 11, entry.target.color, "");
            ScreenParts.text(graphics, Component.literal(entry.target.name), x + 16, y + 5, ScreenParts.TEXT, width - 19);
        }

        @Override
        protected boolean rowPressed(Entry entry, int rowX, int rowY, int rowWidth, int mouseX, int mouseY, boolean isDoubleClick){
            if(!Screen.hasShiftDown())
                return true;
            // Show where the target ends up
            PortalScreen.this.showTab(false);
            if(PortalScreen.this.object.hasTargetSpaceLeft())
                Wormhole.CHANNEL.sendToServer(new PortalAddTargetPacket(PortalScreen.this.object, PortalScreen.this.deviceHand, entry.target.id, -1));
            else
                PortalScreen.this.portalNoticeTime = System.currentTimeMillis();
            AbstractButtonWidget.playClickSound();
            return false;
        }

        @Override
        protected void getRowTooltips(Consumer<Component> tooltips, Entry entry, int rowWidth, int mouseX, int mouseY){
            PortalTarget target = entry.target;
            tooltips.accept(ScreenParts.location(target.x, target.y, target.z, target.yaw));
            tooltips.accept(target.getDimensionDisplayName());
            tooltips.accept(TextComponents.translation("wormhole.portal.screen.copy_to_portal").color(ChatFormatting.GRAY).get());
        }

        @Override
        protected boolean canDrop(TargetListWidget source){
            return source == this || PortalScreen.this.hasDeviceSpaceLeft();
        }

        @Override
        protected void drop(TargetListWidget source, Entry entry, int before){
            Wormhole.CHANNEL.sendToServer(source == this ?
                new TargetDeviceMovePacket(PortalScreen.this.deviceHand, entry.target.id, before) :
                new PortalCopyTargetPacket(PortalScreen.this.object, PortalScreen.this.deviceHand, entry.target.id, before));
        }
    }
}
