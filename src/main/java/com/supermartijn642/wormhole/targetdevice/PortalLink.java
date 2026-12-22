package com.supermartijn642.wormhole.targetdevice;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalShape;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlockEntity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.Constants;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * The first of two portals which will get each other as target, or the portal which a display will show.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public final class PortalLink {

    /**
     * Key under which the link is stored in the item's tag
     */
    public static final String TAG = "portalLink";

    private final int dimension;
    private final BlockPos portal;
    private final BlockPos player;

    /**
     * @param portal position of any part of the portal
     * @param player where the player stood when they clicked the portal, travellers arrive on this side
     */
    public PortalLink(int dimension, BlockPos portal, BlockPos player){
        this.dimension = dimension;
        this.portal = portal;
        this.player = player;
    }

    public int dimension(){
        return this.dimension;
    }

    public BlockPos portal(){
        return this.portal;
    }

    public BlockPos player(){
        return this.player;
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof PortalLink))
            return false;
        PortalLink other = (PortalLink)o;
        return this.dimension == other.dimension && this.portal.equals(other.portal) && this.player.equals(other.player);
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.dimension, this.portal, this.player);
    }

    /**
     * @return the link stored on the item, or {@code null} if it doesn't have one
     */
    public static PortalLink get(ItemStack stack){
        NBTTagCompound tag = stack.getSubCompound(TAG);
        if(tag == null || !tag.hasKey("dimension", Constants.NBT.TAG_INT) || !DimensionManager.isDimensionRegistered(tag.getInteger("dimension")))
            return null;
        return new PortalLink(tag.getInteger("dimension"), NBTUtil.getPosFromTag(tag.getCompoundTag("portal")), NBTUtil.getPosFromTag(tag.getCompoundTag("player")));
    }

    private void save(ItemStack stack){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setInteger("dimension", this.dimension);
        tag.setTag("portal", NBTUtil.createPosTag(this.portal));
        tag.setTag("player", NBTUtil.createPosTag(this.player));
        stack.setTagInfo(TAG, tag);
    }

    /**
     * Remembers the clicked portal, or links it with the portal which was clicked before.
     */
    public static void clickPortal(ItemStack stack, EntityPlayer player, WorldServer level, BlockPos pos, PortalGroup group){
        PortalLink clicked = new PortalLink(level.provider.getDimension(), pos.toImmutable(), new BlockPos(player));
        PortalLink first = get(stack);
        if(first == null){
            clicked.save(stack);
            sendMessage(player, TextFormatting.WHITE, "wormhole.portal.link.first");
            return;
        }

        MinecraftServer server = level.getMinecraftServer();
        WorldServer firstLevel = server.getWorld(first.dimension);
        PortalGroup firstGroup = firstLevel == null ? null : PortalGroupCapability.get(firstLevel).getGroup(first.portal);
        if(firstGroup == null){
            clicked.save(stack);
            sendMessage(player, TextFormatting.RED, "wormhole.portal.link.gone");
            return;
        }
        if(firstGroup == group){
            sendMessage(player, TextFormatting.RED, "wormhole.portal.link.same");
            return;
        }

        // Check both portals first, so either both or neither of them get a target
        boolean addToFirst = !hasTargetTo(firstGroup, group);
        boolean addToSecond = !hasTargetTo(group, firstGroup);
        if(!addToFirst && !addToSecond){
            TargetDeviceItem.removeTag(stack, TAG);
            sendMessage(player, TextFormatting.WHITE, "wormhole.portal.link.already_linked");
            return;
        }
        PortalGroup fullGroup = addToFirst && !firstGroup.hasTargetSpaceLeft() ? firstGroup : addToSecond && !group.hasTargetSpaceLeft() ? group : null;
        if(fullGroup != null){
            sendMessage(player, TextFormatting.RED, "wormhole.portal.link.full", fullGroup.getDisplayName());
            return;
        }

        if(addToFirst)
            firstGroup.addTarget(createTarget(group, clicked.player));
        if(addToSecond)
            group.addTarget(createTarget(firstGroup, first.player));
        TargetDeviceItem.removeTag(stack, TAG);
        sendMessage(player, TextFormatting.WHITE, "wormhole.portal.link.success", firstGroup.getDisplayName(), group.getDisplayName());
    }

    /**
     * Lets the clicked display show the portal which was clicked before.
     */
    public static void clickDisplay(ItemStack stack, EntityPlayer player, WorldServer level, PortalDisplayBlockEntity display){
        PortalLink link = get(stack);
        if(link == null){
            sendMessage(player, TextFormatting.RED, "wormhole.portal_display.link.no_portal");
            return;
        }
        if(link.dimension != level.provider.getDimension()){
            sendMessage(player, TextFormatting.RED, "wormhole.portal_display.link.other_dimension");
            return;
        }
        TargetDeviceItem.removeTag(stack, TAG);
        PortalGroup group = PortalGroupCapability.get(level).getGroup(link.portal);
        if(group == null){
            sendMessage(player, TextFormatting.RED, "wormhole.portal_display.link.gone");
            return;
        }
        display.linkPortal(link.portal);
        sendMessage(player, TextFormatting.WHITE, "wormhole.portal_display.link.success", group.getDisplayName());
    }

    /**
     * @param names names of portals, these get highlighted
     */
    private static void sendMessage(EntityPlayer player, TextFormatting color, String translationKey, ITextComponent... names){
        Object[] args = new Object[names.length];
        for(int i = 0; i < names.length; i++)
            args[i] = TextComponents.fromTextComponent(names[i]).color(TextFormatting.GOLD).get();
        player.sendStatusMessage(TextComponents.translation(translationKey, args).color(color).get(), true);
    }

    private static boolean hasTargetTo(PortalGroup group, PortalGroup other){
        List<BlockPos> arrivals = new ArrayList<>();
        for(EnumFacing side : EnumFacing.values()){
            if(other.shape.axis == EnumFacing.Axis.Y ? side.getAxis() != EnumFacing.Axis.Y : side.getAxis() == other.shape.axis){
                arrivals.add(getArrivalPos(other.shape, side, false));
                arrivals.add(getArrivalPos(other.shape, side, true));
            }
        }
        for(int i = 0; i < group.getTotalTargetCapacity(); i++){
            PortalTarget target = group.getTarget(i);
            if(target != null && target.dimensionId == other.level.provider.getDimension() && arrivals.contains(target.getPos()))
                return true;
        }
        return false;
    }

    private static PortalTarget createTarget(PortalGroup group, BlockPos player){
        PortalShape shape = group.shape;
        // Twice the distance between the player and the center of the portal
        int x = 2 * player.getX() - shape.minCorner.getX() - shape.maxCorner.getX();
        int z = 2 * player.getZ() - shape.minCorner.getZ() - shape.maxCorner.getZ();
        EnumFacing side;
        if(shape.axis == EnumFacing.Axis.X)
            side = x < 0 ? EnumFacing.WEST : EnumFacing.EAST;
        else if(shape.axis == EnumFacing.Axis.Z)
            side = z < 0 ? EnumFacing.NORTH : EnumFacing.SOUTH;
        else{
            // Take the size into account to get the closest side of long portals
            int sizeX = shape.maxCorner.getX() - shape.minCorner.getX() + 1;
            int sizeZ = shape.maxCorner.getZ() - shape.minCorner.getZ() + 1;
            side = Math.abs(x) * sizeZ > Math.abs(z) * sizeX ? x < 0 ? EnumFacing.WEST : EnumFacing.EAST : z < 0 ? EnumFacing.NORTH : EnumFacing.SOUTH;
        }
        return new PortalTarget(group.level, getArrivalPos(shape, side, player.getY() < shape.minCorner.getY()), side.getHorizontalAngle(), getTargetName(group));
    }

    /**
     * @param side  the side of the portal to arrive at, for flat portals the side of the frame
     * @param below whether to arrive below the portal, only used for flat portals
     */
    private static BlockPos getArrivalPos(PortalShape shape, EnumFacing side, boolean below){
        // Find the middle of the bottom edge, or the middle of the edge at the given side for flat portals
        EnumFacing edge = shape.axis == EnumFacing.Axis.Y ? side : EnumFacing.DOWN;
        int end = shape.area.stream().mapToInt(pos -> getOffset(pos, edge)).max().getAsInt();
        List<BlockPos> positions = shape.area.stream()
            .filter(pos -> getOffset(pos, edge) == end)
            .sorted(Comparator.<BlockPos>comparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ))
            .collect(Collectors.toList());
        BlockPos pos = positions.get(positions.size() / 2).offset(side);
        // On top of the frame, or with enough space for a player underneath it
        return shape.axis == EnumFacing.Axis.Y ? pos.up(below ? -2 : 1) : pos;
    }

    private static int getOffset(BlockPos pos, EnumFacing direction){
        int coordinate = direction.getAxis() == EnumFacing.Axis.X ? pos.getX() : direction.getAxis() == EnumFacing.Axis.Y ? pos.getY() : pos.getZ();
        return coordinate * direction.getAxisDirection().getOffset();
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
