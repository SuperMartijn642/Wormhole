package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.TextComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class PortalTarget {

    public static final int MAX_NAME_LENGTH = 24;
    /**
     * Text color of every dye color, in the order of their ids
     */
    private static final int[] TEXT_COLORS = {
        0xFFFFFF, 0xFF681F, 0xFF00FF, 0x9AC0CD, 0xFFFF00, 0xBFFF00, 0xFF69B4, 0x808080,
        0xD3D3D3, 0x00FFFF, 0xA020F0, 0x0000FF, 0x8B4513, 0x00FF00, 0xFF0000, 0x000000
    };

    /**
     * Identifies this target inside a portal, stays the same when the target is moved, renamed, or recolored
     */
    public final UUID id;
    public final ResourceKey<Level> dimension;
    public final int x, y, z;
    public final float yaw;
    public final String name;
    /**
     * Color of the portal, {@code null} for a random color every time
     */
    public final DyeColor color;
    public final Component dimensionDisplayName;

    /**
     * @param id id of the target, or {@code null} for targets saved before targets had ids
     */
    public PortalTarget(UUID id, ResourceKey<Level> dimension, int x, int y, int z, float yaw, String name, DyeColor color){
        this.dimension = dimension;
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.name = name;
        this.color = color;
        this.dimensionDisplayName = TextComponents.dimension(dimension).get();
        // Derive missing ids from the target's data, so the same saved target always gets the same id
        this.id = id == null ? UUID.nameUUIDFromBytes((dimension.identifier() + ";" + x + ";" + y + ";" + z + ";" + yaw + ";" + name).getBytes(StandardCharsets.UTF_8)) : id;
    }

    public PortalTarget(Level level, BlockPos pos, float yaw, String name){
        this(UUID.randomUUID(), level.dimension(), pos.getX(), pos.getY(), pos.getZ(), yaw, name, null);
    }

    /**
     * @return the target stored in the given data, or {@code null} if the data has no valid dimension
     */
    public static PortalTarget read(ValueInput input){
        Identifier dimension = input.getString("dimension").map(Identifier::tryParse).orElse(null);
        if(dimension == null)
            return null;
        return new PortalTarget(
            input.read("id", UUIDUtil.CODEC).orElse(null),
            ResourceKey.create(Registries.DIMENSION, dimension),
            input.getIntOr("x", 0), input.getIntOr("y", 0), input.getIntOr("z", 0),
            input.getFloatOr("yaw", 0),
            input.getString("name").orElse("Target Destination"),
            input.getInt("color").map(DyeColor::byId).orElse(null)
        );
    }

    public void write(ValueOutput output){
        output.store("id", UUIDUtil.CODEC, this.id);
        output.putString("dimension", this.dimension.identifier().toString());
        output.putInt("x", this.x);
        output.putInt("y", this.y);
        output.putInt("z", this.z);
        output.putFloat("yaw", this.yaw);
        output.putString("name", this.name);
        if(this.color != null)
            output.putInt("color", this.color.getId());
    }

    public PortalTarget withName(String name){
        return new PortalTarget(this.id, this.dimension, this.x, this.y, this.z, this.yaw, name, this.color);
    }

    public PortalTarget withColor(DyeColor color){
        return new PortalTarget(this.id, this.dimension, this.x, this.y, this.z, this.yaw, this.name, color);
    }

    /**
     * @return a copy of this target with its own id
     */
    public PortalTarget copy(){
        return new PortalTarget(UUID.randomUUID(), this.dimension, this.x, this.y, this.z, this.yaw, this.name, this.color);
    }

    /**
     * Trims the given name and limits it to {@link #MAX_NAME_LENGTH} characters.
     */
    public static String limitName(String name){
        name = name.trim();
        return name.length() > MAX_NAME_LENGTH ? name.substring(0, MAX_NAME_LENGTH).trim() : name;
    }

    public Optional<Level> getLevel(MinecraftServer server){
        return Optional.ofNullable(server.getLevel(this.dimension));
    }

    /**
     * @param color color of a target, {@code null} if it is random
     * @return the color for the name of the target
     */
    public static int getTextColor(DyeColor color){
        // Black and blue text can't be read on a dark background
        return color == null ? 0xFFFFFF : color == DyeColor.BLACK ? 0x555555 : color == DyeColor.BLUE ? 0x5555FF : TEXT_COLORS[color.getId()];
    }

    public BlockPos getPos(){
        return new BlockPos(this.x, this.y, this.z);
    }

    public Vec3 getCenteredPos(){
        return new Vec3(this.x + 0.5, this.y + 0.2, this.z + 0.5);
    }

    public Component getDimensionDisplayName(){
        return this.dimensionDisplayName;
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof PortalTarget))
            return false;
        PortalTarget other = (PortalTarget)o;
        return this.id.equals(other.id) && this.dimension.equals(other.dimension)
            && this.x == other.x && this.y == other.y && this.z == other.z
            && Float.compare(this.yaw, other.yaw) == 0
            && this.name.equals(other.name) && this.color == other.color;
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.id, this.dimension, this.x, this.y, this.z, this.yaw, this.name, this.color);
    }
}
