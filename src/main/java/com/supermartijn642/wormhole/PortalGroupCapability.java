package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.packet.RemoveGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupPacket;
import com.supermartijn642.wormhole.packet.UpdateGroupStatePacket;
import com.supermartijn642.wormhole.packet.UpdateGroupsPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalShape;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityInject;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.*;

/**
 * Created 11/9/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber
public class PortalGroupCapability {

    @CapabilityInject(PortalGroupCapability.class)
    public static Capability<PortalGroupCapability> CAPABILITY;

    public static void register(){
        CapabilityManager.INSTANCE.register(PortalGroupCapability.class, new Capability.IStorage<PortalGroupCapability>() {
            public NBTTagCompound writeNBT(Capability<PortalGroupCapability> capability, PortalGroupCapability instance, EnumFacing side){
                return instance.write();
            }

            public void readNBT(Capability<PortalGroupCapability> capability, PortalGroupCapability instance, EnumFacing side, NBTBase nbt){
                instance.read(nbt);
            }
        }, () -> new PortalGroupCapability(null));
    }

    @SubscribeEvent
    public static void attachCapabilities(AttachCapabilitiesEvent<World> e){
        World level = e.getObject();

        PortalGroupCapability capability = new PortalGroupCapability(level);
        e.addCapability(new ResourceLocation("wormhole", "portal_groups"), new ICapabilitySerializable<NBTBase>() {
            @Override
            public <T> T getCapability(@Nonnull Capability<T> cap, @Nullable EnumFacing side){
                return cap == CAPABILITY ? CAPABILITY.cast(capability) : null;
            }

            @Override
            public boolean hasCapability(Capability<?> capability, EnumFacing facing){
                return capability == CAPABILITY;
            }

            @Override
            public NBTBase serializeNBT(){
                return CAPABILITY.writeNBT(capability, null);
            }

            @Override
            public void deserializeNBT(NBTBase nbt){
                CAPABILITY.readNBT(capability, null, nbt);
            }
        });
    }

    public static PortalGroupCapability get(World level){
        return level.getCapability(CAPABILITY, null);
    }

    @SubscribeEvent
    public static void onStartTracking(net.minecraftforge.event.entity.player.PlayerEvent.StartTracking e){
        TeleportHelper.onStartTracking((EntityPlayerMP)e.getEntityPlayer(), e.getTarget());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.WorldTickEvent e){
        if(e.phase != TickEvent.Phase.END)
            return;

        tickLevelCapability(e.world);
    }

    public static void tickLevelCapability(World level){
        PortalGroupCapability groups = level.getCapability(CAPABILITY, null);
        if(groups != null)
            groups.tick();
    }

    @SubscribeEvent
    public static void onJoinWorld(PlayerEvent.PlayerChangedDimensionEvent e){
        EntityPlayerMP player = (EntityPlayerMP)e.player;
        PortalGroupCapability groups = player.world.getCapability(CAPABILITY, null);
        if(groups != null)
            Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(groups.write()));
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e){
        EntityPlayerMP player = (EntityPlayerMP)e.player;
        PortalGroupCapability groups = player.world.getCapability(CAPABILITY, null);
        if(groups != null)
            Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(groups.write()));
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent e){
        EntityPlayerMP player = (EntityPlayerMP)e.player;
        PortalGroupCapability groups = player.world.getCapability(CAPABILITY, null);
        if(groups != null)
            Wormhole.CHANNEL.sendToPlayer(player, new UpdateGroupsPacket(groups.write()));
    }

    private final World level;
    private final List<PortalGroup> groups = new ArrayList<>();
    private final Map<BlockPos,PortalGroup> groupsByPosition = new HashMap<>();

    public PortalGroupCapability(World level){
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
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof StabilizerBlockEntity && ((StabilizerBlockEntity)entity).getSettings() != null){
                settings = ((StabilizerBlockEntity)entity).getSettings();
                break;
            }
        }
        group.setSettings(settings);
        if(!this.level.isRemote){
            Wormhole.CHANNEL.sendToDimension(this.level, new UpdateGroupPacket(this.writeGroup(group)));
            group.onFormed();
        }
    }

    public void remove(PortalGroup group){
        this.groups.remove(group);
        group.shape.frame.forEach(this.groupsByPosition::remove);
        group.shape.area.forEach(this.groupsByPosition::remove);
        if(this.level.isRemote)
            return;

        Wormhole.CHANNEL.sendToDimension(this.level, new RemoveGroupPacket(group));
        group.onRemoved();
        // Clients only know the energy of the whole portal, so send the energy of each part
        for(BlockPos pos : group.shape.energyCells){
            if(!this.level.isBlockLoaded(pos))
                continue;
            TileEntity entity = this.level.getTileEntity(pos);
            if(entity instanceof PortalGroupBlockEntity)
                ((PortalGroupBlockEntity)entity).dataChanged();
        }
    }

    public void tick(){
        for(PortalGroup group : this.groups)
            group.canTick = true;
    }

    public void updateGroupState(PortalGroup group){
        if(!this.level.isRemote)
            Wormhole.CHANNEL.sendToDimension(this.level, new UpdateGroupStatePacket(group));
    }

    public PortalGroup getGroup(PortalGroupBlockEntity entity){
        return this.groupsByPosition.get(entity.getPos());
    }

    public PortalGroup getGroup(BlockPos pos){
        return this.groupsByPosition.get(pos);
    }

    public NBTTagCompound write(){
        NBTTagCompound compound = new NBTTagCompound();
        NBTTagCompound groupsTag = new NBTTagCompound();
        for(int i = 0; i < this.groups.size(); i++)
            groupsTag.setTag("groups" + i, this.groups.get(i).write());
        compound.setTag("groups", groupsTag);
        return compound;
    }

    public void read(NBTBase tag){
        if(tag instanceof NBTTagCompound){
            NBTTagCompound compound = (NBTTagCompound)tag;
            this.groups.clear();
            this.groupsByPosition.clear();
            NBTTagCompound groupsTag = compound.getCompoundTag("groups");
            for(String key : groupsTag.getKeySet()){
                PortalGroup group = new PortalGroup(this.level, groupsTag.getCompoundTag(key));
                this.groups.add(group);
                group.shape.frame.forEach(pos -> this.groupsByPosition.put(pos, group));
                group.shape.area.forEach(pos -> this.groupsByPosition.put(pos, group));
            }
        }
    }

    private NBTTagCompound writeGroup(PortalGroup group){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("group", group.write());
        return tag;
    }

    public void readGroup(NBTTagCompound tag){
        if(tag.hasKey("group")){
            PortalGroup group = new PortalGroup(this.level, tag.getCompoundTag("group"));
            PortalGroup oldGroup = this.groupsByPosition.get(group.shape.frame.get(0));
            if(oldGroup != null)
                this.groups.remove(oldGroup);
            this.groups.add(group);
            group.shape.frame.forEach(pos -> this.groupsByPosition.put(pos, group));
            group.shape.area.forEach(pos -> this.groupsByPosition.put(pos, group));
        }
    }
}
