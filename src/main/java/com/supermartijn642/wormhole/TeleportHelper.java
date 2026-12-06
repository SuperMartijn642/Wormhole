package com.supermartijn642.wormhole;

import com.supermartijn642.core.util.teleport.TeleportTarget;
import com.supermartijn642.core.util.teleport.Teleporter;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.LinkedList;
import java.util.List;
import java.util.Optional;

/**
 * Created 12/10/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber
public class TeleportHelper {

    private static final int TELEPORT_COOLDOWN = 2 * 20; // 2 seconds

    private static final List<Runnable> tpQueue = new LinkedList<>();

    public static boolean queTeleport(Entity entity, PortalTarget target){
        if(!canTeleport(entity, target))
            return false;

        Entity lowestEntity = entity.getLowestRidingEntity();
        if(!entity.world.isRemote){
            tpQueue.add(() -> {
                Optional<WorldServer> targetLevel = target.getLevel(lowestEntity.getServer()).filter(WorldServer.class::isInstance).map(WorldServer.class::cast);
                if(targetLevel.isPresent())
                    Teleporter.create(TeleportTarget.dimension(targetLevel.get()).pos(target.getPos()).headRotation(target.yaw, 0)).includePassengers(true, true).resetFallDistance().teleport(lowestEntity);
            });
            markEntityAndPassengers(lowestEntity);
        }
        return true;
    }

    public static boolean canTeleport(Entity entity, PortalTarget target){
        for(Entity passenger : entity.getRecursivePassengers())
            if(passenger instanceof EntityPlayer)
                return false;
        return canTeleportVehicle(entity, target);
    }

    private static boolean canTeleportVehicle(Entity entity, PortalTarget target){
        if(entity.world.isRemote || !target.getLevel(entity.getServer()).isPresent())
            return false;
        if(entity.isPassenger(entity))
            return canTeleportVehicle(entity.getLowestRidingEntity(), target);

        for(Entity rider : entity.getRecursivePassengers()){
            NBTTagCompound tag = rider.getEntityData();
            if(tag.hasKey("wormhole:teleported") && rider.ticksExisted - tag.getLong("wormhole:teleported") >= 0 && rider.ticksExisted - tag.getLong("wormhole:teleported") < TELEPORT_COOLDOWN)
                return false;
        }

        NBTTagCompound tag = entity.getEntityData();
        return !tag.hasKey("wormhole:teleported") || entity.ticksExisted - tag.getLong("wormhole:teleported") < 0 || entity.ticksExisted - tag.getLong("wormhole:teleported") >= TELEPORT_COOLDOWN;
    }

    private static void markEntityAndPassengers(Entity entity){
        entity.getEntityData().setLong("wormhole:teleported", entity.ticksExisted);
        entity.getPassengers().forEach(TeleportHelper::markEntityAndPassengers);
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.ServerTickEvent e){
        if(e.phase == TickEvent.Phase.START){
            tpQueue.forEach(Runnable::run);
            tpQueue.clear();
        }
    }
}
