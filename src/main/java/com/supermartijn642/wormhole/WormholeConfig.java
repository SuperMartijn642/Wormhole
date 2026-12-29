package com.supermartijn642.wormhole;

import com.supermartijn642.papyrus.api.ConfigSide;
import com.supermartijn642.papyrus.api.ConfigValue;
import com.supermartijn642.papyrus.api.Papyrus;
import com.supermartijn642.papyrus.api.builder.ConfigBuilder;
import com.supermartijn642.papyrus.api.condition.Condition;
import com.supermartijn642.wormhole.portal.DistanceCostType;
import com.supermartijn642.wormhole.portal.DistanceCostValueType;
import com.supermartijn642.wormhole.portaldisplay.DisplayScreen;
import com.supermartijn642.wormhole.preview.WormholePreviews;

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

    public static final ConfigValue<Integer> maxPortalSize;
    public static final ConfigValue<Boolean> requireCorners;
    public static final ConfigValue<Boolean> allowInterdimensionalTravel;
    public static final ConfigValue<Boolean> requireDimensionalCore;
    public static final ConfigValue<Integer> maxDisplaySize;

    public static final ConfigValue<Boolean> requirePower;
    public static final ConfigValue<Integer> idlePowerDrain;
    public static final ConfigValue<Double> sizePowerDrain;
    public static final ConfigValue<Integer> travelPowerDrain;
    public static final ConfigValue<DistanceCostType> distanceCostType;
    public static final ConfigValue<Double> distancePowerDrain;
    public static final ConfigValue<Integer> dimensionPowerDrain;

    public static final ConfigValue<Integer> stabilizerEnergyCapacity;
    public static final ConfigValue<Integer> basicEnergyCellCapacity;
    public static final ConfigValue<Integer> advancedEnergyCellCapacity;

    public static final ConfigValue<Integer> basicDeviceTargetCount;
    public static final ConfigValue<Integer> advancedDeviceTargetCount;
    public static final ConfigValue<Integer> stabilizerTargetCapacity;
    public static final ConfigValue<Integer> basicTargetCellCapacity;
    public static final ConfigValue<Integer> advancedTargetCellCapacity;

    public static final ConfigValue<Integer> coalGeneratorPower;
    public static final ConfigValue<Integer> coalGeneratorCapacity;
    public static final ConfigValue<Integer> coalGeneratorRange;
    public static final ConfigValue<Integer> enderGeneratorPower;
    public static final ConfigValue<Integer> enderGeneratorEnergyPerPearl;
    public static final ConfigValue<Integer> enderGeneratorCapacity;
    public static final ConfigValue<Integer> enderGeneratorRange;

    static{
        ConfigBuilder builder = Papyrus.builder("wormhole", ConfigSide.COMMON);

        // The previews must be lambdas rather than method references, so their classes don't get loaded on dedicated servers
        builder.push("portals").comment("How large portals and displays can be and where portals can go.").icon(() -> Wormhole.portal_frame).perWorld();
        maxPortalSize = builder.intValue("maxPortalSize").range(1, 2000).defaultValue(400).live().migrateFrom("General.maxPortalSize")
            .comment("The largest number of blocks inside a portal. Large portals can cause lag when they are activated. Portals built before a change keep working.")
            .preview(context -> WormholePreviews.largestPortal(context));
        requireCorners = builder.booleanValue("requireCorners").defaultValue(false).live().migrateFrom("General.requireCorners")
            .comment("Whether a portal only works with its corners filled in. When this is off, corners are optional: they can be left out, and still become part of the portal when they are there.")
            .preview(context -> WormholePreviews.corners(context));
        allowInterdimensionalTravel = builder.booleanValue("allowInterdimensionalTravel").defaultValue(true).live().migrateFrom("General.allowInterdimensionalTravel")
            .comment("Whether portals can go to targets in another dimension.");
        requireDimensionalCore = builder.booleanValue("requireDimensionalCore").defaultValue(true).live().migrateFrom("General.requireDimensionalCore")
            .comment("Whether a portal needs a dimensional core to go to another dimension. Portals made before version 1.2.0 don't need one until their frame is broken.")
            .condition(Condition.value(allowInterdimensionalTravel))
            .preview(context -> WormholePreviews.dimensionalCore(context));
        maxDisplaySize = builder.intValue("maxDisplaySize").range(1, DisplayScreen.MAX_SIZE).defaultValue(16).live().migrateFrom("General.maxDisplaySize")
            .comment("How many blocks wide and high merged portal displays can be. Displays merged before a change stay as they are.")
            .preview(context -> WormholePreviews.largestDisplay(context));
        builder.pop();

        builder.push("power").comment("A portal pays energy every tick while it is open and for every teleport. Teleports cost more over a longer distance or to another dimension.").icon(() -> Wormhole.portal_stabilizer).perWorld()
            .preview(context -> WormholePreviews.teleportCost(context));
        requirePower = builder.booleanValue("requirePower").defaultValue(true).live().migrateFrom("Power Consumption.requirePower")
            .comment("Whether portals use energy to stay open and to teleport.")
            .preview(context -> WormholePreviews.openPortal(context));
        Condition powerRequired = Condition.value(requirePower);
        idlePowerDrain = builder.intValue("idlePowerDrain").range(0, 1000000).defaultValue(1).live().migrateFrom("Power Consumption.idlePowerDrain")
            .comment("How much energy per tick an open portal uses, whatever its size.")
            .condition(powerRequired)
            .preview(context -> WormholePreviews.openPortal(context));
        sizePowerDrain = builder.doubleValue("sizePowerDrain").range(0, 1000000).defaultValue(0.25).live().migrateFrom("Power Consumption.sizePowerDrain")
            .comment("How much extra energy per tick an open portal uses for each block inside it.")
            .condition(powerRequired)
            .preview(context -> WormholePreviews.openPortal(context));
        travelPowerDrain = builder.intValue("travelPowerDrain").range(0, 1000000).defaultValue(100).live().migrateFrom("Power Consumption.travelPowerDrain")
            .comment("How much energy every teleport uses, whatever the distance.")
            .condition(powerRequired);
        distanceCostType = builder.value("distanceCostType", new DistanceCostValueType()).defaultValue(DistanceCostType.SQUARE_ROOT).live().migrateFrom("Power Consumption.distanceCostType")
            .comment("How the distance in blocks counts toward the cost of a teleport. With the square root, long distances stay affordable.")
            .condition(powerRequired);
        distancePowerDrain = builder.doubleValue("distancePowerDrain").range(0, 1000000).defaultValue(0.5).live().migrateFrom("Power Consumption.distancePowerDrain")
            .comment("How much extra energy a teleport uses, multiplied by the distance.")
            .condition(powerRequired);
        dimensionPowerDrain = builder.intValue("dimensionPowerDrain").range(0, 1000000).defaultValue(400).live().migrateFrom("Power Consumption.dimensionPowerDrain")
            .comment("How much extra energy a teleport to another dimension uses, instead of the cost for distance.")
            .condition(powerRequired);
        builder.pop();

        builder.push("energyStorage").comment("The amount of energy that portal stabilizers and energy cells can hold.").icon(() -> Wormhole.basic_energy_cell).perWorld()
            .preview(context -> WormholePreviews.energyStorage(context));
        stabilizerEnergyCapacity = builder.intValue("stabilizerEnergyCapacity").range(1, 1000000).defaultValue(5000).live().migrateFrom("Energy Cells.stabilizerEnergyCapacity")
            .comment("How much energy a portal stabilizer can hold.")
            .preview(context -> WormholePreviews.stabilizerEnergy(context));
        basicEnergyCellCapacity = builder.intValue("basicEnergyCellCapacity").range(1, 1000000).defaultValue(10000).live().migrateFrom("Energy Cells.basicEnergyCellCapacity")
            .comment("How much energy a basic energy cell can hold.")
            .preview(context -> WormholePreviews.basicCellEnergy(context));
        advancedEnergyCellCapacity = builder.intValue("advancedEnergyCellCapacity").range(1, 1000000).defaultValue(25000).live().migrateFrom("Energy Cells.advancedEnergyCellCapacity")
            .comment("How much energy an advanced energy cell can hold.")
            .preview(context -> WormholePreviews.advancedCellEnergy(context));
        builder.pop();

        builder.push("targets").comment("The number of targets that devices, stabilizers, and target cells can hold.").icon(() -> Wormhole.target_device).perWorld()
            .preview(context -> WormholePreviews.targets(context));
        basicDeviceTargetCount = builder.intValue("basicDeviceTargetCount").range(1, 10).defaultValue(1).live().migrateFrom("Target Devices.basicDeviceTargetCount")
            .comment("How many targets a target definition device can hold.")
            .preview(context -> WormholePreviews.basicDeviceTargets(context));
        advancedDeviceTargetCount = builder.intValue("advancedDeviceTargetCount").range(1, 10).defaultValue(5).live().migrateFrom("Target Devices.advancedDeviceTargetCount")
            .comment("How many targets an advanced target definition device can hold.")
            .preview(context -> WormholePreviews.advancedDeviceTargets(context));
        stabilizerTargetCapacity = builder.intValue("stabilizerTargetCapacity").range(1, MAX_TARGET_CAPACITY).defaultValue(1).live().migrateFrom("Target Cells.stabilizerTargetCapacity")
            .comment("How many targets a portal stabilizer can hold.")
            .preview(context -> WormholePreviews.stabilizerTargets(context));
        basicTargetCellCapacity = builder.intValue("basicTargetCellCapacity").range(1, MAX_TARGET_CAPACITY).defaultValue(4).live().migrateFrom("Target Cells.basicTargetCellCapacity")
            .comment("How many targets a basic target cell can hold.")
            .preview(context -> WormholePreviews.basicCellTargets(context));
        advancedTargetCellCapacity = builder.intValue("advancedTargetCellCapacity").range(1, MAX_TARGET_CAPACITY).defaultValue(8).live().migrateFrom("Target Cells.advancedTargetCellCapacity")
            .comment("How many targets an advanced target cell can hold.")
            .preview(context -> WormholePreviews.advancedCellTargets(context));
        builder.pop();

        builder.push("generators").comment("The power, storage, and range of generators.").icon(() -> Wormhole.coal_generator).perWorld()
            .preview(context -> WormholePreviews.generators(context));
        coalGeneratorPower = builder.intValue("coalGeneratorPower").range(1, 1000000).defaultValue(10).live().migrateFrom("Generators.coalGeneratorPower")
            .comment("How much energy per tick a coal generator makes.")
            .preview(context -> WormholePreviews.coalGenerator(context));
        coalGeneratorCapacity = builder.intValue("coalGeneratorCapacity").range(1, 1000000).defaultValue(5000).live().migrateFrom("Generators.coalGeneratorCapacity")
            .comment("How much energy a coal generator can hold.")
            .preview(context -> WormholePreviews.coalGenerator(context));
        coalGeneratorRange = builder.intValue("coalGeneratorRange").range(1, 4).defaultValue(2).live().migrateFrom("Generators.coalGeneratorRange")
            .comment("How many blocks away a coal generator can send its energy.")
            .preview(context -> WormholePreviews.coalGenerator(context));
        enderGeneratorPower = builder.intValue("enderGeneratorPower").range(1, 1000000).defaultValue(40).live().migrateFrom("Generators.enderGeneratorPower")
            .comment("How much energy per tick an ender generator makes.")
            .preview(context -> WormholePreviews.enderGenerator(context));
        enderGeneratorEnergyPerPearl = builder.intValue("enderGeneratorEnergyPerPearl").range(1, 1000000000).defaultValue(40000).live().migrateFrom("Generators.enderGeneratorEnergyPerPearl")
            .comment("How much energy an ender generator gets from one ender pearl.")
            .preview(context -> WormholePreviews.enderGenerator(context));
        enderGeneratorCapacity = builder.intValue("enderGeneratorCapacity").range(1, 1000000).defaultValue(20000).live().migrateFrom("Generators.enderGeneratorCapacity")
            .comment("How much energy an ender generator can hold.")
            .preview(context -> WormholePreviews.enderGenerator(context));
        enderGeneratorRange = builder.intValue("enderGeneratorRange").range(1, 4).defaultValue(2).live().migrateFrom("Generators.enderGeneratorRange")
            .comment("How many blocks away an ender generator can send its energy.")
            .preview(context -> WormholePreviews.enderGenerator(context));
        builder.pop();

        builder.build();
    }
}
