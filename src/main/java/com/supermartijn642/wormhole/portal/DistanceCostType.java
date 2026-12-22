package com.supermartijn642.wormhole.portal;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public enum DistanceCostType {

    SQUARE_ROOT, LINEAR;

    /**
     * @param distance number of blocks between the portal and its target
     * @return the number the energy cost per distance is multiplied with
     */
    public double apply(double distance){
        return this == SQUARE_ROOT ? Math.sqrt(distance) : distance;
    }
}
