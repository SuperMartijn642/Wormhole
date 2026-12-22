package com.supermartijn642.wormhole;

import com.supermartijn642.configlib.api.ConfigBuilders;
import com.supermartijn642.configlib.api.IConfigBuilder;
import com.supermartijn642.wormhole.portal.DistanceCostType;
import com.supermartijn642.wormhole.portaldisplay.DisplayScreen;

import java.util.function.Supplier;

/**
 * Created 10/8/2020 by SuperMartijn642
 */
public class WormholeConfig {

    /**
     * Highest number of targets a single block can be configured to store
     */
    public static final int MAX_TARGET_CAPACITY = 20;

    //  -- power --
    // idle = idlePowerDrain + portal size * sizePowerDrain
    // teleport = travelPowerDrain + distanceCostType(target distance) * distancePowerDrain, or travelPowerDrain + dimensionPowerDrain

    public static final Supplier<Boolean> requireCorners;
    public static final Supplier<Integer> maxPortalSize;
    public static final Supplier<Boolean> allowInterdimensionalTravel;
    public static final Supplier<Integer> maxDisplaySize;
    public static final Supplier<Boolean> requireDimensionalCore;

    public static final Supplier<Integer> basicDeviceTargetCount;
    public static final Supplier<Integer> advancedDeviceTargetCount;

    public static final Supplier<Boolean> requirePower;
    public static final Supplier<Integer> idlePowerDrain;
    public static final Supplier<Double> sizePowerDrain;
    public static final Supplier<Integer> travelPowerDrain;
    public static final Supplier<DistanceCostType> distanceCostType;
    public static final Supplier<Double> distancePowerDrain;
    public static final Supplier<Integer> dimensionPowerDrain;

    public static final Supplier<Integer> stabilizerEnergyCapacity;
    public static final Supplier<Integer> basicEnergyCellCapacity;
    public static final Supplier<Integer> advancedEnergyCellCapacity;

    public static final Supplier<Integer> stabilizerTargetCapacity;
    public static final Supplier<Integer> basicTargetCellCapacity;
    public static final Supplier<Integer> advancedTargetCellCapacity;

    public static final Supplier<Integer> coalGeneratorPower;
    public static final Supplier<Integer> coalGeneratorCapacity;
    public static final Supplier<Integer> coalGeneratorRange;
    public static final Supplier<Integer> enderGeneratorPower;
    public static final Supplier<Integer> enderGeneratorEnergyPerPearl;
    public static final Supplier<Integer> enderGeneratorCapacity;
    public static final Supplier<Integer> enderGeneratorRange;

