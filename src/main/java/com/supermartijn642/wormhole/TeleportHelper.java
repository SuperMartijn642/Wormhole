package com.supermartijn642.wormhole;

import com.google.common.collect.MapMaker;
import com.supermartijn642.core.util.teleport.TeleportTarget;
import com.supermartijn642.core.util.teleport.Teleporter;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.portal.TravelProblem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.*;

/**
 * Created 12/10/2020 by SuperMartijn642
 */
public class TeleportHelper {

    /**
     * Holds the last game time at which an entity touched a portal since it arrived in one
     */
    private static final String ARRIVED_KEY = "arrived";
    /**
     * Holds the game time of an entity's last trip
     */
    private static final String LAST_TRIP_KEY = "last_trip";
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
     * Last movement each player's client sent, of the player or of the vehicle they steer, the game doesn't keep it
     */
    private static final Map<Player,Vec3> PLAYER_MOVEMENTS = new MapMaker().weakKeys().makeMap();

    static{
        for(BlockPos pos : BlockPos.betweenClosed(-LANDING_RANGE, -LANDING_RANGE, -LANDING_RANGE, LANDING_RANGE, LANDING_RANGE, LANDING_RANGE)){
            if(!pos.equals(BlockPos.ZERO) && pos.distSqr(BlockPos.ZERO) <= LANDING_RANGE * LANDING_RANGE)
                LANDING_OFFSETS.add(pos.immutable());
        }
        LANDING_OFFSETS.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
    }

    /**
     * Teleports the given entity, together with its vehicle and passengers, to the portal's active target at the end of the current tick.
     */
    public static void queTeleport(Entity entity, PortalGroup group){
        PortalTarget target = group.getActiveTarget();
        Entity lowestEntity = entity.getRootVehicle();
        if(target == null || lowestEntity.isRemoved() || QUEUED_ENTITIES.contains(lowestEntity))
            return;

        // Entities have to leave the portal they arrived in first
        List<Entity> entities = lowestEntity.getSelfAndPassengers().toList();
        long gameTime = group.level.getGameTime();
        CompoundTag data = getTripData(entity);
        long timeSinceTrip = gameTime - data.getLong(LAST_TRIP_KEY);
        if(data.contains(LAST_TRIP_KEY) && timeSinceTrip >= 0 && timeSinceTrip <= REPEATED_MOVEMENT_TIME)
            return;
        if(entities.stream().anyMatch(e -> isInsideArrivalPortal(e, gameTime))){
            entities.forEach(e -> getTripData(e).putLong(ARRIVED_KEY, gameTime));
            return;
        }

        // Vehicles only go through once their player does
        for(Entity passenger : entity.getIndirectPassengers()){
            if(passenger instanceof Player)
                return;
        }

        AABB bounds = getBounds(lowestEntity, entities);
        TravelProblem problem = group.getTripProblem(target);
        if(problem == null && group.isTargetBlocked(getWidth(bounds), (float)bounds.getYsize()))
            problem = TravelProblem.TARGET_BLOCKED;
        if(problem != null){
            sendProblem(group, entities, problem);
            return;
        }

        // A player's speed may already be reset at the end of the tick
        Vec3 movement = group.getSettings().keepSpeed ? getExitMovement(lowestEntity, group.shape.axis, target.yaw) : Vec3.ZERO;
        QUEUED_ENTITIES.add(lowestEntity);
        group.level.getServer().tell(new TickTask(0, () -> {
            QUEUED_ENTITIES.remove(lowestEntity);
            teleport(lowestEntity, group, target, movement);
        }));
    }

