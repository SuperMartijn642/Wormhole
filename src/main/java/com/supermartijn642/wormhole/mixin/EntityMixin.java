package com.supermartijn642.wormhole.mixin;

import com.supermartijn642.wormhole.EntityTripData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Created 23/12/2026 by SuperMartijn642
 */
@Mixin(Entity.class)
public class EntityMixin implements EntityTripData {

    @Unique
    private CompoundTag wormholeTripData = new CompoundTag();

    @Override
    public CompoundTag wormhole$getTripData(){
        return this.wormholeTripData;
    }

    @Inject(method = "saveWithoutId", at = @At("HEAD"))
    private void saveWithoutId(CompoundTag tag, CallbackInfoReturnable<CompoundTag> ci){
        if(!this.wormholeTripData.isEmpty())
            tag.put("wormhole:trip", this.wormholeTripData.copy());
    }

    @Inject(method = "load", at = @At("HEAD"))
    private void load(CompoundTag tag, CallbackInfo ci){
        this.wormholeTripData = tag.getCompound("wormhole:trip").copy();
    }
}
