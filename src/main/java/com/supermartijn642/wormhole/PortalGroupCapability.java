package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.packet.RemoveGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupStatePacket;
import com.supermartijn642.wormhole.packet.UpdateGroupsPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

/**
 * Created 11/9/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber(bus = Mod.EventBusSubscriber.Bus.FORGE)
public class PortalGroupCapability {

    public static Capability<PortalGroupCapability> CAPABILITY = CapabilityManager.get(new CapabilityToken<>() {
    }, ResourceLocation.fromNamespaceAndPath("wormhole", "portal_group_capability"));

    @SubscribeEvent
    public static void attachCapabilities(AttachCapabilitiesEvent<Level> e){
        Level level = e.getObject();

        LazyOptional<PortalGroupCapability> capability = LazyOptional.of(() -> new PortalGroupCapability(level));
        e.addCapability(ResourceLocation.fromNamespaceAndPath("wormhole", "portal_groups"), new ICapabilitySerializable<Tag>() {
            @Nonnull
            @Override
            public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side){
                return cap == CAPABILITY ? capability.cast() : LazyOptional.empty();
            }

            @Override
            public Tag serializeNBT(HolderLookup.Provider provider){
                return capability.map(PortalGroupCapability::write).orElse(null);
            }

            @Override
            public void deserializeNBT(HolderLookup.Provider provider, Tag tag){
                capability.ifPresent(portalGroupCapability -> portalGroupCapability.read(tag));
            }
        });
        e.addListener(capability::invalidate);
    }

    public static PortalGroupCapability get(Level level){
        return level.getCapability(CAPABILITY).orElse(null);
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking e){
        TeleportHelper.onStartTracking((ServerPlayer)e.getEntity(), e.getTarget());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent e){
        if(e.phase != TickEvent.Phase.END)
            return;

        tickLevelCapability(e.level);
    }

    public static void tickLevelCapability(Level level){
        level.getCapability(CAPABILITY).ifPresent(PortalGroupCapability::tick);
    }

    @SubscribeEvent
    public static void onJoinWorld(PlayerEvent.PlayerChangedDimensionEvent e){
        ServerPlayer player = (ServerPlayer)e.getEntity();
        player.level().getCapability(CAPABILITY).ifPresent(groups ->
            Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(groups.write()))
        );
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e){
        ServerPlayer player = (ServerPlayer)e.getEntity();
        player.level().getCapability(CAPABILITY).ifPresent(groups ->
            Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(groups.write()))
        );
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent e){
        ServerPlayer player = (ServerPlayer)e.getEntity();
        player.level().getCapability(CAPABILITY).ifPresent(groups ->
            Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(groups.write()))
        );
    }

    private final Level level;
    private final List<PortalGroup> groups = new ArrayList<>();
    private final Map<BlockPos,PortalGroup> groupsByPosition = new HashMap<>();

    public PortalGroupCapability(Level level){
        this.level = level;
    }

    public void add(PortalShape shape){
        PortalGroup group = new PortalGroup(this.level, shape);
        this.groups.add(group);
        group.shape.frame.forEach(pos -> this.groupsByPosition.put(pos, group));
        group.shape.area.forEach(pos -> this.groupsByPosition.put(pos, group));

        // The first stabilizer with settings decides
        PortalSettings settings = PortalSettings.DEFAULT;
        for(BlockPos pos : shape.stabilizers){
            if(this.level.getBlockEntity(pos) instanceof StabilizerBlockEntity stabilizer && stabilizer.getSettings() != null){
                settings = stabilizer.getSettings();
                break;
            }
        }
        group.setSettings(settings);
        if(!this.level.isClientSide()){
            Wormhole.CHANNEL.sendToDimension(this.level, new UpdateGroupPacket(this.writeGroup(group)));
            group.onFormed();
        }
    }

    public void remove(PortalGroup group){
        this.groups.remove(group);
        group.shape.frame.forEach(this.groupsByPosition::remove);
        group.shape.area.forEach(this.groupsByPosition::remove);
        if(this.level.isClientSide())
            return;

        Wormhole.CHANNEL.sendToDimension(this.level, new RemoveGroupPacket(group));
        group.onRemoved();
        // Clients only know the energy of the whole portal, so send the energy of each part
        for(BlockPos pos : group.shape.energyCells){
            if(this.level.isLoaded(pos) && this.level.getBlockEntity(pos) instanceof PortalGroupBlockEntity entity)
                entity.dataChanged();
        }
    }

    public void tick(){
        for(PortalGroup group : this.groups)
            group.canTick = true;
    }

    public void updateGroupState(PortalGroup group){
        if(!this.level.isClientSide())
            Wormhole.CHANNEL.sendToDimension(this.level, new UpdateGroupStatePacket(group));
    }

    public PortalGroup getGroup(PortalGroupBlockEntity entity){
        return this.groupsByPosition.get(entity.getBlockPos());
    }

    public PortalGroup getGroup(BlockPos pos){
        return this.groupsByPosition.get(pos);
    }

    public CompoundTag write(){
        CompoundTag compound = new CompoundTag();
        CompoundTag groupsTag = new CompoundTag();
        for(int i = 0; i < this.groups.size(); i++)
            groupsTag.put("groups" + i, this.groups.get(i).write());
        compound.put("groups", groupsTag);
        return compound;
    }

    public void read(Tag tag){
        if(tag instanceof CompoundTag compound){
            this.groups.clear();
            this.groupsByPosition.clear();
            CompoundTag groupsTag = compound.getCompoundOrEmpty("groups");
            for(String key : groupsTag.keySet()){
                PortalGroup group = new PortalGroup(this.level, groupsTag.getCompoundOrEmpty(key));
                this.groups.add(group);
                group.shape.frame.forEach(pos -> this.groupsByPosition.put(pos, group));
                group.shape.area.forEach(pos -> this.groupsByPosition.put(pos, group));
            }
        }
    }

    private CompoundTag writeGroup(PortalGroup group){
        CompoundTag tag = new CompoundTag();
        tag.put("group", group.write());
        return tag;
    }

    public void readGroup(CompoundTag tag){
        tag.getCompound("group").ifPresent(data -> {
            PortalGroup group = new PortalGroup(this.level, data);
            PortalGroup oldGroup = this.groupsByPosition.get(group.shape.frame.get(0));
            if(oldGroup != null)
                this.groups.remove(oldGroup);
            this.groups.add(group);
            group.shape.frame.forEach(pos -> this.groupsByPosition.put(pos, group));
            group.shape.area.forEach(pos -> this.groupsByPosition.put(pos, group));
        });
    }
}
