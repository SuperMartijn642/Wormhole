package com.supermartijn642.wormhole;

import net.minecraft.nbt.CompoundTag;

/**
 * Implemented by every entity, for data about its trips through portals which gets saved along with it.
 * Fabric API doesn't have data attachments in all supported versions.
 * <p>
 * Created 23/12/2026 by SuperMartijn642
 */
public interface EntityTripData {

    CompoundTag wormhole$getTripData();
}
