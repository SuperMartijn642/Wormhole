package com.supermartijn642.wormhole.redstoneport;

import com.mojang.blaze3d.platform.cursor.CursorType;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.GuiGraphicsHelper;
import com.supermartijn642.core.gui.widget.ObjectBaseWidget;
import com.supermartijn642.core.gui.widget.WidgetRenderContext;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.screen.OptionListWidget;
import com.supermartijn642.wormhole.screen.PendingChange;
import com.supermartijn642.wormhole.screen.ScreenParts;
import com.supermartijn642.wormhole.screen.TargetDropdown;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class RedstonePortScreen extends ObjectBaseWidget<RedstonePortBlockEntity> {

    private static final int WIDTH = 312, HEIGHT = 180;
    private static final int INPUT_X = 11, INPUT_WIDTH = 154;
    private static final int OUTPUT_X = 171, OUTPUT_WIDTH = 130;
    private static final int LIST_Y = 40, LIST_HEIGHT = 107;
    private static final int PLATE_Y = 151;

    private final BlockPos pos;
    private final PendingChange<RedstonePortSettings> changedSettings = new PendingChange<>();
    private TargetDropdown targetDropdown;

    public RedstonePortScreen(BlockPos pos){
        super(0, 0, WIDTH, HEIGHT, true);
        this.pos = pos;
    }

    @Override
    protected RedstonePortBlockEntity getObject(RedstonePortBlockEntity oldObject){
        return ClientUtils.getWorld().getBlockEntity(this.pos) instanceof RedstonePortBlockEntity entity ? entity : null;
    }

    @Override
    protected boolean validateObject(RedstonePortBlockEntity entity){
        return entity != null && !entity.isRemoved();
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        // The original doesn't check whether the redstone port still exists
        return this.validateObjectOrClose() ? super.curser(mouseX, mouseY) : null;
    }

    @Override
    protected Component getNarrationMessage(RedstonePortBlockEntity entity){
        return TextComponents.block(Wormhole.redstone_port).get();
    }

    @Override
    protected void addWidgets(RedstonePortBlockEntity entity){
        // The dropdown goes first, so its options are in front of the other widgets
        this.targetDropdown = this.addWidget(new TargetDropdown(71, PLATE_Y + 2, 180, 15, this::getTargets,
            () -> this.getSettings().target, target -> this.changeSettings(this.getSettings().withTarget(target))));
        this.targetDropdown.visibleWhen(this::isTargetVisible);
        this.addWidget(new OptionListWidget<>(INPUT_X, LIST_Y, INPUT_WIDTH, LIST_HEIGHT, translate("input"), RedstoneInput.values(),
            option -> optionName("input", option), option -> option == RedstoneInput.NOTHING ? null : optionInfo("input", option),
            () -> this.getSettings().input, option -> this.changeSettings(this.getSettings().withInput(option))));
        this.addWidget(new OptionListWidget<>(OUTPUT_X, LIST_Y, OUTPUT_WIDTH, LIST_HEIGHT, translate("output"), RedstoneOutput.values(),
            option -> optionName("output", option), this::getOutputInfo,
            () -> this.getSettings().output, option -> this.changeSettings(this.getSettings().withOutput(option))));
    }

    private static Component translate(String key, Object... arguments){
        return TextComponents.translation("wormhole.redstone_port.screen." + key, arguments).get();
    }

    private static Component optionName(String list, StringRepresentable option){
        return translate(list + "." + option.getSerializedName());
    }

    private static Component optionInfo(String list, StringRepresentable option){
        return translate(list + "." + option.getSerializedName() + ".info");
    }

    private Component getOutputInfo(RedstoneOutput output){
        if(output == RedstoneOutput.NOTHING)
            return null;
        Component info = optionInfo("output", output);
        return this.getSettings().input == RedstoneInput.NOTHING ? info : info.copy().append("\n").append(translate("output.comparator.info"));
    }

    /**
     * @return the settings of the port, including changes the server hasn't answered yet
     */
    private RedstonePortSettings getSettings(){
        return this.changedSettings.get(this.object.getSettings());
    }

    private void changeSettings(RedstonePortSettings settings){
        if(settings.equals(this.getSettings()))
            return;
        this.changedSettings.set(settings);
        Wormhole.CHANNEL.sendToServer(new RedstonePortSettingsPacket(this.pos, settings));
    }

    private boolean isTargetVisible(){
        return this.object.hasGroup() && this.getSettings().input == RedstoneInput.OPEN_TARGET;
    }

    private List<PortalTarget> getTargets(){
        PortalGroup group = this.object.getGroup();
        List<PortalTarget> targets = new ArrayList<>();
        for(int i = 0; group != null && i < group.getTotalTargetCapacity(); i++){
            PortalTarget target = group.getTarget(i);
            if(target != null)
                targets.add(target);
        }
        return targets;
    }

    @Override
    protected void renderBackground(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, RedstonePortBlockEntity entity){
        // The lists keep their focus as long as the mouse is over them, also when the options of the dropdown are in front of them
        if(this.targetDropdown.covers(mouseX, mouseY) && this.focusedWidget != null && this.focusedWidget != this.targetDropdown){
            this.focusedWidget.setFocused(false);
            this.focusedWidget = null;
        }
        PortalGroup group = entity.getGroup();
        int signal = entity.getReceivedSignal();
        ScreenParts.window(graphics, 0, 0, WIDTH, HEIGHT, group != null && group.isActive());

        // Title bar
        Component signalText = translate("signal", signal);
        int signalX = WIDTH - 16 - ScreenParts.width(signalText);
        int signalColor = signal > 0 ? ScreenParts.WARNING : ScreenParts.DIM;
        ScreenParts.title(graphics, 0, 0, WIDTH, this.getNarrationMessage(entity), signalX - 34);
        ScreenParts.icon(graphics, "redstone", signalX - 12, 13, signalColor);
        ScreenParts.text(graphics, signalText, signalX, 13, signalColor);

        ScreenParts.text(graphics, translate("input"), INPUT_X + 1, 29, ScreenParts.LIGHT);
        ScreenParts.text(graphics, translate("output"), OUTPUT_X + 1, 29, ScreenParts.LIGHT);
        if(this.getSettings().isOutputForComparators())
            ScreenParts.textRight(graphics, translate("output.comparator"), OUTPUT_X + OUTPUT_WIDTH - 1, 29, ScreenParts.DIM);

        // Target, or the portal this port belongs to
        ScreenParts.sprite(graphics, "plate", INPUT_X, PLATE_Y, WIDTH - 22, 19);
        if(group == null)
            ScreenParts.text(graphics, translate("no_portal"), INPUT_X + 6, PLATE_Y + 6, ScreenParts.WARNING, WIDTH - 34);
        else if(this.isTargetVisible()){
            ScreenParts.text(graphics, translate("target"), INPUT_X + 6, PLATE_Y + 6, ScreenParts.TEXT, 34);
            PortalTarget target = group.getTarget(group.getTargetIndex(this.getSettings().target));
            if(target != null)
                ScreenParts.swatch(graphics, 54, PLATE_Y + 2, 14, target.color, "");
        }else{
            ScreenParts.lamp(graphics, group.isActive() ? "green" : "off", INPUT_X + 6, PLATE_Y + 7);
            ScreenParts.text(graphics, group.getDisplayName(), INPUT_X + 15, PLATE_Y + 6, ScreenParts.DIM, WIDTH - 43);
        }
        super.renderBackground(context, graphics, mouseX, mouseY, entity);
    }

    @Override
    protected void renderTooltips(WidgetRenderContext context, GuiGraphicsHelper graphics, int mouseX, int mouseY, RedstonePortBlockEntity entity){
        ScreenParts.tooltips(context, graphics, mouseX, mouseY, (x, y) -> super.renderTooltips(context, graphics, x, y, entity));
    }
}