    static{
        IConfigBuilder builder = ConfigBuilders.newTomlConfig("wormhole", null, false);

        builder.push("General");
        requireCorners = builder.comment("If true, a portal will require frame blocks at its corners. Previously build portals won't be affected.").define("requireCorners", false);
        maxPortalSize = builder.comment("How big can the area inside a portal be? Higher numbers can impact performance when activating a portal. Previously build portals won't be affected.").define("maxPortalSize", 400, 1, 2000);
        allowInterdimensionalTravel = builder.comment("Can portals be opened to targets in other dimensions?").define("allowInterdimensionalTravel", true);
        requireDimensionalCore = builder.comment("Does a portal need a dimensional core to open to targets in other dimensions? Portals made before version 1.2.0 don't need one until their frame is broken.").define("requireDimensionalCore", true);
        maxDisplaySize = builder.comment("How many blocks wide and high can merged portal displays be? Displays which are already merged won't be affected.").define("maxDisplaySize", 16, 1, DisplayScreen.MAX_SIZE);
        builder.pop();

        builder.push("Target Devices");
        basicDeviceTargetCount = builder.comment("The maximum number of targets that can be stored in the basic target definition device.").define("basicDeviceTargetCount", 1, 1, 10);
        advancedDeviceTargetCount = builder.comment("The maximum number of targets that can be stored in the advanced target definition device.").define("advancedDeviceTargetCount", 5, 1, 10);
        builder.pop();

        builder.push("Power Consumption");
        builder.categoryComment("Power consumption will be calculated as follows:\n" +
            "Idle power drain = idlePowerDrain + portal size * sizePowerDrain\n" +
            "Interdimensional teleport power drain = travelPowerDrain + dimensionPowerDrain\n" +
            "Same dimension teleport power drain = travelPowerDrain + (target distance)^(1/2) * distancePowerDrain\n" +
            "With 'distanceCostType' set to linear, the last one becomes travelPowerDrain + (target distance) * distancePowerDrain");
        requirePower = builder.comment("If false, a portal will not require power.").define("requirePower", true);
        idlePowerDrain = builder.comment("How much power will a portal drain per tick when idle?").define("idlePowerDrain", 1, 0, 1000000);
        sizePowerDrain = builder.comment("How much idle power does the portal drain per block of its size?").define("sizePowerDrain", 0.25, 0, 1000000d);
        travelPowerDrain = builder.comment("How much power will be drained when an entity is teleported?").define("travelPowerDrain", 100, 0, 1000000);
        distanceCostType = builder.comment("Does the power drained for the distance grow with the square root of the distance, or linearly with the distance?").define("distanceCostType", DistanceCostType.SQUARE_ROOT);
        distancePowerDrain = builder.comment("How much energy is drained when an entity is teleported multiplied by the distance?").define("distancePowerDrain", 0.5, 0, 1000000d);
        dimensionPowerDrain = builder.comment("How much energy is drained when an entity is teleported to another dimension?").define("dimensionPowerDrain", 400, 0, 1000000);
        builder.pop();

        builder.push("Energy Cells");
        stabilizerEnergyCapacity = builder.comment("The amount of energy the portal stabilizer can store.").define("stabilizerEnergyCapacity", 5000, 1, 1000000);
        basicEnergyCellCapacity = builder.comment("The amount of energy the basic energy cell can store.").define("basicEnergyCellCapacity", 10000, 1, 1000000);
        advancedEnergyCellCapacity = builder.comment("The amount of energy the advanced energy cell can store.").define("advancedEnergyCellCapacity", 25000, 1, 1000000);
        builder.pop();

        builder.push("Target Cells");
        stabilizerTargetCapacity = builder.comment("The number of targets the portal stabilizer can store.").define("stabilizerTargetCapacity", 1, 1, MAX_TARGET_CAPACITY);
        basicTargetCellCapacity = builder.comment("The number of targets the basic target cell can store.").define("basicTargetCellCapacity", 4, 1, MAX_TARGET_CAPACITY);
        advancedTargetCellCapacity = builder.comment("The number of targets the advanced target cell can store.").define("advancedTargetCellCapacity", 8, 1, MAX_TARGET_CAPACITY);
        builder.pop();

        builder.push("Generators");
        coalGeneratorPower = builder.comment("How much energy does the coal generator generate per tick?").define("coalGeneratorPower", 10, 1, 1000000);
        coalGeneratorCapacity = builder.comment("How much energy can the coal generator store?").define("coalGeneratorCapacity", 5000, 1, 1000000);
        coalGeneratorRange = builder.comment("How many blocks away can the coal generator charge portals and machines?").define("coalGeneratorRange", 2, 1, 4);
        enderGeneratorPower = builder.comment("How much energy does the ender generator generate per tick?").define("enderGeneratorPower", 40, 1, 1000000);
        enderGeneratorEnergyPerPearl = builder.comment("How much energy does the ender generator get from one ender pearl?").define("enderGeneratorEnergyPerPearl", 40000, 1, 1000000000);
        enderGeneratorCapacity = builder.comment("How much energy can the ender generator store?").define("enderGeneratorCapacity", 20000, 1, 1000000);
        enderGeneratorRange = builder.comment("How many blocks away can the ender generator charge portals and machines?").define("enderGeneratorRange", 2, 1, 4);
        builder.pop();

        builder.build();
    }
}
