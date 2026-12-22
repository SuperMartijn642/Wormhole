package com.supermartijn642.wormhole.targetdevice;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The first of two portals which will get each other as target, or the portal which a display will show.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 * @param portal position of any part of the portal
 * @param player where the player stood when they clicked the portal, travellers arrive on this side
 */
public record PortalLink(ResourceKey<Level> dimension, BlockPos portal, BlockPos player) {

    public static final DataComponentType<PortalLink> COMPONENT = DataComponentType.<PortalLink>builder()
        .persistent(RecordCodecBuilder.<PortalLink>create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(PortalLink::dimension),
            BlockPos.CODEC.fieldOf("portal").forGetter(PortalLink::portal),
            BlockPos.CODEC.fieldOf("player").forGetter(PortalLink::player)
        ).apply(instance, PortalLink::new)))
        .networkSynchronized(StreamCodec.<RegistryFriendlyByteBuf,PortalLink,ResourceKey<Level>,BlockPos,BlockPos>composite(
            ResourceKey.streamCodec(Registries.DIMENSION), PortalLink::dimension,
            BlockPos.STREAM_CODEC, PortalLink::portal,
            BlockPos.STREAM_CODEC, PortalLink::player,
            PortalLink::new
        ))
        .build();

    /**
     * Remembers the clicked portal, or links it with the portal which was clicked before.
     */
    public static void clickPortal(ItemStack stack, Player player, ServerLevel level, BlockPos pos, PortalGroup group){
        PortalLink clicked = new PortalLink(level.dimension(), pos.immutable(), player.blockPosition());
        PortalLink first = stack.get(COMPONENT);
        if(first == null){
            stack.set(COMPONENT, clicked);
            sendMessage(player, ChatFormatting.WHITE, "wormhole.portal.link.first");
            return;
        }

        ServerLevel firstLevel = level.getServer().getLevel(first.dimension);
        PortalGroup firstGroup = firstLevel == null ? null : PortalGroupCapability.get(firstLevel).getGroup(first.portal);
        if(firstGroup == null){
            stack.set(COMPONENT, clicked);
            sendMessage(player, ChatFormatting.RED, "wormhole.portal.link.gone");
            return;
        }
        if(firstGroup == group){
            sendMessage(player, ChatFormatting.RED, "wormhole.portal.link.same");
            return;
        }

        // Check both portals first, so either both or neither of them get a target
        boolean addToFirst = !hasTargetTo(firstGroup, group);
        boolean addToSecond = !hasTargetTo(group, firstGroup);
        if(!addToFirst && !addToSecond){
            stack.remove(COMPONENT);
            sendMessage(player, ChatFormatting.WHITE, "wormhole.portal.link.already_linked");
            return;
        }
        PortalGroup fullGroup = addToFirst && !firstGroup.hasTargetSpaceLeft() ? firstGroup : addToSecond && !group.hasTargetSpaceLeft() ? group : null;
        if(fullGroup != null){
            sendMessage(player, ChatFormatting.RED, "wormhole.portal.link.full", fullGroup.getDisplayName());
            return;
        }

        if(addToFirst)
            firstGroup.addTarget(createTarget(group, clicked.player));
        if(addToSecond)
            group.addTarget(createTarget(firstGroup, first.player));
        stack.remove(COMPONENT);
        sendMessage(player, ChatFormatting.WHITE, "wormhole.portal.link.success", firstGroup.getDisplayName(), group.getDisplayName());
    }

    /**
     * Lets the clicked display show the portal which was clicked before.
     */
    public static void clickDisplay(ItemStack stack, Player player, ServerLevel level, PortalDisplayBlockEntity display){
        PortalLink link = stack.get(COMPONENT);
        if(link == null){
            sendMessage(player, ChatFormatting.RED, "wormhole.portal_display.link.no_portal");
            return;
        }
        if(!link.dimension.equals(level.dimension())){
            sendMessage(player, ChatFormatting.RED, "wormhole.portal_display.link.other_dimension");
            return;
        }
        stack.remove(COMPONENT);
        PortalGroup group = PortalGroupCapability.get(level).getGroup(link.portal);
        if(group == null){
            sendMessage(player, ChatFormatting.RED, "wormhole.portal_display.link.gone");
            return;
        }
        display.linkPortal(link.portal);
        sendMessage(player, ChatFormatting.WHITE, "wormhole.portal_display.link.success", group.getDisplayName());
    }

    /**
     * @param names names of portals, these get highlighted
     */
    private static void sendMessage(Player player, ChatFormatting color, String translationKey, Component... names){
        Object[] args = new Object[names.length];
        for(int i = 0; i < names.length; i++)
            args[i] = TextComponents.fromTextComponent(names[i]).color(ChatFormatting.GOLD).get();
        player.displayClientMessage(TextComponents.translation(translationKey, args).color(color).get(), true);
    }

    private static boolean hasTargetTo(PortalGroup group, PortalGroup other){
        List<BlockPos> arrivals = new ArrayList<>();
        for(Direction side : Direction.values()){
            if(other.shape.axis == Direction.Axis.Y ? side.getAxis() != Direction.Axis.Y : side.getAxis() == other.shape.axis){
                arrivals.add(getArrivalPos(other.shape, side, false));
                arrivals.add(getArrivalPos(other.shape, side, true));
            }
        }
        for(int i = 0; i < group.getTotalTargetCapacity(); i++){
            PortalTarget target = group.getTarget(i);
            if(target != null && target.dimension.equals(other.level.dimension()) && arrivals.contains(target.getPos()))
                return true;
        }
        return false;
    }

    private static PortalTarget createTarget(PortalGroup group, BlockPos player){
        PortalShape shape = group.shape;
        // Twice the distance between the player and the center of the portal
        int x = 2 * player.getX() - shape.minCorner.getX() - shape.maxCorner.getX();
        int z = 2 * player.getZ() - shape.minCorner.getZ() - shape.maxCorner.getZ();
        Direction side;
        if(shape.axis == Direction.Axis.X)
            side = x < 0 ? Direction.WEST : Direction.EAST;
        else if(shape.axis == Direction.Axis.Z)
            side = z < 0 ? Direction.NORTH : Direction.SOUTH;
        else{
            // Take the size into account to get the closest side of long portals
            int sizeX = shape.maxCorner.getX() - shape.minCorner.getX() + 1;
            int sizeZ = shape.maxCorner.getZ() - shape.minCorner.getZ() + 1;
            side = Math.abs(x) * sizeZ > Math.abs(z) * sizeX ? x < 0 ? Direction.WEST : Direction.EAST : z < 0 ? Direction.NORTH : Direction.SOUTH;
        }
        return new PortalTarget(group.level, getArrivalPos(shape, side, player.getY() < shape.minCorner.getY()), side.toYRot(), getTargetName(group));
    }

    /**
     * @param side  the side of the portal to arrive at, for flat portals the side of the frame
     * @param below whether to arrive below the portal, only used for flat portals
     */
    private static BlockPos getArrivalPos(PortalShape shape, Direction side, boolean below){
        // Find the middle of the bottom edge, or the middle of the edge at the given side for flat portals
        Direction edge = shape.axis == Direction.Axis.Y ? side : Direction.DOWN;
        int end = shape.area.stream().mapToInt(pos -> getOffset(pos, edge)).max().orElseThrow();
        List<BlockPos> positions = shape.area.stream()
            .filter(pos -> getOffset(pos, edge) == end)
            .sorted(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ))
            .toList();
        BlockPos pos = positions.get(positions.size() / 2).relative(side);
        // On top of the frame, or with enough space for a player underneath it
        return shape.axis == Direction.Axis.Y ? pos.above(below ? -2 : 1) : pos;
    }

    private static int getOffset(BlockPos pos, Direction direction){
        return pos.get(direction.getAxis()) * direction.getAxisDirection().getStep();
    }

    /**
     * The names of targets are plain text, so the default name can't be translated.
     */
    private static String getTargetName(PortalGroup group){
        if(!group.getSettings().name.isEmpty())
            return PortalTarget.limitName(group.getSettings().name);
        BlockPos center = group.getCenterPos();
        String position = center.getX() + ", " + center.getZ();
        String name = "Portal " + position;
        return name.length() > PortalTarget.MAX_NAME_LENGTH ? position : name;
    }
}
