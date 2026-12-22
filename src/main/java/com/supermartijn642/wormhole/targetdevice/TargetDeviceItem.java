package com.supermartijn642.wormhole.targetdevice;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class TargetDeviceItem extends BaseItem {

    public static DataComponentType<List<PortalTarget>> TARGETS = DataComponentType.<List<PortalTarget>>builder()
        .persistent(RecordCodecBuilder.<PortalTarget>create(instance -> instance.group(
            ResourceKey.codec(Registries.DIMENSION).fieldOf("dimension").forGetter(t -> t.dimension),
            Codec.INT.fieldOf("x").forGetter(t -> t.x),
            Codec.INT.fieldOf("y").forGetter(t -> t.y),
            Codec.INT.fieldOf("z").forGetter(t -> t.z),
            Codec.FLOAT.fieldOf("yaw").forGetter(t -> t.yaw),
            Codec.STRING.fieldOf("name").forGetter(t -> t.name),
            DyeColor.CODEC.optionalFieldOf("color").forGetter(t -> Optional.ofNullable(t.color)),
            UUIDUtil.CODEC.optionalFieldOf("id").forGetter(t -> Optional.of(t.id))
        ).apply(instance, (dim, x, y, z, yaw, name, color, id) -> new PortalTarget(id.orElse(null), dim, x, y, z, yaw, name, color.orElse(null)))).listOf())
        .networkSynchronized(StreamCodec.<RegistryFriendlyByteBuf,PortalTarget,UUID,ResourceKey<Level>,BlockPos,Float,String,Optional<DyeColor>>composite(
            UUIDUtil.STREAM_CODEC, t -> t.id,
            ResourceKey.streamCodec(Registries.DIMENSION), t -> t.dimension,
            BlockPos.STREAM_CODEC, t -> new BlockPos(t.x, t.y, t.z),
            ByteBufCodecs.FLOAT, t -> t.yaw,
            ByteBufCodecs.STRING_UTF8, t -> t.name,
            ByteBufCodecs.optional(DyeColor.STREAM_CODEC), t -> Optional.ofNullable(t.color),
            (id, dim, pos, yaw, name, color) -> new PortalTarget(id, dim, pos.getX(), pos.getY(), pos.getZ(), yaw, name, color.orElse(null))
        ).apply(ByteBufCodecs.list()))
        .build();

    private final Supplier<Integer> maxTargetCount;

    public TargetDeviceItem(Supplier<Integer> maxTargetCount){
        super(ItemProperties.create().maxStackSize(1).group(Wormhole.ITEM_GROUP));
        this.maxTargetCount = maxTargetCount;
    }

    @Override
    public ItemUseResult interact(ItemStack stack, Player player, InteractionHand hand, Level level){
        if(level.isClientSide())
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
    protected void appendItemInformation(ItemStack stack, Consumer<Component> info, boolean advanced){
        ItemTooltips.description(info, "wormhole.target_device.info");

        List<PortalTarget> targets = getTargets(stack);
        ItemTooltips.targets(info, targets.size(), getMaxTargetCount(stack));
        for(PortalTarget target : targets){
            int color = PortalTarget.getTextColor(target.color);
            info.accept(Component.literal(" " + target.name).withColor(color));
        }

        PortalLink link = stack.get(PortalLink.COMPONENT);
        if(link != null)
            ItemTooltips.description(info, "wormhole.target_device.linking", ItemTooltips.gold(link.portal().toShortString()));

        ItemTooltips.usage(info,
            ItemTooltips.line("wormhole.target_device.usage.save"),
            ItemTooltips.line("wormhole.target_device.usage.link"),
            ItemTooltips.line("wormhole.target_device.usage.display")
        );
    }

    public static List<PortalTarget> getTargets(ItemStack stack){
        //noinspection DataFlowIssue
        return stack.has(TARGETS) ? Collections.unmodifiableList(stack.get(TARGETS)) : Collections.emptyList();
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
        if(targets == null || targets.isEmpty())
            stack.remove(TARGETS);
        else
            stack.set(TARGETS, targets);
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
