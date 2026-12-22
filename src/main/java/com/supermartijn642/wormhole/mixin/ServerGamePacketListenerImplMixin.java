package com.supermartijn642.wormhole.mixin;

import com.supermartijn642.wormhole.TeleportHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {

    @Shadow
    public ServerPlayer player;
    @Shadow
    private double lastGoodX;
    @Shadow
    private double lastGoodY;
    @Shadow
    private double lastGoodZ;
    @Shadow
    private double vehicleLastGoodX;
    @Shadow
    private double vehicleLastGoodY;
    @Shadow
    private double vehicleLastGoodZ;

    @Inject(
        method = "handleMovePlayer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V")
    )
    private void handleMovePlayer(CallbackInfo ci){
        TeleportHelper.onPlayerMovement(this.player, new Vec3(this.player.getX() - this.lastGoodX, this.player.getY() - this.lastGoodY, this.player.getZ() - this.lastGoodZ));
    }

    @Inject(
        method = "handleMoveVehicle",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;checkMovementStatistics(DDD)V")
    )
    private void handleMoveVehicle(CallbackInfo ci){
        Entity vehicle = this.player.getRootVehicle();
        TeleportHelper.onPlayerMovement(this.player, new Vec3(vehicle.getX() - this.vehicleLastGoodX, vehicle.getY() - this.vehicleLastGoodY, vehicle.getZ() - this.vehicleLastGoodZ));
    }
}
