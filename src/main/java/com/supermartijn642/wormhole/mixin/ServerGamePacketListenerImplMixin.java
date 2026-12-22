package com.supermartijn642.wormhole.mixin;

import com.supermartijn642.wormhole.TeleportHelper;
import com.supermartijn642.wormhole.VehiclePositionHolder;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(NetHandlerPlayServer.class)
public class ServerGamePacketListenerImplMixin implements VehiclePositionHolder {

    @Shadow
    public EntityPlayerMP player;
    @Shadow
    private double lastGoodX;
    @Shadow
    private double lastGoodY;
    @Shadow
    private double lastGoodZ;
    // The vehicle's first good position
    @Shadow
    private double lowestRiddenX;
    @Shadow
    private double lowestRiddenY;
    @Shadow
    private double lowestRiddenZ;
    // The vehicle's last good position
    @Shadow
    private double lowestRiddenX1;
    @Shadow
    private double lowestRiddenY1;
    @Shadow
    private double lowestRiddenZ1;

    @Inject(
        method = "processPlayer",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;addMovementStat(DDD)V")
    )
    private void processPlayer(CallbackInfo ci){
        TeleportHelper.onPlayerMovement(this.player, new Vec3d(this.player.posX - this.lastGoodX, this.player.posY - this.lastGoodY, this.player.posZ - this.lastGoodZ));
    }

    @Inject(
        method = "processVehicleMove",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;addMovementStat(DDD)V")
    )
    private void processVehicleMove(CallbackInfo ci){
        Entity vehicle = this.player.getLowestRidingEntity();
        TeleportHelper.onPlayerMovement(this.player, new Vec3d(vehicle.posX - this.lowestRiddenX1, vehicle.posY - this.lowestRiddenY1, vehicle.posZ - this.lowestRiddenZ1));
    }

    @Override
    public void wormholeSetVehiclePosition(double x, double y, double z){
        this.lowestRiddenX = this.lowestRiddenX1 = x;
        this.lowestRiddenY = this.lowestRiddenY1 = y;
        this.lowestRiddenZ = this.lowestRiddenZ1 = z;
    }
}
