package com.supermartijn642.wormhole.mixin;

import com.supermartijn642.wormhole.TeleportHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.network.play.ServerPlayNetHandler;
import net.minecraft.util.math.vector.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(ServerPlayNetHandler.class)
public class ServerGamePacketListenerImplMixin {

    @Shadow
    public ServerPlayerEntity player;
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
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ServerPlayerEntity;checkMovementStatistics(DDD)V")
    )
    private void handleMovePlayer(CallbackInfo ci){
        TeleportHelper.onPlayerMovement(this.player, new Vector3d(this.player.getX() - this.lastGoodX, this.player.getY() - this.lastGoodY, this.player.getZ() - this.lastGoodZ));
    }

    @Inject(
        method = "handleMoveVehicle",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/ServerPlayerEntity;checkMovementStatistics(DDD)V")
    )
    private void handleMoveVehicle(CallbackInfo ci){
        Entity vehicle = this.player.getRootVehicle();
        TeleportHelper.onPlayerMovement(this.player, new Vector3d(vehicle.getX() - this.vehicleLastGoodX, vehicle.getY() - this.vehicleLastGoodY, vehicle.getZ() - this.vehicleLastGoodZ));
    }
}
