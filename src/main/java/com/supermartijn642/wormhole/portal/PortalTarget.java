package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.TextComponents;
import net.minecraft.item.DyeColor;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.World;
import net.minecraft.world.dimension.DimensionType;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class PortalTarget {

    public static final int MAX_NAME_LENGTH = 24;

    /**
     * Identifies this target inside a portal, stays the same when the target is moved, renamed, or recolored
     */
    public final UUID id;
    /**
     * Id of the dimension. Clients on this version don't know the types of modded dimensions they haven't visited, so the type isn't stored.
     */
    public final int dimensionId;
    /**
     * Registry name of the dimension, {@code null} if it isn't known
     */
    public final ResourceLocation dimensionName;
    public final int x, y, z;
    public final float yaw;
    public final String name;
    /**
     * Color of the portal, {@code null} for a random color every time
     */
    public final DyeColor color;
    public final ITextComponent dimensionDisplayName;

    /**
     * @param id id of the target, or {@code null} for targets saved before targets had ids
     */
    public PortalTarget(UUID id, int dimensionId, ResourceLocation dimensionName, int x, int y, int z, float yaw, String name, DyeColor color){
        this.dimensionId = dimensionId;
        this.dimensionName = dimensionName;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.name = name;
        this.color = color;
        this.dimensionDisplayName = getDimensionDisplayName(dimensionId, dimensionName);
        // Derive missing ids from the target's data, so the same saved target always gets the same id
        this.id = id == null ? UUID.nameUUIDFromBytes((dimensionId + ";" + x + ";" + y + ";" + z + ";" + yaw + ";" + name).getBytes(StandardCharsets.UTF_8)) : id;
    }

    public PortalTarget(World level, BlockPos pos, float yaw, String name){
        this(UUID.randomUUID(), level.getDimension().getType().getId(), level.getDimension().getType().getRegistryName(), pos.getX(), pos.getY(), pos.getZ(), yaw, name, null);
    }

    /**
     * @return the target stored in the given data, or {@code null} if the data has no dimension
     */
    public static PortalTarget read(CompoundNBT tag){
        if(!tag.contains("dimension"))
            return null;
        int dimensionId = tag.getInt("dimension");
        DimensionType dimension = DimensionType.getById(dimensionId);
        return new PortalTarget(
            tag.hasUUID("id") ? tag.getUUID("id") : null,
            dimensionId,
            dimension != null ? dimension.getRegistryName() : tag.contains("dimensionName") ? new ResourceLocation(tag.getString("dimensionName")) : null,
            tag.getInt("x"), tag.getInt("y"), tag.getInt("z"),
            tag.getFloat("yaw"),
            tag.contains("name") ? tag.getString("name") : "Target Destination",
            tag.contains("color") ? DyeColor.byId(tag.getInt("color")) : null
        );
    }

    public CompoundNBT write(){
        CompoundNBT tag = new CompoundNBT();
        tag.putUUID("id", this.id);
        tag.putInt("dimension", this.dimensionId);
        if(this.dimensionName != null)
            tag.putString("dimensionName", this.dimensionName.toString());
        tag.putInt("x", this.x);
        tag.putInt("y", this.y);
        tag.putInt("z", this.z);
        tag.putFloat("yaw", this.yaw);
        tag.putString("name", this.name);
        if(this.color != null)
            tag.putInt("color", this.color.getId());
        return tag;
    }

    public PortalTarget withName(String name){
        return new PortalTarget(this.id, this.dimensionId, this.dimensionName, this.x, this.y, this.z, this.yaw, name, this.color);
    }

    public PortalTarget withColor(DyeColor color){
        return new PortalTarget(this.id, this.dimensionId, this.dimensionName, this.x, this.y, this.z, this.yaw, this.name, color);
    }

    /**
     * @return a copy of this target with its own id
     */
    public PortalTarget copy(){
        return new PortalTarget(UUID.randomUUID(), this.dimensionId, this.dimensionName, this.x, this.y, this.z, this.yaw, this.name, this.color);
    }

    /**
     * Trims the given name and limits it to {@link #MAX_NAME_LENGTH} characters.
     */
    public static String limitName(String name){
        name = name.trim();
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH).trim() : name;
    }

    /**
     * @return the type of the dimension, or {@code null} if it isn't registered (on a client)
     */
    public DimensionType getDimension(){
        return DimensionType.getById(this.dimensionId);
    }

    public Optional<World> getLevel(MinecraftServer server){
        DimensionType dimension = this.getDimension();
        return dimension == null ? Optional.empty() : Optional.ofNullable(server.getLevel(dimension));
    }

    /**
     * @param dimensionName registry name of the dimension, {@code null} if it isn't known
     * @return the name of the dimension, also for dimensions whose type this side doesn't know
     */
    public static ITextComponent getDimensionDisplayName(int dimensionId, ResourceLocation dimensionName){
        DimensionType dimension = DimensionType.getById(dimensionId);
        if(dimension != null)
            return TextComponents.dimension(dimension).get();
        if(dimensionName == null)
            return TextComponents.string("Dimension " + dimensionId).get();
        // The same formatting as Core Lib uses for dimension types
        String path = dimensionName.getPath();
        path = path.substring(path.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
        StringBuilder name = new StringBuilder();
        for(String word : path.split("_")){
            if(word.isEmpty())
                continue;
            if(name.length() > 0)
                name.append(' ');
            name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return TextComponents.string(name.toString()).get();
    }

    /**
     * @param color color of a target, {@code null} if it is random
     * @return the color for the name of the target
     */
    public static int getTextColor(DyeColor color){
        // Black and blue text can't be read on a dark background
        return color == null ? 0xFFFFFF : color == DyeColor.BLACK ? 0x555555 : color == DyeColor.BLUE ? 0x5555FF : color.getTextColor();
    }

    public BlockPos getPos(){
        return new BlockPos(this.x, this.y, this.z);
    }

    public Vec3d getCenteredPos(){
        return new Vec3d(this.x + 0.5, this.y + 0.2, this.z + 0.5);
    }

    public ITextComponent getDimensionDisplayName(){
        return this.dimensionDisplayName;
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof PortalTarget))
            return false;
        PortalTarget other = (PortalTarget)o;
        return this.id.equals(other.id) && this.dimensionId == other.dimensionId && Objects.equals(this.dimensionName, other.dimensionName)
            && this.x == other.x && this.y == other.y && this.z == other.z
            && Float.compare(this.yaw, other.yaw) == 0
            && this.name.equals(other.name) && this.color == other.color;
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.id, this.dimensionId, this.dimensionName, this.x, this.y, this.z, this.yaw, this.name, this.color);
    }
}
