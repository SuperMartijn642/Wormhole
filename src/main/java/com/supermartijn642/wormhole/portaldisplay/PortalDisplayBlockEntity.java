package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portal.TravelProblem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;


/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplayBlockEntity extends BaseBlockEntity implements TickableBlockEntity {

    private static final int CONTENT_DELAY = 10;
    private static final int CHECK_DELAY = 20;

    private PortalDisplaySettings settings = PortalDisplaySettings.DEFAULT;
    /**
     * What the screen shows, only the display in the top left corner has it
     */
    private DisplayContent content;
    /**
     * A part of the portal the screen touches
     */
    private BlockPos touchedPortal;

    private int contentDelay, checkDelay, searchDelay;
    /**
     * Whether this display still has to merge with its neighbors, for displays which weren't placed by a player
     */
    private boolean isNew = true;

    public PortalDisplayBlockEntity(BlockPos pos, BlockState state){
        super(Wormhole.portal_display_tile, pos, state);
        // Spread the work of different displays over multiple ticks
        this.checkDelay = Math.floorMod(pos.hashCode(), CHECK_DELAY);
    }

    public PortalDisplaySettings getSettings(){
        return this.settings;
    }

    /**
     * Changes the settings of the whole screen this display is part of.
     */
    public void setSettings(PortalDisplaySettings settings){
        DisplayScreen screen = DisplayScreen.find(this.level, this.worldPosition);
        if(screen == null)
            return;
        for(BlockPos pos : screen.getPositions()){
            if(this.level.getBlockEntity(pos) instanceof PortalDisplayBlockEntity entity && !entity.settings.equals(settings)){
                entity.settings = settings;
                entity.contentDelay = 0;
                entity.dataChanged();
            }
        }
    }

    /**
     * Lets the screen this display is part of show the given portal.
     * @param portal position of any part of the portal
     */
    public void linkPortal(BlockPos portal){
        DisplayScreen screen = DisplayScreen.find(this.level, this.worldPosition);
        if(screen == null)
            return;
        // A link isn't needed for the portal the screen shows by itself
        PortalGroupCapability portals = PortalGroupCapability.get(this.level);
        BlockPos touched = this.findTouchedPortal(screen);
        boolean isTouched = touched != null && portals.getGroup(touched) == portals.getGroup(portal);
        this.setSettings(this.settings.withLink(isTouched ? null : portal));
    }

    /**
     * @return what the screen shows, or {@code null} if that isn't known yet or this isn't the display in the top left corner
     */
    public DisplayContent getContent(){
        return this.content;
    }

    /**
     * The renderer of the display in the top left corner draws the whole screen, so it must be drawn whenever any part of the screen is in view.
     */
    @Override
    public AABB getRenderBoundingBox(){
        DisplayContent content = this.content;
        if(content == null)
            return new AABB(this.getBlockPos());
        DisplayScreen screen = new DisplayScreen(this.getBlockPos(), content.width(), content.height(), this.getBlockState().getValue(PortalDisplayBlock.ORIENTATION));
        return AABB.encapsulatingFullBlocks(screen.origin(), screen.getPos(screen.width() - 1, screen.height() - 1));
    }

    /**
     * Called when this display became part of a different screen.
     */
    void onScreenChanged(PortalDisplaySettings settings){
        this.settings = settings;
        this.isNew = false;
        this.content = null;
        this.touchedPortal = null;
        this.contentDelay = this.searchDelay = 0;
        this.dataChanged();
    }

    private boolean isOrigin(){
        BlockState state = this.getBlockState();
        return !state.getValue(PortalDisplayBlock.LEFT) && !state.getValue(PortalDisplayBlock.UP);
    }

    @Override
    public void update(){
        if(this.searchDelay > 0)
            this.searchDelay--;
        if(this.level.isClientSide())
            return;

        if(this.isNew){
            this.isNew = false;
            DisplayScreen.merge(this.level, this.worldPosition);
        }

        if(this.checkDelay-- <= 0){
            this.checkDelay = CHECK_DELAY - 1;
            boolean isCorrect = DisplayScreen.isJoinedCorrectly(this.level, this.worldPosition, this.getBlockState());
            if(!isCorrect || (this.isOrigin() && DisplayScreen.find(this.level, this.worldPosition) == null))
                DisplayScreen.repair(this.level, this.worldPosition);
        }

        if(this.isOrigin() && this.contentDelay-- <= 0){
            this.contentDelay = CONTENT_DELAY - 1;
            this.updateContent();
        }
    }

    private void updateContent(){
        DisplayScreen screen = DisplayScreen.find(this.level, this.worldPosition);
        if(screen == null)
            return;
        PortalGroup group = this.findPortal(screen);
        DisplayContent content = DisplayContent.create(screen.width(), screen.height(), this.settings.getMode(screen.width(), screen.height()), group);
        if(!content.equals(this.content)){
            this.content = content;
            this.dataChanged();
        }
    }

    /**
     * @return the portal which the given screen shows, or {@code null} if there is none
     */
    private PortalGroup findPortal(DisplayScreen screen){
        PortalGroupCapability portals = PortalGroupCapability.get(this.level);
        PortalGroup group = this.settings.link == null ? null : portals.getGroup(this.settings.link);
        if(group != null)
            return group;
        group = this.touchedPortal == null ? null : portals.getGroup(this.touchedPortal);
        if(group == null && this.searchDelay == 0){
            this.searchDelay = CHECK_DELAY;
            this.touchedPortal = this.findTouchedPortal(screen);
            group = this.touchedPortal == null ? null : portals.getGroup(this.touchedPortal);
        }
        return group;
    }

    /**
     * Finds a part of a portal behind the screen, or else at one of its edges.
     */
    private BlockPos findTouchedPortal(DisplayScreen screen){
        PortalGroupCapability portals = PortalGroupCapability.get(this.level);
        Direction front = screen.orientation().front();
        for(BlockPos pos : screen.getPositions()){
            BlockPos behind = pos.relative(front.getOpposite());
            if(portals.getGroup(behind) != null)
                return behind;
        }
        for(BlockPos pos : screen.getPositions()){
            for(Direction side : Direction.values()){
                if(side.getAxis() != front.getAxis() && portals.getGroup(pos.relative(side)) != null)
                    return pos.relative(side);
            }
        }
        return null;
    }

    /**
     * @param location where the screen was clicked
     * @return the target at the given location, or {@code null} if there is none which can be clicked
     */
    public DisplayContent.Entry getEntryAt(DisplayScreen screen, Vec3 location){
        if(this.content == null || this.content.mode() != DisplayMode.TARGET_LIST || !this.settings.clickTargets)
            return null;
        int index = this.content.getListLayout().getEntryAt(screen.getPixel(location, true), screen.getPixel(location, false));
        return index < 0 ? null : this.content.entries().get(index);
    }

    /**
     * Opens the portal to a target the given player clicked.
     */
    public void openTarget(Player player, DisplayContent.Entry entry){
        DisplayScreen screen = DisplayScreen.find(this.level, this.worldPosition);
        PortalGroup group = screen == null ? null : this.findPortal(screen);
        this.contentDelay = 0;
        if(group == null)
            return;
        if(!group.isLoaded()){
            player.displayClientMessage(TextComponents.translation("wormhole.portal_display.not_loaded").color(ChatFormatting.RED).get(), true);
            return;
        }
        // The target may have been changed since the content was updated
        PortalTarget target = group.getTarget(entry.index());
        if(target != null && target.name.equals(entry.name())){
            TravelProblem problem = group.getOpenProblem(target);
            if(problem == null){
                group.setActiveTarget(entry.index());
                group.activate();
            }else
                group.sendProblem(player, problem);
        }
    }

    /**
     * @return the portal the client knows this screen shows, used by the settings screen
     */
    public PortalGroup getPortal(){
        DisplayScreen screen = DisplayScreen.find(this.level, this.worldPosition);
        return screen == null ? null : this.findPortal(screen);
    }

    /**
     * @return whether the server has the portal of this screen loaded, which the client can't check itself, used by the settings screen
     */
    public boolean isPortalLoaded(){
        DisplayScreen screen = DisplayScreen.find(this.level, this.worldPosition);
        return screen == null || !(this.level.getBlockEntity(screen.origin()) instanceof PortalDisplayBlockEntity entity)
            || entity.content == null || entity.content.state() != DisplayContent.State.NOT_LOADED;
    }

    @Override
    protected void writeData(ValueOutput output){
        if(!this.settings.equals(PortalDisplaySettings.DEFAULT))
            output.store("settings", CompoundTag.CODEC, this.settings.write());
        if(this.content != null)
            output.store("content", CompoundTag.CODEC, this.content.write());
    }

    @Override
    protected void readData(ValueInput input){
        this.isNew = false;
        this.settings = input.read("settings", CompoundTag.CODEC).map(PortalDisplaySettings::read).orElse(PortalDisplaySettings.DEFAULT);
        this.content = input.read("content", CompoundTag.CODEC).map(DisplayContent::read).orElse(null);
        this.touchedPortal = null;
        this.searchDelay = 0;
    }
}
