package com.supermartijn642.wormhole.targetdevice;

import com.supermartijn642.core.item.BaseItem;
import com.supermartijn642.core.item.ItemProperties;
import com.supermartijn642.wormhole.ItemTooltips;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeClient;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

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
    public ItemUseResult interact(ItemStack stack, Player player, InteractionHand hand, Level level){
        if(level.isClientSide)
            WormholeClient.openTargetDeviceScreen(hand, player.blockPosition(), Math.round(player.getYRot() / 90) * 90);
        return ItemUseResult.consume(player.getItemInHand(hand));
    }

    @Override
    public InteractionFeedback interactWithBlockFirst(ItemStack stack, Player player, InteractionHand hand, Level level, BlockPos hitPos, Direction hitSide, Vec3 hitLocation){
        if(player.isSecondaryUseActive() && level.getBlockEntity(hitPos) instanceof PortalDisplayBlockEntity display){
            if(!level.isClientSide())
                PortalLink.clickDisplay(stack, player, (ServerLevel)level, display);
            return InteractionFeedback.SUCCESS;
        }
        PortalGroup group = player.isSecondaryUseActive() ? PortalGroupCapability.get(level).getGroup(hitPos) : null;
        if(group == null)
            return super.interactWithBlockFirst(stack, player, hand, level, hitPos, hitSide, hitLocation);
        if(!level.isClientSide())
            PortalLink.clickPortal(stack, player, (ServerLevel)level, hitPos, group);
        return InteractionFeedback.SUCCESS;
    }

    @Override
    protected void appendItemInformation(ItemStack stack, @Nullable BlockGetter level, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.target_device.info");

        List<PortalTarget> targets = getTargets(stack);
        ItemTooltips.targets(info, targets.size(), getMaxTargetCount(stack));
        for(PortalTarget target : targets){
            int color = PortalTarget.getTextColor(target.color);
            info.accept(new TextComponent(" " + target.name).withStyle(style -> style.withColor(color)));
        }

        PortalLink link = PortalLink.get(stack);
        if(link != null)
            ItemTooltips.description(info, "wormhole.target_device.linking", ItemTooltips.gold(link.portal().toShortString()));

        ItemTooltips.usage(info,
            ItemTooltips.line("wormhole.target_device.usage.save"),
            ItemTooltips.line("wormhole.target_device.usage.link"),
            ItemTooltips.line("wormhole.target_device.usage.display")
        );
    }

    /**
     * @return the targets saved on the device, the list can't be modified
     */
    public static List<PortalTarget> getTargets(ItemStack stack){
        CompoundTag tag = stack.getTag();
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
        CompoundTag tag = stack.getTag();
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
