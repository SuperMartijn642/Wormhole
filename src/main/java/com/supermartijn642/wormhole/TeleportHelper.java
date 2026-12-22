package com.supermartijn642.wormhole;

import com.google.common.collect.MapMaker;
import com.supermartijn642.core.util.teleport.TeleportTarget;
import com.supermartijn642.core.util.teleport.Teleporter;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portal.TravelProblem;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.play.server.SPacketEntityVelocity;
import net.minecraft.network.play.server.SPacketMoveVehicle;
import net.minecraft.network.play.server.SPacketPlayerPosLook;
import net.minecraft.network.play.server.SPacketSetPassengers;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Created 12/10/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber
public class TeleportHelper {

    /**
     * Holds the last game time at which an entity touched a portal since it arrived in one
     */
    private static final String ARRIVED_KEY = "wormhole:arrived";
    /**
     * Holds the game time of an entity's last trip
     */
    private static final String LAST_TRIP_KEY = "wormhole:last_trip";
    /**
     * Items lying still only check for blocks every 4 ticks, until then they repeat their last movement from before the trip
     */
    private static final int REPEATED_MOVEMENT_TIME = 3;
    /**
     * Number of ticks without touching a portal after which an entity has left it, not every entity checks for blocks each tick
     */
    private static final int LEAVE_TIME = 5;
    /**
     * Number of ticks an entity gets to touch the portal it arrived in, since it may take a while for a player to load in
     */
    private static final int ARRIVE_TIME = 10 * 20;
    /**
     * How many blocks from the target to look for a free spot
     */
    private static final int LANDING_RANGE = 3;
    private static final List<BlockPos> LANDING_OFFSETS = new ArrayList<>();
    /**
     * Number of ticks a player gets to load in the vehicle they traveled with
     */
    private static final int VEHICLE_LOAD_TIME = 10 * 20;
    /**
     * Number of ticks after a vehicle got loaded in during which it may be loaded in again
     */
    private static final int VEHICLE_RELOAD_TIME = 20;
    /**
     * Movement of vehicles steered by a player, for when the player loads in the vehicle again after a trip
     */
    private static final Map<Entity,VehicleMovement> VEHICLE_MOVEMENTS = new MapMaker().weakKeys().makeMap();
    /**
     * Entities which will be teleported at the end of the current tick
     */
    private static final Set<Entity> QUEUED_ENTITIES = Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());
    /**
     * The teleports to run at the end of the current tick
     */
    private static final List<Runnable> QUEUE = new ArrayList<>();
    /**
     * Last movement each player's client sent, of the player or of the vehicle they steer, the game doesn't keep it
     */
    private static final Map<EntityPlayer,Vec3d> PLAYER_MOVEMENTS = new MapMaker().weakKeys().makeMap();

    static{
        for(BlockPos pos : BlockPos.getAllInBox(new BlockPos(-LANDING_RANGE, -LANDING_RANGE, -LANDING_RANGE), new BlockPos(LANDING_RANGE, LANDING_RANGE, LANDING_RANGE))){
            if(!pos.equals(BlockPos.ORIGIN) && pos.distanceSq(BlockPos.ORIGIN) <= LANDING_RANGE * LANDING_RANGE)
                LANDING_OFFSETS.add(pos.toImmutable());
        }
        LANDING_OFFSETS.sort(Comparator.comparingDouble(pos -> pos.distanceSq(BlockPos.ORIGIN)));
    }

    /**
     * Teleports the given entity, together with its vehicle and passengers, to the portal's active target at the end of the current tick.
     */
    public static void queTeleport(Entity entity, PortalGroup group){
        PortalTarget target = group.getActiveTarget();
        Entity lowestEntity = entity.getLowestRidingEntity();
        if(target == null || lowestEntity.isDead || QUEUED_ENTITIES.contains(lowestEntity))
            return;

        // Entities have to leave the portal they arrived in first
        List<Entity> entities = getSelfAndPassengers(lowestEntity);
        long gameTime = group.level.getTotalWorldTime();
        NBTTagCompound data = entity.getEntityData();
        long timeSinceTrip = gameTime - data.getLong(LAST_TRIP_KEY);
        if(data.hasKey(LAST_TRIP_KEY) && timeSinceTrip >= 0 && timeSinceTrip <= REPEATED_MOVEMENT_TIME)
            return;
        if(entities.stream().anyMatch(e -> isInsideArrivalPortal(e, gameTime))){
            entities.forEach(e -> e.getEntityData().setLong(ARRIVED_KEY, gameTime));
            return;
        }

        // Vehicles only go through once their player does
        for(Entity passenger : entity.getRecursivePassengers()){
            if(passenger instanceof EntityPlayer)
                return;
        }

        AxisAlignedBB bounds = getBounds(lowestEntity, entities);
        TravelProblem problem = group.getTripProblem(target);
        if(problem == null && group.isTargetBlocked(getWidth(bounds), getHeight(bounds)))
            problem = TravelProblem.TARGET_BLOCKED;
        if(problem != null){
            sendProblem(group, entities, problem);
            return;
        }

        // A player's speed may already be reset at the end of the tick
        Vec3d movement = group.getSettings().keepSpeed ? getExitMovement(lowestEntity, group.shape.axis, target.yaw) : Vec3d.ZERO;
        QUEUED_ENTITIES.add(lowestEntity);
        QUEUE.add(() -> {
            QUEUED_ENTITIES.remove(lowestEntity);
            teleport(lowestEntity, group, target, movement);
        });
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent e){
        if(e.phase != TickEvent.Phase.END || QUEUE.isEmpty())
            return;

        List<Runnable> teleports = new ArrayList<>(QUEUE);
        QUEUE.clear();
        teleports.forEach(Runnable::run);
    }

    private static void teleport(Entity entity, PortalGroup group, PortalTarget target, Vec3d movement){
        // Something may have changed since the teleport was queued, for example because another entity went first
        PortalTarget activeTarget = group.getActiveTarget();
        if(entity.isDead || entity.world != group.level || !group.isActive() || activeTarget == null || !activeTarget.id.equals(target.id))
            return;
        List<Entity> entities = getSelfAndPassengers(entity);
        TravelProblem problem = group.getTripProblem(target);
        if(problem != null){
            sendProblem(group, entities, problem);
            return;
        }

        WorldServer targetLevel = (WorldServer)target.getLevel(group.level.getMinecraftServer()).get();
        AxisAlignedBB bounds = getBounds(entity, entities);
        Vec3d landingPos = findLandingPos(targetLevel, target.getPos(), entity, bounds);
        if(landingPos == null){
            group.markTargetBlocked(getWidth(bounds), getHeight(bounds));
            sendProblem(group, entities, TravelProblem.TARGET_BLOCKED);
            return;
        }

        // Entities may be recreated when changing dimensions, so mark them beforehand
        long gameTime = group.level.getTotalWorldTime();
        entities.forEach(e -> e.getEntityData().setLong(LAST_TRIP_KEY, gameTime));
        if(touchesPortal(targetLevel, bounds.offset(landingPos)))
            entities.forEach(e -> e.getEntityData().setLong(ARRIVED_KEY, gameTime + ARRIVE_TIME));

        List<EntityPlayerMP> players = entities.stream().filter(EntityPlayerMP.class::isInstance).map(EntityPlayerMP.class::cast).collect(Collectors.toList());
        // The trip may change the portal, so gather everything beforehand
        TravelEffect effect = new TravelEffect(group, target, entity, bounds);
        Teleporter.Result result = Teleporter.create(TeleportTarget.dimension(targetLevel).pos(landingPos).headRotation(target.yaw, 0)).includePassengers(true, true).resetFallDistance().teleport(entity);
        if(result.succeeded()){
            players.forEach(player -> syncVehicle(player, targetLevel == group.level));
            setMovement(result.entity().after(), movement, gameTime);
            effect.play(targetLevel, landingPos);
            for(EntityPlayerMP player : players){
                WormholeAdvancements.TRIP.award(player);
                if(targetLevel != group.level)
                    WormholeAdvancements.OTHER_DIMENSION.award(player);
            }
            group.onTeleported(target);
        }else
            entities.forEach(e -> {
                e.getEntityData().removeTag(LAST_TRIP_KEY);
                e.getEntityData().removeTag(ARRIVED_KEY);
            });
    }

    public static void onPlayerMovement(EntityPlayer player, Vec3d movement){
        PLAYER_MOVEMENTS.put(player, movement);
    }

    private static Vec3d getKnownMovement(Entity entity){
        // The server doesn't simulate players and the vehicles they steer, so their motion says nothing
        Entity steering = entity instanceof EntityPlayer ? entity : entity.getControllingPassenger();
        return steering instanceof EntityPlayer && entity.isEntityAlive() ? PLAYER_MOVEMENTS.getOrDefault(steering, Vec3d.ZERO) : new Vec3d(entity.motionX, entity.motionY, entity.motionZ);
    }

    /**
     * @return the entity's current speed in the direction the target faces
     */
    private static Vec3d getExitMovement(Entity entity, EnumFacing.Axis portalAxis, float yaw){
        Vec3d movement = getKnownMovement(entity);
        // Entities fall into flat portals, so that speed should be turned as well
        double speed = portalAxis == EnumFacing.Axis.Y ? movement.lengthVector() : Math.sqrt(movement.x * movement.x + movement.z * movement.z);
        return Vec3d.fromPitchYaw(0, yaw).scale(speed).addVector(0, portalAxis == EnumFacing.Axis.Y ? 0 : movement.y, 0);
    }

    private static void setMovement(Entity entity, Vec3d movement, long gameTime){
        // The client of the player steering a vehicle decides its movement, the server would reset it and send that to the player
        if(entity.getControllingPassenger() instanceof EntityPlayerMP){
            EntityPlayerMP player = (EntityPlayerMP)entity.getControllingPassenger();
            VEHICLE_MOVEMENTS.put(entity, new VehicleMovement(movement, gameTime + VEHICLE_LOAD_TIME));
            player.connection.sendPacket(new SPacketEntityVelocity(entity.getEntityId(), movement.x, movement.y, movement.z));
            // The teleport marked the vehicle's speed as changed, which would send the server's empty speed to the player after this
            entity.velocityChanged = false;
            return;
        }
        if(movement.lengthSquared() <= 1.0E-4)
            return;
        entity.motionX = movement.x;
        entity.motionY = movement.y;
        entity.motionZ = movement.z;
        entity.isAirBorne = true;
        if(entity instanceof EntityPlayerMP)
            ((EntityPlayerMP)entity).connection.sendPacket(new SPacketEntityVelocity(entity));
        else
            entity.velocityChanged = true;
    }

    /**
     * After a far trip the client gets the vehicle again, without its movement and possibly at its position from before the trip.
     */
    static void onStartTracking(EntityPlayerMP player, Entity entity){
        if(entity.getControllingPassenger() != player)
            return;
        VehicleMovement movement = VEHICLE_MOVEMENTS.get(entity);
        if(movement == null)
            return;
        long gameTime = entity.world.getTotalWorldTime();
        if(gameTime > movement.endTime()){
            VEHICLE_MOVEMENTS.remove(entity);
            return;
        }
        // The client may get the vehicle more than once in the first few ticks
        VEHICLE_MOVEMENTS.put(entity, new VehicleMovement(movement.movement(), Math.min(movement.endTime(), gameTime + VEHICLE_RELOAD_TIME)));
        player.connection.sendPacket(new SPacketMoveVehicle(entity));
        player.connection.sendPacket(new SPacketEntityVelocity(entity.getEntityId(), movement.movement().x, movement.movement().y, movement.movement().z));
    }

    /**
     * Tells a player's client who's on their vehicle, and moves the vehicle they steer there. The client decides where that
     * vehicle is, so it would move the vehicle back otherwise.
     * @param sameLevel whether the player stayed in the same dimension
     */
    private static void syncVehicle(EntityPlayerMP player, boolean sameLevel){
        Entity vehicle = player.getLowestRidingEntity();
        boolean steering = vehicle != player && vehicle.getControllingPassenger() == player;
        if(steering){
            // After a far trip the client gets the vehicle again at its last synced position, which would be the position from before the trip
            vehicle.isAirBorne = true;
            // The rotations are relative, so the player keeps looking the same way
            player.connection.setPlayerLocation(player.posX, player.posY, player.posZ, 0, 0, EnumSet.of(SPacketPlayerPosLook.EnumFlags.Y_ROT, SPacketPlayerPosLook.EnumFlags.X_ROT));
        }
        // The client isn't told about the player getting off and back on during the trip, so this comes after the positions above
        if(sameLevel && player.getRidingEntity() != null)
            player.connection.sendPacket(new SPacketSetPassengers(player.getRidingEntity()));
        if(steering){
            player.connection.sendPacket(new SPacketMoveVehicle(vehicle));
            // The server already stored the vehicle's position for this tick, and compares the client's next movement to it
            ((VehiclePositionHolder)player.connection).wormholeSetVehiclePosition(vehicle.posX, vehicle.posY, vehicle.posZ);
        }
    }

    private static boolean isInsideArrivalPortal(Entity entity, long gameTime){
        // Use the game time, since an entity's tick count starts over when it changes dimensions
        NBTTagCompound data = entity.getEntityData();
        long time = gameTime - data.getLong(ARRIVED_KEY);
        return data.hasKey(ARRIVED_KEY) && time >= -ARRIVE_TIME && time <= LEAVE_TIME;
    }

    private static void sendProblem(PortalGroup group, List<Entity> entities, TravelProblem problem){
        for(Entity entity : entities){
            if(entity instanceof EntityPlayer)
                group.sendProblem((EntityPlayer)entity, problem);
        }
    }

    private static List<Entity> getSelfAndPassengers(Entity entity){
        List<Entity> entities = new ArrayList<>();
        entities.add(entity);
        entities.addAll(entity.getRecursivePassengers());
        return entities;
    }

    /**
     * @return the space the entities take up, relative to the position of the lowest entity
     */
    private static AxisAlignedBB getBounds(Entity lowestEntity, List<Entity> entities){
        AxisAlignedBB bounds = lowestEntity.getEntityBoundingBox();
        for(Entity entity : entities)
            bounds = bounds.union(entity.getEntityBoundingBox());
        // Passengers may stick out below their vehicle, for example in a boat
        AxisAlignedBB above = new AxisAlignedBB(bounds.minX, lowestEntity.getEntityBoundingBox().minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ);
        return above.offset(-lowestEntity.posX, -lowestEntity.posY, -lowestEntity.posZ);
    }

    private static float getWidth(AxisAlignedBB bounds){
        return (float)Math.max(bounds.maxX - bounds.minX, bounds.maxZ - bounds.minZ);
    }

    private static float getHeight(AxisAlignedBB bounds){
        return (float)(bounds.maxY - bounds.minY);
    }

    /**
     * Finds the spot where an entity ends up. The target itself is used whenever the entity fits there, otherwise the
     * closest spot nearby which has a floor.
     * @param bounds space the entity takes up, relative to its position
     * @return the position for the entity, or {@code null} if there's no free spot
     */
    private static Vec3d findLandingPos(WorldServer level, BlockPos target, Entity entity, AxisAlignedBB bounds){
        Vec3d landingPos = getLandingPos(level, target, entity);
        // Tall blocks may leave enough space, for example a ladder or an open door
        if(landingPos == null)
            landingPos = new Vec3d(target.getX() + 0.5, target.getY() + 0.1, target.getZ() + 0.5);
        if(noBlockCollision(level, entity, bounds.offset(landingPos)))
            return landingPos;

        for(BlockPos offset : LANDING_OFFSETS){
            BlockPos pos = target.add(offset);
            if(level.isOutsideBuildHeight(pos))
                continue;
            landingPos = getLandingPos(level, pos, entity);
            if(landingPos == null)
                continue;
            AxisAlignedBB box = bounds.offset(landingPos);
            if(level.getWorldBorder().contains(box) && noBlockCollision(level, entity, box) && !noBlockCollision(level, entity, box.offset(0, -0.2, 0)) && isSafe(level, box))
                return landingPos;
        }
        return null;
    }

    /**
     * @return whether no blocks are in the way, entities and the world border are ignored
     */
    private static boolean noBlockCollision(WorldServer level, Entity entity, AxisAlignedBB box){
        List<AxisAlignedBB> collisions = new ArrayList<>();
        // Blocks below may stick out of their own space, like fences. Getting the block states also loads the chunks.
        for(BlockPos pos : blocksIn(box.expand(0, -1, 0))){
            level.getBlockState(pos).addCollisionBoxToList(level, pos, box, collisions, entity, false);
            if(!collisions.isEmpty())
                return false;
        }
        return true;
    }

    /**
     * @return the center of the given block on top of anything low in it, like a slab or a carpet, or {@code null} if the block is filled
     */
    private static Vec3d getLandingPos(WorldServer level, BlockPos pos, Entity entity){
        double height = Math.max(getCollisionHeight(level, pos, entity), getCollisionHeight(level, pos.down(), entity) - 1);
        return height >= 1 ? null : new Vec3d(pos.getX() + 0.5, pos.getY() + Math.max(0.1, height + 0.01), pos.getZ() + 0.5);
    }

    /**
     * @return how far the block's collision reaches above the bottom of its space, {@code 0} if it has no collision
     */
    private static double getCollisionHeight(WorldServer level, BlockPos pos, Entity entity){
        IBlockState state = level.getBlockState(pos);
        List<AxisAlignedBB> boxes = new ArrayList<>();
        // Include the space above, some blocks are taller than a full block
        state.addCollisionBoxToList(level, pos, new AxisAlignedBB(pos).expand(0, 1, 0), boxes, entity, false);
        double height = 0;
        for(AxisAlignedBB box : boxes)
            height = Math.max(height, box.maxY - pos.getY());
        return height;
    }

    private static boolean isSafe(WorldServer level, AxisAlignedBB box){
        if(touchesPortal(level, box))
            return false;
        for(BlockPos pos : blocksIn(box.expand(0, -0.2, 0))){
            if(isBurningBlock(level.getBlockState(pos)))
                return false;
        }
        return true;
    }

    /**
     * The game keeps its own version of this to itself
     */
    private static boolean isBurningBlock(IBlockState state){
        return state.getBlock() == Blocks.FIRE || state.getBlock() == Blocks.LAVA || state.getBlock() == Blocks.FLOWING_LAVA || state.getBlock() == Blocks.MAGMA;
    }

    private static boolean touchesPortal(WorldServer level, AxisAlignedBB box){
        for(BlockPos pos : blocksIn(box)){
            if(level.getBlockState(pos).getBlock() instanceof PortalBlock)
                return true;
        }
        return false;
    }

    /**
     * @return all blocks which the box touches
     */
    private static Iterable<BlockPos> blocksIn(AxisAlignedBB box){
        return BlockPos.getAllInBox(new BlockPos(box.minX, box.minY, box.minZ), new BlockPos(box.maxX, box.maxY, box.maxZ));
    }

    private static final class VehicleMovement {

        private final Vec3d movement;
        private final long endTime;

        private VehicleMovement(Vec3d movement, long endTime){
            this.movement = movement;
            this.endTime = endTime;
        }

        public Vec3d movement(){
            return this.movement;
        }

        public long endTime(){
            return this.endTime;
        }

        @Override
        public boolean equals(Object o){
            if(this == o)
                return true;
            if(!(o instanceof VehicleMovement))
                return false;
            VehicleMovement other = (VehicleMovement)o;
            return this.endTime == other.endTime && Objects.equals(this.movement, other.movement);
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.movement, this.endTime);
        }
    }
}
