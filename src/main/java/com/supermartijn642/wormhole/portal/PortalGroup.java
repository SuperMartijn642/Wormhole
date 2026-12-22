package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.*;
import com.supermartijn642.wormhole.redstoneport.RedstonePortBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;

import java.util.*;

/**
 * Created 7/24/2020 by SuperMartijn642
 */
public class PortalGroup {

    /**
     * Version of the saved data, portals saved before 1.2.0 don't have a version
     */
    private static final int DATA_VERSION = 1;

    public final PortalShape shape;
    public final World level;
    public boolean canTick = false;

    private int activeTarget = 0;
    /**
     * Id of the active target, {@code null} if there is none or if it is not known yet
     */
    private UUID activeTargetId;
    private boolean activated;
    /**
     * Whether this portal was made before the dimensional core existed, such portals keep working without one
     */
    private final boolean withoutCore;
    private PortalSettings settings = PortalSettings.DEFAULT;
    /**
     * Whether the portal closed because it ran out of energy and opens again once it has enough
     */
    private boolean waitingForEnergy;
    /**
     * Number of ticks since the portal was opened or last used
     */
    private int unusedTicks;
    /**
     * The stored energy the clients know about, {@code -1} if it was never sent
     */
    private int syncedEnergy = -1;
    private int energySyncDelay;
    /**
     * The energy level comparators know about, {@code -1} if they weren't updated yet
     */
    private int comparatorLevel = -1;
    /**
     * Entities at least this wide and high did not fit at the active target, valid until the game time in {@link #blockedUntil}
     */
    private float blockedWidth, blockedHeight;
    private long blockedUntil;
    /**
     * Game time at which players were last told why they can't travel
     */
    private final Map<EntityPlayer,Long> problemMessages = new WeakHashMap<>();

    public PortalGroup(World level, PortalShape shape){
        this.level = level;
        this.shape = shape;
        this.withoutCore = false;
    }

    public PortalGroup(World level, NBTTagCompound tag){
        this.level = level;
        this.shape = PortalShape.read(tag.getCompoundTag("shape"));
        this.withoutCore = tag.getInteger("version") < 1 || tag.getBoolean("withoutCore");
        this.readState(tag);
    }

    public void tick(){
        if(!this.canTick)
            return;
        this.canTick = false;

        if(this.activated){
            // Reading the energy would load the chunks of the portal
            if(WormholeConfig.requirePower.get() && this.isLoaded()){
                if(this.getStoredEnergy() < this.getIdleEnergyCost())
                    this.close(this.settings.reopenWhenCharged);
                else
                    this.drainEnergy(this.getIdleEnergyCost());
            }
            int closeDelay = this.settings.closeDelay.getTicks();
            if(this.activated && closeDelay > 0 && ++this.unusedTicks >= closeDelay)
                this.deactivate();
        }else if(this.waitingForEnergy && this.level.getTotalWorldTime() % 10 == 0 && this.isLoaded()){
            if(this.getActiveTarget() == null)
                this.deactivate();
            else if(!WormholeConfig.requirePower.get() || this.getStoredEnergy() >= this.getReopenEnergy())
                this.activate();
        }

        // Send the energy at most once every second
        if(this.energySyncDelay > 0)
            this.energySyncDelay--;
        else if(this.isLoaded() && this.getStoredEnergy() != this.syncedEnergy)
            this.updateState();
    }

    /**
     * @return whether everything which holds data of this portal is loaded
     */
    public boolean isLoaded(){
        return this.level.isBlockLoaded(this.shape.area.get(0)) && this.areLoaded(this.shape.stabilizers)
            && this.areLoaded(this.shape.energyCells) && this.areLoaded(this.shape.targetCells);
    }

    private boolean areLoaded(List<BlockPos> positions){
        for(BlockPos pos : positions){
            if(!this.level.isBlockLoaded(pos))
                return false;
        }
        return true;
    }

    /**
     * @return the energy needed to open again after running out: a single trip and 10 seconds of staying open
     */
    private int getReopenEnergy(){
        return (int)Math.min(this.getEnergyCapacity(), (long)this.getTeleportEnergyCost() + 10 * 20L * this.getIdleEnergyCost());
    }