    private static void teleport(Entity entity, PortalGroup group, PortalTarget target, Vec3 movement){
        // Something may have changed since the teleport was queued, for example because another entity went first
        PortalTarget activeTarget = group.getActiveTarget();
        if(entity.isRemoved() || entity.level != group.level || !group.isActive() || activeTarget == null || !activeTarget.id.equals(target.id))
            return;
        List<Entity> entities = entity.getSelfAndPassengers().toList();
        TravelProblem problem = group.getTripProblem(target);
        if(problem != null){
            sendProblem(group, entities, problem);
            return;
        }

        ServerLevel targetLevel = (ServerLevel)target.getLevel(group.level.getServer()).orElseThrow();
        AABB bounds = getBounds(entity, entities);
        Vec3 landingPos = findLandingPos(targetLevel, target.getPos(), entity, bounds);
        if(landingPos == null){
            group.markTargetBlocked(getWidth(bounds), (float)bounds.getYsize());
            sendProblem(group, entities, TravelProblem.TARGET_BLOCKED);
            return;
        }

        // Entities may be recreated when changing dimensions, so mark them beforehand
        long gameTime = group.level.getGameTime();
        entities.forEach(e -> getTripData(e).putLong(LAST_TRIP_KEY, gameTime));
        if(touchesPortal(targetLevel, bounds.move(landingPos)))
            entities.forEach(e -> getTripData(e).putLong(ARRIVED_KEY, gameTime + ARRIVE_TIME));

        List<ServerPlayer> players = entities.stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).toList();
        // The trip may change the portal, so gather everything beforehand
        TravelEffect effect = new TravelEffect(group, target, entity, bounds);
        Teleporter.Result result = Teleporter.create(TeleportTarget.dimension(targetLevel).pos(landingPos).headRotation(target.yaw, 0)).includePassengers(true, true).resetFallDistance().teleport(entity);
        if(result.succeeded()){
            players.forEach(player -> {
                // Up to 1.19.3 the client is told about getting off for the trip, but not about getting back on
                if(targetLevel == group.level && player.getVehicle() != null)
                    player.connection.send(new ClientboundSetPassengersPacket(player.getVehicle()));
                syncVehicle(player);
            });
            setMovement(result.entity().after(), movement, gameTime);
            effect.play(targetLevel, landingPos);
            for(ServerPlayer player : players){
                WormholeAdvancements.TRIP.award(player);
                if(targetLevel != group.level)
                    WormholeAdvancements.OTHER_DIMENSION.award(player);
            }
            group.onTeleported(target);
        }else
            entities.forEach(e -> {
                getTripData(e).remove(LAST_TRIP_KEY);
                getTripData(e).remove(ARRIVED_KEY);
            });
    }

    public static void onPlayerMovement(Player player, Vec3 movement){
        PLAYER_MOVEMENTS.put(player, movement);
    }

    private static Vec3 getKnownMovement(Entity entity){
        // The server doesn't simulate players and the vehicles they steer, so their delta movement says nothing
        Entity steering = entity instanceof Player ? entity : entity.getControllingPassenger();
        return steering instanceof Player && entity.isAlive() ? PLAYER_MOVEMENTS.getOrDefault(steering, Vec3.ZERO) : entity.getDeltaMovement();
    }

    /**
     * @return the entity's current speed in the direction the target faces
     */
    private static Vec3 getExitMovement(Entity entity, Direction.Axis portalAxis, float yaw){
        Vec3 movement = getKnownMovement(entity);
        // Entities fall into flat portals, so that speed should be turned as well
        double speed = portalAxis == Direction.Axis.Y ? movement.length() : movement.horizontalDistance();
        return Vec3.directionFromRotation(0, yaw).scale(speed).add(0, portalAxis == Direction.Axis.Y ? 0 : movement.y, 0);
    }

    private static void setMovement(Entity entity, Vec3 movement, long gameTime){
        // The client of the player steering a vehicle decides its movement, the server would reset it and send that to the player
        if(entity.getControllingPassenger() instanceof ServerPlayer player){
            VEHICLE_MOVEMENTS.put(entity, new VehicleMovement(movement, gameTime + VEHICLE_LOAD_TIME));
            player.connection.send(new ClientboundSetEntityMotionPacket(entity.getId(), movement));
            return;
        }
        if(movement.lengthSqr() <= 1.0E-4)
            return;
        entity.setDeltaMovement(movement);
        entity.hasImpulse = true;
        if(entity instanceof ServerPlayer)
            ((ServerPlayer)entity).connection.send(new ClientboundSetEntityMotionPacket(entity));
    }

    /**
     * After a far trip the client gets the vehicle again, without its movement and possibly at its position from before the trip.
     */
    static void onStartTracking(ServerPlayer player, Entity entity){
        if(entity.getControllingPassenger() != player)
            return;
        VehicleMovement movement = VEHICLE_MOVEMENTS.get(entity);
        if(movement == null)
            return;
        long gameTime = entity.level.getGameTime();
        if(gameTime > movement.endTime){
            VEHICLE_MOVEMENTS.remove(entity);
            return;
        }
        // The client may get the vehicle more than once in the first few ticks
        VEHICLE_MOVEMENTS.put(entity, new VehicleMovement(movement.movement, Math.min(movement.endTime, gameTime + VEHICLE_RELOAD_TIME)));
        player.connection.send(new ClientboundMoveVehiclePacket(entity));
        player.connection.send(new ClientboundSetEntityMotionPacket(entity.getId(), movement.movement));
    }

    /**
     * Moves the vehicle a player steers on their client. The client decides where that vehicle is, so it would move the vehicle back otherwise.
     */
    private static void syncVehicle(ServerPlayer player){
        Entity vehicle = player.getRootVehicle();
        if(vehicle == player || vehicle.getControllingPassenger() != player)
            return;
        // After a far trip the client gets the vehicle again at its last synced position, which would be the position from before the trip
        vehicle.hasImpulse = true;
        player.connection.send(new ClientboundMoveVehiclePacket(vehicle));
        // Movement of the vehicle is ignored until the client confirms this, so anything it sent before the trip has no effect
        player.connection.teleport(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(), EnumSet.of(ClientboundPlayerPositionPacket.RelativeArgument.Y_ROT, ClientboundPlayerPositionPacket.RelativeArgument.X_ROT));
        // The server already stored the vehicle's position for this tick, and compares the client's next movement to it
        player.connection.vehicleFirstGoodX = player.connection.vehicleLastGoodX = vehicle.getX();
        player.connection.vehicleFirstGoodY = player.connection.vehicleLastGoodY = vehicle.getY();
        player.connection.vehicleFirstGoodZ = player.connection.vehicleLastGoodZ = vehicle.getZ();
    }

    private static boolean isInsideArrivalPortal(Entity entity, long gameTime){
        // Use the game time, since an entity's tick count starts over when it changes dimensions
        CompoundTag data = getTripData(entity);
        long time = gameTime - data.getLong(ARRIVED_KEY);
        return data.contains(ARRIVED_KEY) && time >= -ARRIVE_TIME && time <= LEAVE_TIME;
    }

    private static CompoundTag getTripData(Entity entity){
        return ((EntityTripData)entity).wormhole$getTripData();
    }

    private static void sendProblem(PortalGroup group, List<Entity> entities, TravelProblem problem){
        for(Entity entity : entities){
            if(entity instanceof Player)
                group.sendProblem((Player)entity, problem);
        }
    }

    /**
     * @return the space the entities take up, relative to the position of the lowest entity
     */
    private static AABB getBounds(Entity lowestEntity, List<Entity> entities){
        AABB bounds = lowestEntity.getBoundingBox();
        for(Entity entity : entities)
            bounds = bounds.minmax(entity.getBoundingBox());
        // Passengers may stick out below their vehicle, for example in a boat
        return bounds.setMinY(lowestEntity.getBoundingBox().minY).move(lowestEntity.position().reverse());
    }

    private static float getWidth(AABB bounds){
        return (float)Math.max(bounds.getXsize(), bounds.getZsize());
    }

    /**
     * Finds the spot where an entity ends up. The target itself is used whenever the entity fits there, otherwise the
     * closest spot nearby which has a floor.
     * @param bounds space the entity takes up, relative to its position
     * @return the position for the entity, or {@code null} if there's no free spot
     */
    private static Vec3 findLandingPos(ServerLevel level, BlockPos target, Entity entity, AABB bounds){
        Vec3 landingPos = getLandingPos(level, target);
        // Tall blocks may leave enough space, for example a ladder or an open door
        if(landingPos == null)
            landingPos = new Vec3(target.getX() + 0.5, target.getY() + 0.1, target.getZ() + 0.5);
        if(noBlockCollision(level, entity, bounds.move(landingPos)))
            return landingPos;

        for(BlockPos offset : LANDING_OFFSETS){
            BlockPos pos = target.offset(offset);
            if(!level.isInWorldBounds(pos))
                continue;
            landingPos = getLandingPos(level, pos);
            if(landingPos == null)
                continue;
            AABB box = bounds.move(landingPos);
            if(level.getWorldBorder().isWithinBounds(box) && noBlockCollision(level, entity, box) && !noBlockCollision(level, entity, box.move(0, -0.2, 0)) && isSafe(level, box))
                return landingPos;
        }
        return null;
    }

    /**
     * @return whether no blocks are in the way, entities and the world border are ignored
     */
    private static boolean noBlockCollision(ServerLevel level, Entity entity, AABB box){
        for(VoxelShape shape : level.getBlockCollisions(entity, box)){
            if(!shape.isEmpty())
                return false;
        }
        return true;
    }

    /**
     * @return the center of the given block on top of anything low in it, like a slab or a carpet, or {@code null} if the block is filled
     */
    private static Vec3 getLandingPos(ServerLevel level, BlockPos pos){
        VoxelShape shape = level.getBlockState(pos).getCollisionShape(level, pos);
        VoxelShape shapeBelow = level.getBlockState(pos.below()).getCollisionShape(level, pos.below());
        double height = Math.max(
            shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y),
            shapeBelow.isEmpty() ? 0 : shapeBelow.max(Direction.Axis.Y) - 1
        );
        return height >= 1 ? null : new Vec3(pos.getX() + 0.5, pos.getY() + Math.max(0.1, height + 0.01), pos.getZ() + 0.5);
    }

    private static boolean isSafe(ServerLevel level, AABB box){
        if(touchesPortal(level, box))
            return false;
        for(BlockPos pos : blocksIn(box.expandTowards(0, -0.2, 0))){
            if(WalkNodeEvaluator.isBurningBlock(level.getBlockState(pos)))
                return false;
        }
        return true;
    }

    private static boolean touchesPortal(ServerLevel level, AABB box){
        for(BlockPos pos : blocksIn(box)){
            if(level.getBlockState(pos).getBlock() instanceof PortalBlock)
                return true;
        }
        return false;
    }

    /**
     * @return all blocks which the box touches
     */
    private static Iterable<BlockPos> blocksIn(AABB box){
        return BlockPos.betweenClosed(new BlockPos(box.minX, box.minY, box.minZ), new BlockPos(box.maxX, box.maxY, box.maxZ));
    }

    private record VehicleMovement(Vec3 movement, long endTime) {
    }
}
