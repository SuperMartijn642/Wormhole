package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.WormholeConfig;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalSurface;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.DimensionType;
import net.minecraftforge.common.util.Constants;

import java.util.*;

/**
 * Everything a screen shows. Only has the values the mode of the screen needs, so clients don't get updates for anything else.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public final class DisplayContent {

    private final int width;
    private final int height;
    private final DisplayMode mode;
    private final State state;
    private final PortalSurface surface;
    private final String name;
    private final EnumDyeColor color;
    private final Target target;
    private final List<Entry> entries;
    private final int active;
    private final int energy;
    private final int capacity;
    private final int idleCost;
    private final int travelCost;

    /**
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
    public DisplayContent(int width, int height, DisplayMode mode, State state, PortalSurface surface, String name, EnumDyeColor color, Target target,
                          List<Entry> entries, int active, int energy, int capacity, int idleCost, int travelCost){
        this.width = width;
        this.height = height;
        this.mode = mode;
        this.state = state;
        this.surface = surface;
        this.name = name;
        this.color = color;
        this.target = target;
        this.entries = entries;
        this.active = active;
        this.energy = energy;
        this.capacity = capacity;
        this.idleCost = idleCost;
        this.travelCost = travelCost;
    }

    public int width(){
        return this.width;
    }

    public int height(){
        return this.height;
    }

    public DisplayMode mode(){
        return this.mode;
    }

    public State state(){
        return this.state;
    }

    public PortalSurface surface(){
        return this.surface;
    }

    public String name(){
        return this.name;
    }

    public EnumDyeColor color(){
        return this.color;
    }

    public Target target(){
        return this.target;
    }

    public List<Entry> entries(){
        return this.entries;
    }

    public int active(){
        return this.active;
    }

    public int energy(){
        return this.energy;
    }

    public int capacity(){
        return this.capacity;
    }

    public int idleCost(){
        return this.idleCost;
    }

    public int travelCost(){
        return this.travelCost;
    }

    /**
     * Collects what a screen of the given size shows about the given portal.
     * @param group the portal, or {@code null} if the screen has no portal
     */
    public static DisplayContent create(int width, int height, DisplayMode mode, PortalGroup group){
        State state = group == null ? State.NO_PORTAL : !group.isLoaded() ? State.NOT_LOADED : group.isActive() ? State.OPEN : group.isWaitingForEnergy() ? State.LOW_ENERGY : State.CLOSED;
        PortalSurface surface = PortalSurface.NEW;
        String name = "";
        EnumDyeColor color = null;
        Target shownTarget = null;
        List<Entry> entries = Collections.emptyList();
        int active = -1, energy = 0, capacity = 0, idleCost = 0, travelCost = 0;

        if(state != State.NO_PORTAL && state != State.NOT_LOADED){
            PortalTarget target = group.getActiveTarget();
            switch(mode){
                case COLOR:
                    surface = group.getSettings().surface;
                    color = target == null ? null : target.color;
                    // Targets with a random color get a different one every time the portal opens
                    IBlockState portal = group.level.getBlockState(group.shape.area.get(0));
                    if(group.isActive() && portal.getBlock() instanceof PortalBlock)
                        color = portal.getValue(PortalBlock.COLOR_PROPERTY);
                    break;
                case TARGET:
                    if(target != null){
                        // Smaller screens only show the name
                        boolean showDetails = height > 1;
                        boolean sameDimension = target.dimensionId == group.level.provider.getDimension();
                        int distance = showDetails && sameDimension ? (int)Math.round(Math.sqrt(group.getCenterPos().distanceSq(target.getPos()))) : -1;
                        shownTarget = showDetails ?
                            new Target(target.name, target.dimensionId, target.dimensionName, distance) :
                            new Target(target.name, DimensionType.OVERWORLD.getId(), new ResourceLocation("overworld"), distance);
                        if(showDetails && WormholeConfig.requirePower.get())
                            travelCost = group.getTeleportEnergyCost();
                    }
                    break;
                case TARGET_LIST:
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
                    break;
                case STATUS:
                    if(height > 1 && WormholeConfig.requirePower.get()){
                        energy = group.getStoredEnergy();
                        capacity = group.getEnergyCapacity();
                        idleCost = group.getIdleEnergyCost();
                        travelCost = target == null ? 0 : group.getTeleportEnergyCost();
                    }
                    break;
            }
        }
        return new DisplayContent(width, height, mode, state, surface, name, color, shownTarget, Collections.unmodifiableList(new ArrayList<>(entries)), active, energy, capacity, idleCost, travelCost);
    }

    public DisplayListLayout getListLayout(){
        return new DisplayListLayout(this.width, this.height, this.entries.size(), !this.name.isEmpty());
    }

    public NBTTagCompound write(){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("width", this.width);
        tag.setInteger("height", this.height);
        tag.setString("mode", this.mode.getName());
        tag.setString("state", this.state.getName());
        tag.setString("surface", this.surface.getName());
        if(!this.name.isEmpty())
            tag.setString("name", this.name);
        if(this.color != null)
            tag.setInteger("color", this.color.getMetadata());
        if(this.target != null){
            tag.setString("targetName", this.target.name);
            tag.setInteger("targetDimension", this.target.dimensionId);
            if(this.target.dimensionName != null)
                tag.setString("targetDimensionName", this.target.dimensionName.toString());
            tag.setInteger("targetDistance", this.target.distance);
        }
        if(!this.entries.isEmpty()){
            NBTTagList entries = new NBTTagList();
            for(Entry entry : this.entries){
                NBTTagCompound entryTag = new NBTTagCompound();
                entryTag.setInteger("index", entry.index);
                entryTag.setString("name", entry.name);
                if(entry.color != null)
                    entryTag.setInteger("color", entry.color.getMetadata());
                entries.appendTag(entryTag);
            }
            tag.setTag("entries", entries);
        }
        tag.setInteger("active", this.active);
        tag.setInteger("energy", this.energy);
        tag.setInteger("capacity", this.capacity);
        tag.setInteger("idleCost", this.idleCost);
        tag.setInteger("travelCost", this.travelCost);
        return tag;
    }

    public static DisplayContent read(NBTTagCompound tag){
        Target target = null;
        if(tag.hasKey("targetDimension")){
            ResourceLocation dimensionName = tag.hasKey("targetDimensionName") ? new ResourceLocation(tag.getString("targetDimensionName")) : null;
            target = new Target(tag.getString("targetName"), tag.getInteger("targetDimension"), dimensionName, tag.hasKey("targetDistance") ? tag.getInteger("targetDistance") : -1);
        }
        List<Entry> entries = new ArrayList<>();
        NBTTagList entryTags = tag.getTagList("entries", Constants.NBT.TAG_COMPOUND);
        for(int i = 0; i < entryTags.tagCount(); i++){
            NBTTagCompound entry = entryTags.getCompoundTagAt(i);
            entries.add(new Entry(entry.getInteger("index"), entry.getString("name"), entry.hasKey("color") ? EnumDyeColor.byMetadata(entry.getInteger("color")) : null));
        }
        return new DisplayContent(
            Math.max(1, tag.getInteger("width")),
            Math.max(1, tag.getInteger("height")),
            PortalSettings.readEnum(tag, "mode", DisplayMode.values(), DisplayMode.COLOR),
            PortalSettings.readEnum(tag, "state", State.values(), State.NO_PORTAL),
            PortalSettings.readEnum(tag, "surface", PortalSurface.values(), PortalSurface.NEW),
            tag.getString("name"),
            tag.hasKey("color") ? EnumDyeColor.byMetadata(tag.getInteger("color")) : null,
            target,
            Collections.unmodifiableList(entries),
            tag.hasKey("active") ? tag.getInteger("active") : -1,
            tag.getInteger("energy"),
            tag.getInteger("capacity"),
            tag.getInteger("idleCost"),
            tag.getInteger("travelCost")
        );
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof DisplayContent))
            return false;
        DisplayContent other = (DisplayContent)o;
        return this.width == other.width && this.height == other.height && this.mode == other.mode && this.state == other.state && this.surface == other.surface
            && Objects.equals(this.name, other.name) && this.color == other.color && Objects.equals(this.target, other.target) && Objects.equals(this.entries, other.entries)
            && this.active == other.active && this.energy == other.energy && this.capacity == other.capacity && this.idleCost == other.idleCost && this.travelCost == other.travelCost;
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.width, this.height, this.mode, this.state, this.surface, this.name, this.color, this.target, this.entries, this.active, this.energy, this.capacity, this.idleCost, this.travelCost);
    }

    public enum State implements IStringSerializable {

        NO_PORTAL,
        /**
         * The portal exists, but is in chunks which aren't loaded, so nothing is known about it
         */
        NOT_LOADED,
        CLOSED,
        LOW_ENERGY,
        OPEN;

        @Override
        public String getName(){
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final class Target {

        private final String name;
        private final int dimensionId;
        private final ResourceLocation dimensionName;
        private final int distance;

        /**
         * @param dimensionName registry name of the dimension, {@code null} if it isn't known
         * @param distance      distance from the portal in blocks, or {@code -1} if the target is in another dimension
         */
        public Target(String name, int dimensionId, ResourceLocation dimensionName, int distance){
            this.name = name;
            this.dimensionId = dimensionId;
            this.dimensionName = dimensionName;
            this.distance = distance;
        }

        public String name(){
            return this.name;
        }

        public int dimensionId(){
            return this.dimensionId;
        }

        public ResourceLocation dimensionName(){
            return this.dimensionName;
        }

        public int distance(){
            return this.distance;
        }

        @Override
        public boolean equals(Object o){
            if(this == o)
                return true;
            if(!(o instanceof Target))
                return false;
            Target other = (Target)o;
            return this.distance == other.distance && this.dimensionId == other.dimensionId && Objects.equals(this.name, other.name) && Objects.equals(this.dimensionName, other.dimensionName);
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.name, this.dimensionId, this.dimensionName, this.distance);
        }
    }

    public static final class Entry {

        private final int index;
        private final String name;
        private final EnumDyeColor color;

        /**
         * @param index index of the target in the portal
         * @param color color of the target, {@code null} if it is random
         */
        public Entry(int index, String name, EnumDyeColor color){
            this.index = index;
            this.name = name;
            this.color = color;
        }

        public int index(){
            return this.index;
        }

        public String name(){
            return this.name;
        }

        public EnumDyeColor color(){
            return this.color;
        }

        @Override
        public boolean equals(Object o){
            if(this == o)
                return true;
            if(!(o instanceof Entry))
                return false;
            Entry other = (Entry)o;
            return this.index == other.index && Objects.equals(this.name, other.name) && this.color == other.color;
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.index, this.name, this.color);
        }
    }
}
