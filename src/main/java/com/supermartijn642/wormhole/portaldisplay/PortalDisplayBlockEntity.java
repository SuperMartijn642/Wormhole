package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portal.TravelProblem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Mirror;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextFormatting;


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
    /**
     * Sides on which this display is merged with its neighbor
     */
    private boolean joinedLeft, joinedRight, joinedUp, joinedDown;

    private int contentDelay, checkDelay = -1, searchDelay;
    /**
     * Whether this display still has to merge with its neighbors, for displays which weren't placed by a player
     */
    private boolean isNew = true;

    public PortalDisplayBlockEntity(){
        super(Wormhole.portal_display_tile);
    }

    public PortalDisplaySettings getSettings(){
        return this.settings;
    }

    public boolean isJoinedLeft(){
        return this.joinedLeft;
    }

    public boolean isJoinedRight(){
        return this.joinedRight;
    }

    public boolean isJoinedUp(){
        return this.joinedUp;
    }

    public boolean isJoinedDown(){
        return this.joinedDown;
    }

    /**
     * Sets on which sides the display is merged, {@link #onScreenChanged(PortalDisplaySettings)} sends the change to clients.
     */
    void setJoined(boolean left, boolean right, boolean up, boolean down){
        this.joinedLeft = left;
        this.joinedRight = right;
        this.joinedUp = up;
        this.joinedDown = down;
    }

    /**
     * @return the actual state of the display, which includes the merged sides
     */
    @Override
    public IBlockState getBlockState(){
        IBlockState state = super.getBlockState();
        return state.getBlock() instanceof PortalDisplayBlock ? state.getActualState(this.world, this.pos) : state;
    }

    /**
     * Changes the settings of the whole screen this display is part of.
     */
    public void setSettings(PortalDisplaySettings settings){
        DisplayScreen screen = DisplayScreen.find(this.world, this.pos);
        if(screen == null)
            return;
        for(BlockPos pos : screen.getPositions()){
            TileEntity entity = this.world.getTileEntity(pos);
            if(entity instanceof PortalDisplayBlockEntity && !((PortalDisplayBlockEntity)entity).settings.equals(settings)){
                PortalDisplayBlockEntity display = (PortalDisplayBlockEntity)entity;
                display.settings = settings;
                display.contentDelay = 0;
                display.dataChanged();
            }
        }
    }

    /**
     * Lets the screen this display is part of show the given portal.
     * @param portal position of any part of the portal
     */
    public void linkPortal(BlockPos portal){
        DisplayScreen screen = DisplayScreen.find(this.world, this.pos);
        if(screen == null)
            return;
        // A link isn't needed for the portal the screen shows by itself
        PortalGroupCapability portals = PortalGroupCapability.get(this.world);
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
    public AxisAlignedBB getRenderBoundingBox(){
        DisplayContent content = this.content;
        IBlockState state = this.getBlockState();
        if(content == null || !(state.getBlock() instanceof PortalDisplayBlock))
            return new AxisAlignedBB(this.pos);
        DisplayScreen screen = new DisplayScreen(this.pos, content.width(), content.height(), state.getValue(PortalDisplayBlock.ORIENTATION));
        return new AxisAlignedBB(screen.origin()).union(new AxisAlignedBB(screen.getPos(screen.width() - 1, screen.height() - 1)));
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
        return !this.joinedLeft && !this.joinedUp;
    }

    @Override
    public void update(){
        if(this.searchDelay > 0)
            this.searchDelay--;
        if(this.world.isRemote)
            return;

        if(this.isNew){
            this.isNew = false;
            DisplayScreen.merge(this.world, this.pos);
        }

        // Spread the work of different displays over multiple ticks, the position isn't known yet in the constructor
        if(this.checkDelay < 0)
            this.checkDelay = Math.floorMod(this.pos.hashCode(), CHECK_DELAY);
        if(this.checkDelay-- <= 0){
            this.checkDelay = CHECK_DELAY - 1;
            boolean isCorrect = DisplayScreen.isJoinedCorrectly(this.world, this.pos, this.getBlockState());
            if(!isCorrect || (this.isOrigin() && DisplayScreen.find(this.world, this.pos) == null))
                DisplayScreen.repair(this.world, this.pos);
        }

        if(this.isOrigin() && this.contentDelay-- <= 0){
            this.contentDelay = CONTENT_DELAY - 1;
            this.updateContent();
        }
    }

    private void updateContent(){
        DisplayScreen screen = DisplayScreen.find(this.world, this.pos);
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
        PortalGroupCapability portals = PortalGroupCapability.get(this.world);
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
        PortalGroupCapability portals = PortalGroupCapability.get(this.world);
        EnumFacing front = screen.orientation().front();
        for(BlockPos pos : screen.getPositions()){
            BlockPos behind = pos.offset(front.getOpposite());
            if(portals.getGroup(behind) != null)
                return behind;
        }
        for(BlockPos pos : screen.getPositions()){
            for(EnumFacing side : EnumFacing.values()){
                if(side.getAxis() != front.getAxis() && portals.getGroup(pos.offset(side)) != null)
                    return pos.offset(side);
            }
        }
        return null;
    }

    /**
     * @param location where the screen was clicked
     * @return the target at the given location, or {@code null} if there is none which can be clicked
     */
    public DisplayContent.Entry getEntryAt(DisplayScreen screen, Vec3d location){
        if(this.content == null || this.content.mode() != DisplayMode.TARGET_LIST || !this.settings.clickTargets)
            return null;
        int index = this.content.getListLayout().getEntryAt(screen.getPixel(location, true), screen.getPixel(location, false));
        return index < 0 ? null : this.content.entries().get(index);
    }

    /**
     * Opens the portal to a target the given player clicked.
     */
    public void openTarget(EntityPlayer player, DisplayContent.Entry entry){
        DisplayScreen screen = DisplayScreen.find(this.world, this.pos);
        PortalGroup group = screen == null ? null : this.findPortal(screen);
        this.contentDelay = 0;
        if(group == null)
            return;
        if(!group.isLoaded()){
            player.sendStatusMessage(TextComponents.translation("wormhole.portal_display.not_loaded").color(TextFormatting.RED).get(), true);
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
        DisplayScreen screen = DisplayScreen.find(this.world, this.pos);
        return screen == null ? null : this.findPortal(screen);
    }

    /**
     * @return whether the server has the portal of this screen loaded, which the client can't check itself, used by the settings screen
     */
    public boolean isPortalLoaded(){
        DisplayScreen screen = DisplayScreen.find(this.world, this.pos);
        if(screen == null)
            return true;
        TileEntity entity = this.world.getTileEntity(screen.origin());
        if(!(entity instanceof PortalDisplayBlockEntity))
            return true;
        DisplayContent content = ((PortalDisplayBlockEntity)entity).content;
        return content == null || content.state() != DisplayContent.State.NOT_LOADED;
    }

    @Override
    public void mirror(Mirror mirror){
        if(mirror == Mirror.NONE)
            return;
        boolean left = this.joinedLeft;
        this.joinedLeft = this.joinedRight;
        this.joinedRight = left;
    }

    @Override
    protected NBTTagCompound writeData(){
        NBTTagCompound tag = new NBTTagCompound();
        int joined = (this.joinedLeft ? 1 : 0) | (this.joinedRight ? 2 : 0) | (this.joinedUp ? 4 : 0) | (this.joinedDown ? 8 : 0);
        if(joined != 0)
            tag.setByte("joined", (byte)joined);
        if(!this.settings.equals(PortalDisplaySettings.DEFAULT))
            tag.setTag("settings", this.settings.write());
        if(this.content != null)
            tag.setTag("content", this.content.write());
        return tag;
    }

    @Override
    protected void readData(NBTTagCompound tag){
        this.isNew = false;
        int joined = tag.getByte("joined");
        boolean left = (joined & 1) != 0, right = (joined & 2) != 0, up = (joined & 4) != 0, down = (joined & 8) != 0;
        boolean joinsChanged = left != this.joinedLeft || right != this.joinedRight || up != this.joinedUp || down != this.joinedDown;
        this.setJoined(left, right, up, down);
        this.settings = tag.hasKey("settings") ? PortalDisplaySettings.read(tag.getCompoundTag("settings")) : PortalDisplaySettings.DEFAULT;
        this.content = tag.hasKey("content") ? DisplayContent.read(tag.getCompoundTag("content")) : null;
        this.touchedPortal = null;
        this.searchDelay = 0;
        // The model depends on the merged sides
        if(joinsChanged && this.world != null && this.world.isRemote)
            this.world.markBlockRangeForRenderUpdate(this.pos, this.pos);
    }
}