    public PortalSettings getSettings(){
        return this.settings;
    }

    public void setSettings(PortalSettings settings){
        for(BlockPos pos : this.shape.stabilizers){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof StabilizerBlockEntity)
                ((StabilizerBlockEntity)entity).setSettings(settings);
        }
        if(settings.equals(this.settings))
            return;

        this.settings = settings;
        this.unusedTicks = 0;
        if(!settings.reopenWhenCharged)
            this.waitingForEnergy = false;
        if(this.activated)
            this.shape.updatePortals(this.level, settings.surface, settings.light);
        this.updateState();
    }

    /**
     * @return the custom name of this portal, or a name with its position
     */
    public ITextComponent getDisplayName(){
        return this.settings.name.isEmpty() ? this.getDefaultName() : TextComponents.string(this.settings.name).get();
    }

    /**
     * @return the name of this portal when it has no custom name
     */
    public ITextComponent getDefaultName(){
        BlockPos center = this.getCenterPos();
        return TextComponents.translation("wormhole.portal.name", center.getX(), center.getZ()).get();
    }

    public void setTarget(int index, PortalTarget target){
        PortalTarget oldTarget = this.getTarget(index);
        boolean isActiveTarget = index == this.getActiveTargetIndex();

        int total = 0;
        for(BlockPos pos : this.shape.targetCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof ITargetCellEntity){
                int capacity = ((ITargetCellEntity)entity).getTargetCapacity();
                if(total + capacity > index){
                    ((ITargetCellEntity)entity).setTarget(index - total, target);
                    break;
                }
                total += capacity;
            }
        }

        if(!isActiveTarget)
            return;
        UUID id = target == null ? null : target.id;
        if(index != this.activeTarget || !Objects.equals(id, this.activeTargetId)){
            this.activeTarget = index;
            this.activeTargetId = id;
            this.blockedUntil = 0;
            this.updateState();
        }
        if(target == null)
            this.deactivate();
        else if(this.activated && (oldTarget == null || oldTarget.color != target.color))
            this.createPortals(target);
    }

    public void clearTarget(int index){
        this.setTarget(index, null);
    }

    /**
     * Moves the target in the given slot, the targets in between shift one slot.
     * @param before the target ends up in front of the slot which has this index now
     */
    public void moveTarget(int index, int before){
        int capacity = this.getTotalTargetCapacity();
        if(index < 0 || index >= capacity || before < 0 || before > capacity)
            return;
        int newIndex = before > index ? before - 1 : before;
        if(newIndex == index || this.getTarget(index) == null)
            return;

        int activeIndex = this.getActiveTargetIndex();
        List<PortalTarget> targets = new ArrayList<>(capacity);
        for(int i = 0; i < capacity; i++)
            targets.add(this.getTarget(i));
        targets.add(newIndex, targets.remove(index));

        int total = 0;
        for(BlockPos pos : this.shape.targetCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof ITargetCellEntity){
                int cellCapacity = ((ITargetCellEntity)entity).getTargetCapacity();
                for(int i = 0; i < cellCapacity; i++){
                    if(((ITargetCellEntity)entity).getTarget(i) != targets.get(total + i))
                        ((ITargetCellEntity)entity).setTarget(i, targets.get(total + i));
                }
                total += cellCapacity;
            }
        }

        // Keep the same target active
        int newActiveIndex = activeIndex == index ? newIndex : activeIndex > index && activeIndex <= newIndex ? activeIndex - 1 : activeIndex < index && activeIndex >= newIndex ? activeIndex + 1 : activeIndex;
        if(newActiveIndex != this.activeTarget){
            this.activeTarget = newActiveIndex;
            this.updateState();
        }
    }

    public void setActiveTarget(int index){
        if(index >= 0 && index != this.getActiveTargetIndex()){
            PortalTarget target = this.getTarget(index);
            this.activeTarget = index;
            this.activeTargetId = target == null ? null : target.id;
            this.blockedUntil = 0;
            this.unusedTicks = 0;
            // Without enough energy the next tick closes the portal, so it can still open again once charged
            if(target == null || (this.activated && this.getTargetProblem(target) != null))
                this.deactivate();
            else if(this.activated)
                this.createPortals(target);
            this.updateState();
        }
    }

    /**
     * Switches to the next target the portal can open to with enough energy, does nothing if there is no other such target.
     */
    public void selectNextTarget(){
        int active = this.getActiveTargetIndex(), capacity = this.getTotalTargetCapacity();
        for(int i = 1; i < capacity; i++){
            int index = (active + i) % capacity;
            PortalTarget target = this.getTarget(index);
            if(target != null && this.getTargetProblem(target) == null){
                this.setActiveTarget(index);
                return;
            }
        }
    }

    /**
     * Switches to a random other target the portal can open to with enough energy, does nothing if there is no other such target.
     */
    public void selectRandomTarget(){
        int active = this.getActiveTargetIndex(), capacity = this.getTotalTargetCapacity();
        List<Integer> options = new ArrayList<>();
        for(int i = 0; i < capacity; i++){
            PortalTarget target = this.getTarget(i);
            if(i != active && target != null && this.getTargetProblem(target) == null)
                options.add(i);
        }
        if(!options.isEmpty())
            this.setActiveTarget(options.get(this.level.rand.nextInt(options.size())));
    }

    public PortalTarget getActiveTarget(){
        PortalTarget target = this.getTarget(this.getActiveTargetIndex());
        // Portals from before targets had ids only know the index
        if(this.activeTargetId == null && target != null && !this.level.isRemote)
            this.activeTargetId = target.id;
        return target;
    }

    public int getActiveTargetIndex(){
        if(this.activeTargetId == null)
            return this.activeTarget;
        PortalTarget target = this.getTarget(this.activeTarget);
        if(target != null && target.id.equals(this.activeTargetId))
            return this.activeTarget;

        // Find the slot the target is in now, for example when the capacity of a cell was changed in the config
        int total = 0;
        for(BlockPos pos : this.shape.targetCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof ITargetCellEntity){
                int capacity = ((ITargetCellEntity)entity).getTargetCapacity();
                for(int i = 0; i < capacity; i++){
                    target = ((ITargetCellEntity)entity).getTarget(i);
                    if(target != null && target.id.equals(this.activeTargetId))
                        return total + i;
                }
                total += capacity;
            }
        }
        return this.activeTarget;
    }

    /**
     * @return the index of the target with the given id, or {@code -1} if this portal doesn't have it
     */
    public int getTargetIndex(UUID id){
        for(int i = 0; id != null && i < this.getTotalTargetCapacity(); i++){
            PortalTarget target = this.getTarget(i);
            if(target != null && target.id.equals(id))
                return i;
        }
        return -1;
    }

    public int getTotalTargetCapacity(){
        int total = 0;
        for(BlockPos pos : this.shape.targetCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof ITargetCellEntity)
                total += ((ITargetCellEntity)entity).getTargetCapacity();
        }
        return total;
    }

    public PortalTarget getTarget(int index){
        if(index < 0)
            return null;

        int total = 0;
        for(BlockPos pos : this.shape.targetCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof ITargetCellEntity){
                int capacity = ((ITargetCellEntity)entity).getTargetCapacity();
                if(total + capacity > index)
                    return ((ITargetCellEntity)entity).getTarget(index - total);
                total += capacity;
            }
        }
        return null;
    }

    public boolean hasTargetSpaceLeft(){
        for(int i = 0; i < this.getTotalTargetCapacity(); i++){
            if(this.getTarget(i) == null)
                return true;
        }
        return false;
    }

    /**
     * Puts the target in the first free slot.
     * @return the index of the slot, or {@code -1} if there is no free slot
     */
    public int addTarget(PortalTarget target){
        for(int i = 0; i < this.getTotalTargetCapacity(); i++){
            if(this.getTarget(i) == null){
                this.setTarget(i, target);
                return i;
            }
        }
        return -1;
    }

    public int getEnergyCapacity(){
        long total = 0;
        for(BlockPos pos : this.shape.energyCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof IEnergyCellEntity)
                total += ((IEnergyCellEntity)entity).getMaxEnergyStored(true);
        }
        return (int)Math.min(total, Integer.MAX_VALUE);
    }

    public int getStoredEnergy(){
        // The energy of the individual cells isn't sent while they are part of a portal
        if(this.level.isRemote && this.syncedEnergy >= 0)
            return this.syncedEnergy;

        long total = 0;
        for(BlockPos pos : this.shape.energyCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof IEnergyCellEntity)
                total += ((IEnergyCellEntity)entity).getEnergyStored(true);
        }
        return (int)Math.min(total, Integer.MAX_VALUE);
    }

    /**
     * @return how full the portal is as the strength of a redstone signal
     */
    public int getEnergyLevel(){
        return getSignalStrength(this.getStoredEnergy(), this.getEnergyCapacity());
    }

    /**
     * @return a signal strength of 0 when empty, 15 when full, and at least 1 for anything in between
     */
    public static int getSignalStrength(int amount, int capacity){
        return amount <= 0 || capacity <= 0 ? 0 : 1 + (int)Math.min(14, amount * 14L / capacity);
    }

    public void drainEnergy(int energy){
        for(BlockPos pos : this.shape.energyCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof IEnergyCellEntity)
                energy -= ((IEnergyCellEntity)entity).extractEnergy(energy, false, true);
        }
    }

    public int receiveEnergy(int energy, boolean simulate){
        int received = 0;
        for(BlockPos pos : this.shape.energyCells){
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof IEnergyCellEntity){
                received += ((IEnergyCellEntity)entity).receiveEnergy(energy - received, simulate, true);
                if(received >= energy)
                    break;
            }
        }
        return received;
    }

    public void activate(){
        PortalTarget target = this.getActiveTarget();
        if(!this.activated && target != null && this.getOpenProblem(target) == null && this.shape.validatePortal(this.level)){
            this.createPortals(target);
            this.activated = true;
            this.waitingForEnergy = false;
            this.unusedTicks = 0;
            this.updateState();
            // This version has no beacon sounds
            this.playSound(SoundEvents.BLOCK_PORTAL_TRIGGER);
        }
    }

    /**
     * Opens the portal. If it doesn't have enough energy, it opens once it does when the settings allow that.
     */
    public void activateOnceCharged(){
        this.activate();
        if(this.activated || this.waitingForEnergy || !this.settings.reopenWhenCharged)
            return;
        PortalTarget target = this.getActiveTarget();
        if(target != null && this.getOpenProblem(target) == TravelProblem.NOT_ENOUGH_ENERGY){
            this.waitingForEnergy = true;
            this.updateState();
        }
    }

    /**
     * Closes the portal, it stays closed until something opens it again.
     */
    public void deactivate(){
        this.close(false);
    }

    private void close(boolean waitForEnergy){
        if(!this.activated && this.waitingForEnergy == waitForEnergy)
            return;
        boolean wasActivated = this.activated;
        // Removing the portal blocks also closes the portal, so change the state first
        this.activated = false;
        this.waitingForEnergy = waitForEnergy;
        if(wasActivated){
            this.shape.destroyPortals(this.level);
            this.playSound(SoundEvents.BLOCK_ENDERCHEST_CLOSE);
        }
        this.updateState();
    }

    private void playSound(SoundEvent sound){
        if(this.settings.sounds && !this.level.isRemote)
            this.level.playSound(null, this.getCenterPos(), sound, SoundCategory.BLOCKS, 0.7f, 1.4f);
    }

    private void createPortals(PortalTarget target){
        this.shape.createPortals(this.level, target.color, this.settings.surface, this.settings.light);
    }

    public boolean isActive(){
        return this.activated;
    }

    public boolean isWaitingForEnergy(){
        return this.waitingForEnergy;
    }

    /**
     * @return the reason why the portal can never open to the given target, or {@code null} if it can
     */
    public TravelProblem getTargetProblem(PortalTarget target){
        if(target.dimensionId != this.level.provider.getDimension()){
            if(!WormholeConfig.allowInterdimensionalTravel.get())
                return TravelProblem.OTHER_DIMENSIONS_DISABLED;
            // Getting the level would load the dimension, so only check whether it still is registered.
            // Clients on this version don't know about all modded dimensions, so only the server checks.
            if(!this.level.isRemote && target.getDimension() == null)
                return TravelProblem.UNKNOWN_DIMENSION;
            if(!this.canReachOtherDimensions())
                return TravelProblem.NO_DIMENSIONAL_CORE;
        }
        return null;
    }

    private boolean canReachOtherDimensions(){
        return this.withoutCore || !this.shape.dimensionalCores.isEmpty() || !WormholeConfig.requireDimensionalCore.get();
    }

    /**
     * @return the reason why the portal can't be opened to the given target right now, or {@code null} if it can
     */
    public TravelProblem getOpenProblem(PortalTarget target){
        TravelProblem problem = this.getTargetProblem(target);
        if(problem != null)
            return problem;
        return WormholeConfig.requirePower.get() && this.getStoredEnergy() < this.getIdleEnergyCost() ? TravelProblem.NOT_ENOUGH_ENERGY : null;
    }

    /**
     * @return the reason why nothing can travel to the given target right now, or {@code null} if that is possible.
     * Does not check whether the target is blocked.
     */
    public TravelProblem getTripProblem(PortalTarget target){
        TravelProblem problem = this.getTargetProblem(target);
        if(problem != null)
            return problem;
        return WormholeConfig.requirePower.get() && this.getStoredEnergy() < getTeleportCostToTarget(this.level, this.getCenterPos(), target) ? TravelProblem.NOT_ENOUGH_ENERGY : null;
    }

    /**
     * @return whether the portal is open, but doesn't have enough energy for a trip
     */
    public boolean isUnstable(){
        PortalTarget target = this.getActiveTarget();
        return this.activated && target != null && this.getTripProblem(target) == TravelProblem.NOT_ENOUGH_ENERGY;
    }

    public void teleport(Entity entity){
        if(this.activated && !this.level.isRemote)
            TeleportHelper.queTeleport(entity, this);
    }

    /**
     * Remembers for a short time that something of the given size does not fit at the active target.
     */
    public void markTargetBlocked(float width, float height){
        this.blockedWidth = width;
        this.blockedHeight = height;
        this.blockedUntil = this.level.getTotalWorldTime() + 2 * 20;
    }

    /**
     * @return whether something of the given size was recently found not to fit at the active target
     */
    public boolean isTargetBlocked(float width, float height){
        return this.level.getTotalWorldTime() < this.blockedUntil && width >= this.blockedWidth && height >= this.blockedHeight;
    }

    /**
     * Tells the player why they can't travel, at most once every 2 seconds.
     */
    public void sendProblem(EntityPlayer player, TravelProblem problem){
        long time = this.level.getTotalWorldTime();
        Long lastTime = this.problemMessages.get(player);
        if(lastTime == null || time - lastTime >= 2 * 20){
            this.problemMessages.put(player, time);
            player.sendStatusMessage(problem.getMessage(), true);
        }
    }

    /**
     * Called after something was teleported to the given target.
     */
    public void onTeleported(PortalTarget target){
        if(WormholeConfig.requirePower.get())
            this.drainEnergy(getTeleportCostToTarget(this.level, this.getCenterPos(), target));
        this.unusedTicks = 0;
        this.getRedstonePorts().forEach(RedstonePortBlockEntity::onTrip);
        switch(this.settings.afterTrip){
            case CLOSE:
                this.deactivate();
                break;
            case NEXT_TARGET:
                this.selectNextTarget();
                break;
            case RANDOM_TARGET:
                this.selectRandomTarget();
                break;
        }
    }

    public int getTeleportEnergyCost(){
        PortalTarget target = this.getActiveTarget();
        if(target == null)
            return 0;
        return getTeleportCostToTarget(this.level, this.getCenterPos(), target);
    }

    public int getIdleEnergyCost(){
        // Round the total and keep it at 1 or higher, so a small portal never becomes free to keep open
        double cost = WormholeConfig.idlePowerDrain.get() + this.shape.area.size() * WormholeConfig.sizePowerDrain.get();
        return cost > 0 ? Math.max(1, (int)Math.round(cost)) : 0;
    }

    public void destroy(){
        this.deactivate();
        PortalGroupCapability groups = this.level.getCapability(PortalGroupCapability.CAPABILITY, null);
        if(groups != null)
            groups.remove(this);
    }

    public NBTTagCompound write(){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("version", DATA_VERSION);
        tag.setTag("shape", this.shape.write());
        tag.setBoolean("withoutCore", this.withoutCore);
        this.writeState(tag);
        // Use the last sent energy, so the cells don't have to be loaded
        tag.setInteger("energy", this.syncedEnergy);
        return tag;
    }

    private void writeState(NBTTagCompound tag){
        tag.setInteger("activeTarget", this.activeTarget);
        if(this.activeTargetId != null)
            tag.setUniqueId("activeTargetId", this.activeTargetId);
        tag.setBoolean("activated", this.activated);
        tag.setBoolean("waitingForEnergy", this.waitingForEnergy);
        if(!this.settings.equals(PortalSettings.DEFAULT))
            tag.setTag("settings", this.settings.write());
    }

    /**
     * Writes everything clients need to know, apart from the shape.
     */
    public NBTTagCompound writeClientState(){
        NBTTagCompound tag = new NBTTagCompound();
        this.writeState(tag);
        tag.setInteger("energy", this.syncedEnergy);
        return tag;
    }

    public void readState(NBTTagCompound tag){
        this.activeTarget = tag.getInteger("activeTarget");
        this.activeTargetId = tag.hasUniqueId("activeTargetId") ? tag.getUniqueId("activeTargetId") : null;
        this.activated = tag.getBoolean("activated");
        this.waitingForEnergy = tag.getBoolean("waitingForEnergy");
        this.settings = tag.hasKey("settings") ? PortalSettings.read(tag.getCompoundTag("settings")) : PortalSettings.DEFAULT;
        if(this.level.isRemote)
            this.syncedEnergy = tag.hasKey("energy") ? tag.getInteger("energy") : -1;
    }

    private void updateState(){
        if(this.level.isRemote)
            return;
        this.syncedEnergy = this.getStoredEnergy();
        this.energySyncDelay = 20;
        PortalGroupCapability.get(this.level).updateGroupState(this);
        this.updateRedstone();
    }

    /**
     * Lets redstone ports and comparators know about the state of this portal.
     */
    private void updateRedstone(){
        this.getRedstonePorts().forEach(RedstonePortBlockEntity::updateGivenSignal);
        int level = this.getEnergyLevel();
        if(level != this.comparatorLevel){
            this.comparatorLevel = level;
            this.updateComparators();
        }
    }

    private void updateComparators(){
        for(BlockPos pos : this.shape.energyCells){
            if(this.level.isBlockLoaded(pos))
                this.level.updateComparatorOutputLevel(pos, this.level.getBlockState(pos).getBlock());
        }
    }

    /**
     * Called when the frame just became this portal.
     */
    public void onFormed(){
        this.getRedstonePorts().forEach(RedstonePortBlockEntity::handleCurrentSignal);
        this.updateRedstone();
    }

    /**
     * Called when this portal was removed.
     */
    public void onRemoved(){
        this.getRedstonePorts().forEach(RedstonePortBlockEntity::updateGivenSignal);
    }

    private List<RedstonePortBlockEntity> getRedstonePorts(){
        List<RedstonePortBlockEntity> ports = new ArrayList<>(this.shape.redstonePorts.size());
        for(BlockPos pos : this.shape.redstonePorts){
            if(!this.level.isBlockLoaded(pos))
                continue;
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof RedstonePortBlockEntity)
                ports.add((RedstonePortBlockEntity)entity);
        }
        return ports;
    }

    public BlockPos getCenterPos(){
        return new BlockPos(
            (this.shape.minCorner.getX() + this.shape.maxCorner.getX()) / 2,
            (this.shape.minCorner.getY() + this.shape.maxCorner.getY()) / 2,
            (this.shape.minCorner.getZ() + this.shape.maxCorner.getZ()) / 2
        );
    }

    public static int getTeleportCostToTarget(World world, BlockPos portalCenter, PortalTarget target){
        if(target.dimensionId != world.provider.getDimension())
            return WormholeConfig.travelPowerDrain.get() + WormholeConfig.dimensionPowerDrain.get();
        double distance = WormholeConfig.distanceCostType.get().apply(Math.sqrt(portalCenter.distanceSq(target.getPos())));
        return (int)Math.min(Integer.MAX_VALUE, WormholeConfig.travelPowerDrain.get() + Math.round(distance * WormholeConfig.distancePowerDrain.get()));
    }
}
