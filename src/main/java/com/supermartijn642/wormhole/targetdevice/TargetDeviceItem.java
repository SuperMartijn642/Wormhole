package com.supermartijn642.wormhole.targetdevice;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.core.item.BaseItem;
import com.supermartijn642.core.item.ItemProperties;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DyeColor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.World;
import net.minecraft.world.server.ServerWorld;

import javax.annotation.Nullable;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class TargetDeviceItem extends BaseItem {

    private final Supplier<Integer> maxTargetCount;

    public TargetDeviceItem(Supplier<Integer> maxTargetCount){
        super(ItemProperties.create().maxStackSize(1).group(Wormhole.ITEM_GROUP));
        this.maxTargetCount = maxTargetCount;
    }

    @Override
    public ItemUseResult interact(ItemStack stack, PlayerEntity player, Hand hand, World level){
        if(level.isClientSide)
            WormholeClient.openTargetDeviceScreen(hand, player.getCommandSenderBlockPosition(), Math.round(player.yRot / 90) * 90);
        return ItemUseResult.consume(player.getItemInHand(hand));
    }

    @Override
    public InteractionFeedback interactWithBlockFirst(ItemStack stack, PlayerEntity player, Hand hand, World level, BlockPos hitPos, Direction hitSide, Vec3d hitLocation){
        TileEntity entity = player.isSneaking() ? level.getBlockEntity(hitPos) : null;
        if(entity instanceof PortalDisplayBlockEntity){
            if(!level.isClientSide())
                PortalLink.clickDisplay(stack, player, (ServerWorld)level, (PortalDisplayBlockEntity)entity);
            return InteractionFeedback.SUCCESS;
        }
        PortalGroup group = player.isSneaking() ? PortalGroupCapability.get(level).getGroup(hitPos) : null;
        if(group == null)
            return super.interactWithBlockFirst(stack, player, hand, level, hitPos, hitSide, hitLocation);
        if(!level.isClientSide())
            PortalLink.clickPortal(stack, player, (ServerWorld)level, hitPos, group);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    public InteractionFeedback interactWithBlock(ItemStack stack, PlayerEntity player, Hand hand, World level, BlockPos hitPos, Direction hitSide, Vec3d hitLocation){
        // Forge 1.14.4 only calls onItemUseFirst on the server, without this the client would also open the screen
        return this.interactWithBlockFirst(stack, player, hand, level, hitPos, hitSide, hitLocation);
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable IBlockReader level, Consumer<ITextComponent> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.target_device.info");

        List<PortalTarget> targets = getTargets(stack);
        ItemTooltips.targets(info, targets.size(), getMaxTargetCount(stack));
        for(PortalTarget target : targets)
            info.accept(TextComponents.string(" " + target.name).color(getTooltipColor(target.color)).get());

        PortalLink link = PortalLink.get(stack);
        if(link != null){
            BlockPos portal = link.portal();
            ItemTooltips.description(info, "wormhole.target_device.linking", ItemTooltips.gold(portal.getX() + ", " + portal.getY() + ", " + portal.getZ()));
        }

        ItemTooltips.usage(info,
            ItemTooltips.line("wormhole.target_device.usage.save"),
            ItemTooltips.line("wormhole.target_device.usage.link"),
            ItemTooltips.line("wormhole.target_device.usage.display")
        );
    }

    /**
     * @return the text color closest to the given target color, item tooltips can't use arbitrary colors
     */
    private static TextFormatting getTooltipColor(DyeColor color){
        if(color == null)
            return TextFormatting.WHITE;
        switch(color){
            case ORANGE:
            case BROWN:
                return TextFormatting.GOLD;
            case MAGENTA:
            case PINK:
                return TextFormatting.LIGHT_PURPLE;
            case LIGHT_BLUE:
                return TextFormatting.AQUA;
            case YELLOW:
                return TextFormatting.YELLOW;
            case LIME:
                return TextFormatting.GREEN;
            case GRAY:
            case BLACK:
                return TextFormatting.DARK_GRAY;
            case LIGHT_GRAY:
                return TextFormatting.GRAY;
            case CYAN:
                return TextFormatting.DARK_AQUA;
            case PURPLE:
                return TextFormatting.DARK_PURPLE;
            case BLUE:
                return TextFormatting.BLUE;
            case GREEN:
                return TextFormatting.DARK_GREEN;
            case RED:
                return TextFormatting.RED;
            default:
                return TextFormatting.WHITE;
        }
    }

    /**
     * @return the targets saved on the device, the list can't be modified
     */
    public static List<PortalTarget> getTargets(ItemStack stack){
        CompoundNBT tag = stack.getTag();
        if(tag == null)
            return Collections.emptyList();

        if(tag.contains("target")){
            // Devices from old versions saved a single target
            PortalTarget target = PortalTarget.read(tag.getCompound("target"));
            stack.removeTagKey("target");
            if(target != null)
                setTargets(stack, Collections.singletonList(target));
            tag = stack.getTag();
            if(tag == null)
                return Collections.emptyList();
        }

        int count = tag.getInt("targetCount");
        List<PortalTarget> targets = new ArrayList<>(count);
        for(int i = 0; i < count; i++){
            PortalTarget target = PortalTarget.read(tag.getCompound("target" + i));
            if(target != null)
                targets.add(target);
        }
        return Collections.unmodifiableList(targets);
    }

    /**
     * @return index of the target with the given id, or {@code -1} if the device doesn't have it
     */
    public static int getTargetIndex(ItemStack stack, UUID id){
        List<PortalTarget> targets = getTargets(stack);
        for(int i = 0; i < targets.size(); i++){
            if(targets.get(i).id.equals(id))
                return i;
        }
        return -1;
    }

    public static void setTargets(ItemStack stack, List<PortalTarget> targets){
        // Only remove the targets, the item's name and selected portal are stored in the same tag
        CompoundNBT tag = stack.getTag();
        int oldCount = tag == null ? 0 : tag.getInt("targetCount");
        for(int i = 0; i < oldCount; i++)
            stack.removeTagKey("target" + i);
        stack.removeTagKey("targetCount");
        if(targets == null || targets.isEmpty())
            return;

        tag = stack.getOrCreateTag();
        tag.putInt("targetCount", targets.size());
        for(int i = 0; i < targets.size(); i++)
            tag.put("target" + i, targets.get(i).write());
    }

    public static void addTarget(ItemStack stack, PortalTarget target){
        List<PortalTarget> list = new ArrayList<>(getTargets(stack));
        list.add(target);
        setTargets(stack, list);
    }

    public static void removeTarget(ItemStack stack, int index){
        if(index < 0)
            return;
        List<PortalTarget> list = getTargets(stack);
        if(index >= list.size())
            return;
        list = new ArrayList<>(list);
        list.remove(index);
        setTargets(stack, list);
    }

    /**
     * @param before the target ends up in front of the target which has this index now
     */
    public static void moveTarget(ItemStack stack, int index, int before){
        List<PortalTarget> list = getTargets(stack);
        if(index < 0 || index >= list.size() || before < 0 || before > list.size())
            return;
        int newIndex = before > index ? before - 1 : before;
        if(newIndex == index)
            return;
        list = new ArrayList<>(list);
        list.add(newIndex, list.remove(index));
        setTargets(stack, list);
    }

    /**
     * @param color the new color, {@code null} for random
     */
    public static void changeTargetColor(ItemStack stack, int index, DyeColor color){
        List<PortalTarget> list = getTargets(stack);
        if(index < 0 || index >= list.size())
            return;
        list = new ArrayList<>(list);
        list.set(index, list.get(index).withColor(color));
        setTargets(stack, list);
    }

    public static void changeTargetName(ItemStack stack, int index, String name){
        if(index < 0)
            return;
        List<PortalTarget> list = getTargets(stack);
        if(index >= list.size())
            return;
        list = new ArrayList<>(list);
        list.set(index, list.get(index).withName(name));
        setTargets(stack, list);
    }

    public static int getMaxTargetCount(ItemStack stack){
        return stack.getItem() instanceof TargetDeviceItem ? ((TargetDeviceItem)stack.getItem()).maxTargetCount.get() : -1;
    }
}
