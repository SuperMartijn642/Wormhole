package com.supermartijn642.wormhole;

import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.wormhole.extensions.WormholeLevel;
import com.supermartijn642.wormhole.packet.RemoveGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupStatePacket;
import com.supermartijn642.wormhole.packet.UpdateGroupsPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalShape;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.*;

/**
 * Created 11/9/2020 by SuperMartijn642
 */
public class PortalGroupCapability {

    public static void registerListeners(){
        ServerTickEvents.END_WORLD_TICK.register(PortalGroupCapability::tickLevelCapability);
        if(CommonUtils.getEnvironmentSide().isClient())
            ClientTickEvents.END_WORLD_TICK.register(PortalGroupCapability::tickLevelCapability);
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) -> onJoinWorld(player, destination));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> onRespawn(newPlayer));
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> onJoin(handler.getPlayer()));
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> TeleportHelper.onStartTracking(player, entity));
    }

    public static PortalGroupCapability get(Level level){
        return ((WormholeLevel)level).wormholeGetPortalGroupCapability();
    }

    private static void tickLevelCapability(Level level){
        get(level).tick();
    }

    private static void onJoinWorld(ServerPlayer player, Level level){
        Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(get(level).write()));
    }

    private static void onRespawn(ServerPlayer player){
        Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(get(player.level()).write()));
    }

    private static void onJoin(ServerPlayer player){
        Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(get(player.level()).write()));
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
