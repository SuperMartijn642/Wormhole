package com.supermartijn642.wormhole.portaldisplay;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.gui.CursorType;
import com.supermartijn642.core.gui.widget.ObjectBaseWidget;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.screen.OptionListWidget;
import com.supermartijn642.wormhole.screen.PendingChange;
import com.supermartijn642.wormhole.screen.ScreenParts;
import com.supermartijn642.wormhole.screen.SettingsWidget;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;

/**
 * Settings of a screen of merged portal displays.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplayScreen extends ObjectBaseWidget<PortalDisplayBlockEntity> {

    private static final int WIDTH = 190, HEIGHT = 162;
    private static final int LEFT = 11, INNER_WIDTH = WIDTH - 2 * LEFT;
    private static final int LIST_Y = 40, LIST_HEIGHT = 62;
    private static final int SETTINGS_Y = 105;
    private static final int PLATE_Y = 132;

    private final BlockPos pos;
    private final PendingChange<PortalDisplaySettings> changedSettings = new PendingChange<>();

    /**
     * @param pos position of any display in the screen
     */
    public PortalDisplayScreen(BlockPos pos){
        super(0, 0, WIDTH, HEIGHT, true);
        this.pos = pos;
    }

    @Override
    protected PortalDisplayBlockEntity getObject(PortalDisplayBlockEntity oldObject){
        TileEntity entity = ClientUtils.getWorld().getBlockEntity(this.pos);
        return entity instanceof PortalDisplayBlockEntity ? (PortalDisplayBlockEntity)entity : null;
    }

    @Override
    protected boolean validateObject(PortalDisplayBlockEntity entity){
        return entity != null && !entity.isRemoved();
    }

    @Override
    public CursorType curser(int mouseX, int mouseY){
        // The original doesn't check whether the display still exists
        return this.validateObjectOrClose() ? super.curser(mouseX, mouseY) : null;
    }

    @Override
    protected ITextComponent getNarrationMessage(PortalDisplayBlockEntity entity){
        return TextComponents.block(Wormhole.portal_display).get();
    }

    @Override
    protected void addWidgets(PortalDisplayBlockEntity entity){
        this.addWidget(new OptionListWidget<>(LEFT, LIST_Y, INNER_WIDTH, LIST_HEIGHT, translate("mode"), DisplayMode.values(),
            mode -> translate("mode." + mode.getSerializedName()), mode -> translate("mode." + mode.getSerializedName() + ".info"),
            this::getMode, mode -> this.changeSettings(this.getSettings().withMode(mode))));
        SettingsWidget settings = this.addWidget(new SettingsWidget(LEFT, SETTINGS_Y, INNER_WIDTH, 22, translate("settings")));
        settings.addSwitch(translate("click_targets"),
            () -> this.getSettings().clickTargets, value -> this.changeSettings(this.getSettings().withClickTargets(value))
        ).tooltip("wormhole.portal_display.screen.click_targets.info");
    }

    private static ITextComponent translate(String key){
        return TextComponents.translation("wormhole.portal_display.screen." + key).get();
    }

    /**
     * @return the settings of the screen, including changes the server hasn't answered yet
     */
    private PortalDisplaySettings getSettings(){
        return this.changedSettings.get(this.object.getSettings());
    }

    private DisplayMode getMode(){
        DisplayScreen screen = DisplayScreen.find(ClientUtils.getWorld(), this.pos);
        return screen == null ? this.getSettings().getMode(1, 1) : this.getSettings().getMode(screen.width(), screen.height());
    }

    private void changeSettings(PortalDisplaySettings settings){
        if(settings.equals(this.getSettings()))
            return;
        this.changedSettings.set(settings);
        Wormhole.CHANNEL.sendToServer(new PortalDisplaySettingsPacket(this.pos, settings));
    }

    @Override
    protected void renderBackground(MatrixStack poseStack, int mouseX, int mouseY, PortalDisplayBlockEntity entity){
        PortalGroup group = entity.getPortal();
        boolean isLoaded = entity.isPortalLoaded(), isActive = group != null && isLoaded && group.isActive();
        ScreenParts.window(poseStack, 0, 0, WIDTH, HEIGHT, isActive);
        ScreenParts.title(poseStack, 0, 0, WIDTH, this.getNarrationMessage(entity), WIDTH - 50);
        ScreenParts.text(poseStack, translate("mode"), LEFT + 1, 29, ScreenParts.LIGHT);

        // The portal this screen shows
        ScreenParts.sprite(poseStack, "plate", LEFT, PLATE_Y, INNER_WIDTH, 19);
        if(group == null)
            ScreenParts.text(poseStack, translate("no_portal"), LEFT + 6, PLATE_Y + 6, ScreenParts.WARNING, INNER_WIDTH - 12);
        else{
            ITextComponent name = isLoaded ? group.getDisplayName() : TextComponents.translation("wormhole.portal_display.screen.not_loaded", group.getDisplayName()).get();
            ScreenParts.lamp(poseStack, isActive ? "green" : "off", LEFT + 6, PLATE_Y + 7);
            ScreenParts.text(poseStack, name, LEFT + 15, PLATE_Y + 6, ScreenParts.DIM, INNER_WIDTH - 21);
        }
        super.renderBackground(poseStack, mouseX, mouseY, entity);
    }

    @Override
    protected void renderTooltips(MatrixStack poseStack, int mouseX, int mouseY, PortalDisplayBlockEntity entity){
        ScreenParts.tooltips(poseStack, mouseX, mouseY, (x, y) -> super.renderTooltips(poseStack, x, y, entity));
    }
}
