package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.TextComponents;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.world.DimensionType;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;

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
     * The text colors of the dyes, by ordinal
     */
    private static final int[] TEXT_COLORS = {
        0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00, 0xBFFF00, 0xFF69B4, 0x808080,
        0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0x8B4513, 0x00FF00, 0xFF0000, 0x000000
    };

    /**
     * Identifies this target inside a portal, stays the same when the target is moved, renamed, or recolored
     */
    public final UUID id;
    /**
     * Id of the dimension. Clients don't know all modded dimensions, so the type isn't stored.
     */
    public final int dimensionId;
    /**
     * Name of the dimension, {@code null} if it isn't known
     */
    public final ResourceLocation dimensionName;
    public final int x, y, z;
    public final float yaw;
    public final String name;
    /**
     * Color of the portal, {@code null} for a random color every time
     */
    public final EnumDyeColor color;
    public final ITextComponent dimensionDisplayName;

    /**
     * @param id id of the target, or {@code null} for targets saved before targets had ids
     */
    public PortalTarget(UUID id, int dimensionId, ResourceLocation dimensionName, int x, int y, int z, float yaw, String name, EnumDyeColor color){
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
        this(UUID.randomUUID(), level.provider.getDimension(), new ResourceLocation(level.provider.getDimensionType().getName()), pos.getX(), pos.getY(), pos.getZ(), yaw, name, null);
    }

    /**
     * @return the target stored in the given data, or {@code null} if the data has no dimension
     */
    public static PortalTarget read(NBTTagCompound tag){
        if(!tag.hasKey("dimension"))
            return null;
        int dimensionId = tag.getInteger("dimension");
        DimensionType dimension = getDimensionType(dimensionId);
        return new PortalTarget(
            tag.hasUniqueId("id") ? tag.getUniqueId("id") : null,
            dimensionId,
            dimension != null ? new ResourceLocation(dimension.getName()) : tag.hasKey("dimensionName") ? new ResourceLocation(tag.getString("dimensionName")) : null,
            tag.getInteger("x"), tag.getInteger("y"), tag.getInteger("z"),
            tag.getFloat("yaw"),
            tag.hasKey("name") ? tag.getString("name") : "Target Destination",
            tag.hasKey("color") ? EnumDyeColor.byDyeDamage(tag.getInteger("color")) : null
        );
    }

    public NBTTagCompound write(){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("id", this.id);
        tag.setInteger("dimension", this.dimensionId);
        if(this.dimensionName != null)
            tag.setString("dimensionName", this.dimensionName.toString());
        tag.setInteger("x", this.x);
        tag.setInteger("y", this.y);
        tag.setInteger("z", this.z);
        tag.setFloat("yaw", this.yaw);
        tag.setString("name", this.name);
        if(this.color != null)
            tag.setInteger("color", this.color.getDyeDamage());
        return tag;
    }

    public PortalTarget withName(String name){
        return new PortalTarget(this.id, this.dimensionId, this.dimensionName, this.x, this.y, this.z, this.yaw, name, this.color);
    }

    public PortalTarget withColor(EnumDyeColor color){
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
     * @return the type of the dimension, or {@code null} if it isn't registered
     */
    public DimensionType getDimension(){
        return getDimensionType(this.dimensionId);
    }

    private static DimensionType getDimensionType(int dimensionId){
        return DimensionManager.isDimensionRegistered(dimensionId) ? DimensionManager.getProviderType(dimensionId) : null;
    }

    public Optional<World> getLevel(MinecraftServer server){
        return this.getDimension() == null ? Optional.empty() : Optional.ofNullable(server.getWorld(this.dimensionId));
    }

    /**
     * @param dimensionName name of the dimension, {@code null} if it isn't known
     * @return the name of the dimension, also for dimensions this side doesn't know
     */
    public static ITextComponent getDimensionDisplayName(int dimensionId, ResourceLocation dimensionName){
        DimensionType dimension = getDimensionType(dimensionId);
        if(dimension != null)
            return TextComponents.dimension(dimension).get();
        if(dimensionName == null)
            return TextComponents.translation("wormhole.target.dimension_name", dimensionId).get();
        // The same formatting as Core Lib uses for dimension types
        String path = dimensionName.getResourcePath();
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
    public static int getTextColor(EnumDyeColor color){
        // Black and blue text can't be read on a dark background
        return color == null ? 0xFFFFFF : color == EnumDyeColor.BLACK ? 0x555555 : color == EnumDyeColor.BLUE ? 0x5555FF : TEXT_COLORS[color.ordinal()];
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
