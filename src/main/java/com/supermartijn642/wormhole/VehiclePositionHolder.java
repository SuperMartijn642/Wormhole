package com.supermartijn642.wormhole;

/**
 * Implemented by the server's play net handler through {@code ServerGamePacketListenerImplMixin}.
 */
public interface VehiclePositionHolder {

    /**
     * Sets the position the server last accepted for the vehicle the player steers.
     */
    void wormholeSetVehiclePosition(double x, double y, double z);
}
