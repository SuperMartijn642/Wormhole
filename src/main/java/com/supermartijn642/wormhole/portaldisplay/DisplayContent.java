package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalSurface;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Everything a screen shows. Only has the values the mode of the screen needs, so clients don't get updates for anything else.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 * @param width      width of the screen in blocks
 * @param height     height of the screen in blocks
 * @param name       custom name of the portal, for the target list, empty if it has none or it isn't shown
 * @param color      color of the portal, {@code null} if it is random
 * @param target     the selected target, {@code null} if there is none
 * @param entries    all targets of the portal, for the target list
 * @param active     index in {@code entries} of the selected target, or {@code -1}
 * @param capacity   how much energy the portal can store, or {@code 0} if portals don't need energy
 * @param idleCost   energy used per tick while the portal is open
 * @param travelCost energy used per trip to the selected target
 */
public record DisplayContent(int width, int height, DisplayMode mode, State state, PortalSurface surface, String name, DyeColor color, Target target,
                             List<Entry> entries, int active, int energy, int capacity, int idleCost, int travelCost) {

    /**
     * Collects what a screen of the given size shows about the given portal.
     * @param group the portal, or {@code null} if the screen has no portal
     */
    public static DisplayContent create(int width, int height, DisplayMode mode, PortalGroup group){
        State state = group == null ? State.NO_PORTAL : !group.isLoaded() ? State.NOT_LOADED : group.isActive() ? State.OPEN : group.isWaitingForEnergy() ? State.LOW_ENERGY : State.CLOSED;
        PortalSurface surface = PortalSurface.NEW;
        String name = "";
        DyeColor color = null;
        Target shownTarget = null;
        List<Entry> entries = List.of();
        int active = -1, energy = 0, capacity = 0, idleCost = 0, travelCost = 0;

        if(state != State.NO_PORTAL && state != State.NOT_LOADED){
            PortalTarget target = group.getActiveTarget();
            switch(mode){
                case COLOR -> {
                    surface = group.getSettings().surface;
                    color = target == null ? null : target.color;
                    // Targets with a random color get a different one every time the portal opens
                    BlockState portal = group.level.getBlockState(group.shape.area.get(0));
                    if(group.isActive() && portal.getBlock() instanceof PortalBlock)
                        color = portal.getValue(PortalBlock.COLOR_PROPERTY);
                }
                case TARGET -> {
                    if(target != null){
                        // Smaller screens only show the name
                        boolean showDetails = height > 1;
                        boolean sameDimension = target.dimension.equals(group.level.dimension());
                        int distance = showDetails && sameDimension ? (int)Math.round(Math.sqrt(group.getCenterPos().distSqr(target.getPos()))) : -1;
                        shownTarget = new Target(target.name, showDetails ? target.dimension : Level.OVERWORLD, distance);
                        if(showDetails && WormholeConfig.requirePower.get())
                            travelCost = group.getTeleportEnergyCost();
                    }
                }
                case TARGET_LIST -> {
                    surface = group.getSettings().surface;
                    // Smaller screens need the space for the targets
                    if(width > 2 && height > 2)
                        name = group.getSettings().name;
                    int activeIndex = group.getActiveTargetIndex();
                    entries = new ArrayList<>();
                    for(int i = 0; i < group.getTotalTargetCapacity(); i++){
                        PortalTarget entry = group.getTarget(i);
                        if(entry == null)
                            continue;
                        if(i == activeIndex)
                            active = entries.size();
                        entries.add(new Entry(i, entry.name, entry.color));
                    }
                }
                case STATUS -> {
                    if(height > 1 && WormholeConfig.requirePower.get()){
                        energy = group.getStoredEnergy();
                        capacity = group.getEnergyCapacity();
                        idleCost = group.getIdleEnergyCost();
                        travelCost = target == null ? 0 : group.getTeleportEnergyCost();
                    }
                }
            }
        }
        return new DisplayContent(width, height, mode, state, surface, name, color, shownTarget, List.copyOf(entries), active, energy, capacity, idleCost, travelCost);
    }

    public DisplayListLayout getListLayout(){
        return new DisplayListLayout(this.width, this.height, this.entries.size(), !this.name.isEmpty());
    }

    public CompoundTag write(){
        CompoundTag tag = new CompoundTag();
        tag.putInt("width", this.width);
        tag.putInt("height", this.height);
        tag.putString("mode", this.mode.getSerializedName());
        tag.putString("state", this.state.getSerializedName());
        tag.putString("surface", this.surface.getSerializedName());
        if(!this.name.isEmpty())
            tag.putString("name", this.name);
        if(this.color != null)
            tag.putInt("color", this.color.getId());
        if(this.target != null){
            tag.putString("targetName", this.target.name);
            tag.putString("targetDimension", this.target.dimension.location().toString());
            tag.putInt("targetDistance", this.target.distance);
        }
        if(!this.entries.isEmpty()){
            ListTag entries = new ListTag();
            for(Entry entry : this.entries){
                CompoundTag entryTag = new CompoundTag();
                entryTag.putInt("index", entry.index);
                entryTag.putString("name", entry.name);
                if(entry.color != null)
                    entryTag.putInt("color", entry.color.getId());
                entries.add(entryTag);
            }
            tag.put("entries", entries);
        }
        tag.putInt("active", this.active);
        tag.putInt("energy", this.energy);
        tag.putInt("capacity", this.capacity);
        tag.putInt("idleCost", this.idleCost);
        tag.putInt("travelCost", this.travelCost);
        return tag;
    }

    public static DisplayContent read(CompoundTag tag){
        Target target = null;
        ResourceLocation dimension = tag.contains("targetDimension") ? ResourceLocation.tryParse(tag.getString("targetDimension")) : null;
        if(dimension != null)
            target = new Target(tag.getString("targetName"), ResourceKey.create(Registries.DIMENSION, dimension), tag.contains("targetDistance") ? tag.getInt("targetDistance") : -1);
        List<Entry> entries = new ArrayList<>();
        ListTag entryTags = tag.getList("entries", Tag.TAG_COMPOUND);
        for(int i = 0; i < entryTags.size(); i++){
            CompoundTag entry = entryTags.getCompound(i);
            entries.add(new Entry(entry.getInt("index"), entry.getString("name"), entry.contains("color") ? DyeColor.byId(entry.getInt("color")) : null));
        }
        return new DisplayContent(
            Math.max(1, tag.getInt("width")),
            Math.max(1, tag.getInt("height")),
            PortalSettings.readEnum(tag, "mode", DisplayMode.values(), DisplayMode.COLOR),
            PortalSettings.readEnum(tag, "state", State.values(), State.NO_PORTAL),
            PortalSettings.readEnum(tag, "surface", PortalSurface.values(), PortalSurface.NEW),
            tag.getString("name"),
            tag.contains("color") ? DyeColor.byId(tag.getInt("color")) : null,
            target,
            List.copyOf(entries),
            tag.contains("active") ? tag.getInt("active") : -1,
            tag.getInt("energy"),
            tag.getInt("capacity"),
            tag.getInt("idleCost"),
            tag.getInt("travelCost")
        );
    }

    public enum State implements StringRepresentable {

        NO_PORTAL,
        /**
         * The portal exists, but is in chunks which aren't loaded, so nothing is known about it
         */
        NOT_LOADED,
        CLOSED,
        LOW_ENERGY,
        OPEN;

        @Override
        public String getSerializedName(){
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * @param distance distance from the portal in blocks, or {@code -1} if the target is in another dimension
     */
    public record Target(String name, ResourceKey<Level> dimension, int distance) {
    }

    /**
     * @param index index of the target in the portal
     * @param color color of the target, {@code null} if it is random
     */
    public record Entry(int index, String name, DyeColor color) {
    }
}
