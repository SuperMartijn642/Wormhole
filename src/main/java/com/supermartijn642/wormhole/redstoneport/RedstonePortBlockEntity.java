package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class RedstonePortBlockEntity extends PortalGroupBlockEntity {

    /**
     * Number of ticks a pulse stays on and the least number of ticks between two pulses
     */
    private static final int PULSE_TICKS = 4;
    /**
     * Most trips that still have to get their pulse
     */
    private static final int MAX_PENDING_PULSES = 16;
    /**
     * Least number of ticks between two changes to the portal, so a redstone loop can't open and close it every tick
     */
    private static final int INPUT_DELAY = 2;

    private RedstonePortSettings settings = RedstonePortSettings.DEFAULT;
    private int receivedSignal;
    private int givenSignal;

    /**
     * What happened to the received signal since it was last handled
     */
    private boolean turnedOn, powerChanged, strengthChanged;
    private int inputDelay;
    private int pendingPulses;
    /**
     * Counts down from twice {@link #PULSE_TICKS}, the signal is on during the first half
     */
    private int pulseTicks;
    private boolean checkedAfterLoad;

    public RedstonePortBlockEntity(){
        super(Wormhole.redstone_port_tile);
    }

    public RedstonePortSettings getSettings(){
        return this.settings;
    }

    public void setSettings(RedstonePortSettings settings){
        if(settings.equals(this.settings))
            return;
        RedstonePortSettings oldSettings = this.settings;
        int oldEmittedSignal = this.getEmittedSignal();
        this.settings = settings;
        if(settings.input != oldSettings.input)
            this.handleCurrentSignal();
        if(settings.output != oldSettings.output)
            this.pendingPulses = this.pulseTicks = 0;
        this.updateGivenSignal();
        if(this.getEmittedSignal() != oldEmittedSignal)
            this.world.notifyNeighborsOfStateChange(this.pos, Wormhole.redstone_port, false);
        this.dataChanged();
    }

    /**
     * @return the strength of the redstone signal this port receives
     */
    public int getReceivedSignal(){
        return this.receivedSignal;
    }

    /**
     * @return the strength of the redstone signal this port gives to comparators
     */
    public int getGivenSignal(){
        return this.givenSignal;
    }

    /**
     * @return the strength of the redstone signal this port gives to all blocks around it
     */
    public int getEmittedSignal(){
        // Redstone dust which brings a signal to the port would otherwise bring the port's own signal back
        return this.settings.isOutputForComparators() ? 0 : this.givenSignal;
    }

    @Override
    public void update(){
        super.update();
        if(this.world.isRemote)
            return;

        // The portal may have changed while this block wasn't loaded
        if(!this.checkedAfterLoad){
            PortalGroup group = this.getGroup();
            if(group == null || group.isLoaded()){
                this.checkedAfterLoad = true;
                this.updateReceivedSignal();
                this.updateGivenSignal();
            }
        }

        if(this.pulseTicks > 0 && --this.pulseTicks == PULSE_TICKS)
            this.updateGivenSignal();
        if(this.pulseTicks == 0 && this.pendingPulses > 0){
            this.pendingPulses--;
            this.pulseTicks = 2 * PULSE_TICKS;
            this.updateGivenSignal();
        }

        if(this.inputDelay > 0)
            this.inputDelay--;
        else if(this.turnedOn || this.powerChanged || this.strengthChanged)
            this.handleReceivedSignal();
    }

    /**
     * Checks which signal the neighboring blocks give, the portal reacts to it in the next tick.
     */
    public void updateReceivedSignal(){
        int signal = 0;
        for(EnumFacing direction : EnumFacing.values()){
            BlockPos neighbor = this.pos.offset(direction);
            // Ports next to each other shouldn't influence each other
            if(!(this.world.getBlockState(neighbor).getBlock() instanceof RedstonePortBlock))
                signal = Math.max(signal, this.world.getRedstonePower(neighbor, direction));
        }
        if(signal == this.receivedSignal)
            return;

        this.strengthChanged = true;
        if((signal > 0) != (this.receivedSignal > 0)){
            this.powerChanged = true;
            this.turnedOn |= signal > 0;
        }
        this.receivedSignal = signal;
        this.updateBlockState();
        this.dataChanged();
    }

    /**
     * Applies the present signal to the portal, for inputs which don't wait for a pulse.
     */
    public void handleCurrentSignal(){
        this.turnedOn = false;
        this.powerChanged = this.strengthChanged = true;
        this.markDirty();
    }

    private void handleReceivedSignal(){
        boolean turnedOn = this.turnedOn, powerChanged = this.powerChanged, strengthChanged = this.strengthChanged;
        this.turnedOn = this.powerChanged = this.strengthChanged = false;
        this.markDirty();
        PortalGroup group = this.getGroup();
        if(group == null || this.settings.input == RedstoneInput.NOTHING)
            return;

        this.inputDelay = INPUT_DELAY;
        boolean isPowered = this.receivedSignal > 0;
        switch(this.settings.input){
            case OPEN_WHILE_POWERED:
            case CLOSED_WHILE_POWERED:
                if(powerChanged){
                    if(isPowered == (this.settings.input == RedstoneInput.OPEN_WHILE_POWERED))
                        group.activateOnceCharged();
                    else
                        group.deactivate();
                }
                break;
            case TOGGLE:
                if(turnedOn){
                    if(group.isActive() || group.isWaitingForEnergy())
                        group.deactivate();
                    else
                        group.activateOnceCharged();
                }
                break;
            case OPEN_TARGET:
                int index = group.getTargetIndex(this.settings.target);
                if(turnedOn && index >= 0){
                    group.setActiveTarget(index);
                    group.activateOnceCharged();
                }
                break;
            case NEXT_TARGET:
                if(turnedOn)
                    group.selectNextTarget();
                break;
            case STRENGTH:
                if(strengthChanged){
                    if(isPowered && group.getTarget(this.receivedSignal - 1) != null){
                        group.setActiveTarget(this.receivedSignal - 1);
                        group.activateOnceCharged();
                    }else
                        group.deactivate();
                }
                break;
        }
    }

    /**
     * Called when something traveled through the portal.
     */
    public void onTrip(){
        if(this.settings.output == RedstoneOutput.TRIP)
            this.pendingPulses = Math.min(this.pendingPulses + 1, MAX_PENDING_PULSES);
    }

    /**
     * Updates the signal this port gives to match the state of the portal.
     */
    public void updateGivenSignal(){
        PortalGroup group = this.getGroup();
        int signal = group == null ? 0 : this.getSignalFor(group);
        if(signal == this.givenSignal)
            return;

        this.givenSignal = signal;
        this.markDirty();
        this.updateBlockState();
        this.world.notifyNeighborsOfStateChange(this.pos, Wormhole.redstone_port, false);
        this.world.updateComparatorOutputLevel(this.pos, Wormhole.redstone_port);
    }

    private int getSignalFor(PortalGroup group){
        switch(this.settings.output){
            case OPEN:
                return group.isActive() ? 15 : 0;
            case TRIP:
                return this.pulseTicks > PULSE_TICKS ? 15 : 0;
            case ENERGY:
                return group.getEnergyLevel();
            case TARGET:
                return group.getActiveTarget() == null ? 0 : Math.min(group.getActiveTargetIndex() + 1, 15);
            default:
                return 0;
        }
    }

    private void updateBlockState(){
        // The block may already be gone when its portal gets removed
        IBlockState state = this.world.getBlockState(this.pos);
        boolean on = this.receivedSignal > 0 || this.givenSignal > 0;
        if(state.getBlock() instanceof RedstonePortBlock && state.getValue(RedstonePortBlock.ON_PROPERTY) != on)
            this.world.setBlockState(this.pos, state.withProperty(RedstonePortBlock.ON_PROPERTY, on), 2);
    }

    @Override
    protected NBTTagCompound writeData(){
        NBTTagCompound tag = super.writeData();
        tag.merge(this.writeItemStackData());
        tag.setInteger("receivedSignal", this.receivedSignal);
        tag.setInteger("givenSignal", this.givenSignal);
        tag.setBoolean("turnedOn", this.turnedOn);
        tag.setBoolean("powerChanged", this.powerChanged);
        tag.setBoolean("strengthChanged", this.strengthChanged);
        return tag;
    }

    @Override
    protected NBTTagCompound writeItemStackData(){
        NBTTagCompound tag = new NBTTagCompound();
        if(!this.settings.equals(RedstonePortSettings.DEFAULT))
            tag.setTag("settings", this.settings.write());
        return tag;
    }

    @Override
    protected void readData(NBTTagCompound tag){
        super.readData(tag);
        this.settings = tag.hasKey("settings") ? RedstonePortSettings.read(tag.getCompoundTag("settings")) : RedstonePortSettings.DEFAULT;
        this.receivedSignal = tag.getInteger("receivedSignal");
        this.givenSignal = tag.getInteger("givenSignal");
        this.turnedOn = tag.getBoolean("turnedOn");
        this.powerChanged = tag.getBoolean("powerChanged");
        this.strengthChanged = tag.getBoolean("strengthChanged");
    }
}
