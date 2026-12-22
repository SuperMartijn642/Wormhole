package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.LanguageGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.Wormhole;

/**
 * Created 10/10/2022 by SuperMartijn642
 */
public class WormholeLanguageGenerator extends LanguageGenerator {

    public WormholeLanguageGenerator(ResourceCache cache){
        super("wormhole", cache, "en_us");
    }

    @Override
    public void generate(){
        // Creative tab
        this.itemGroup(Wormhole.ITEM_GROUP, "Wormhole");

        // Tooltips
        this.translation("wormhole.tooltip.energy", "Energy: %s");
        this.translation("wormhole.tooltip.targets", "Targets: %s");
        this.translation("wormhole.tooltip.hold_shift", "Hold shift for usage");
        this.translation("wormhole.tooltip.place_in_frame", "Place in the frame of a portal");

        // Portal frame
        this.block(Wormhole.portal_frame, "Portal Frame");
        this.translation("wormhole.portal_frame.info", "Forms the frame of a portal, in any shape");
        this.translation("wormhole.portal_frame.info.corners", "Forms the frame of a portal, in any shape, corners required");
        this.translation("wormhole.portal_frame.usage.place", "Place in a closed loop with at least one portal stabilizer");
        this.translation("wormhole.portal_frame.usage.screen", "Right-click a finished frame to open the portal screen");

        // Portal block
        this.block(Wormhole.portal_x, "Portal");
        this.block(Wormhole.portal_y, "Portal");
        this.block(Wormhole.portal_z, "Portal");

        // Portals
        this.translation("wormhole.portal.name", "Portal %s, %s");
        this.translation("wormhole.portal.problem.not_enough_energy", "Not enough energy");
        this.translation("wormhole.portal.problem.target_blocked", "The target is blocked");
        this.translation("wormhole.portal.problem.other_dimensions_disabled", "Travel to other dimensions is disabled");
        this.translation("wormhole.portal.problem.no_dimensional_core", "Needs a dimensional core");
        this.translation("wormhole.portal.problem.unknown_dimension", "The dimension of the target doesn't exist");
        this.translation("wormhole.portal.frame_problem.missing_corner", "The frame is missing a corner");
        this.translation("wormhole.portal.frame_problem.no_stabilizer", "The frame needs a portal stabilizer");
        this.translation("wormhole.portal.frame_problem.too_large", "The portal is too large, at most %s blocks fit inside the frame");
        this.translation("wormhole.portal.frame_problem.gap", "There is a gap in the frame");
        this.translation("wormhole.portal.frame_problem.other_portal", "Part of the frame belongs to another portal");
        this.translation("wormhole.portal.frame_problem.block_in_the_way", "A block is in the way");
        this.translation("wormhole.portal.frame_problem.not_closed", "The frame isn't closed");
        this.translation("wormhole.portal.link.first", "Now sneak and right-click the portal or display to link it to");
        this.translation("wormhole.portal.link.success", "Linked %s and %s");
        this.translation("wormhole.portal.link.same", "That is the same portal, choose another one");
        this.translation("wormhole.portal.link.already_linked", "These portals are already linked");
        this.translation("wormhole.portal.link.full", "%s has no free target slots");
        this.translation("wormhole.portal.link.gone", "The first portal is gone, start again with this one");

        // Portal stabilizer
        this.block(Wormhole.portal_stabilizer, "Portal Stabilizer");
        this.translation("wormhole.portal_stabilizer.success", "Wormhole stabilized!");
        this.translation("wormhole.portal_stabilizer.info", "Controls a portal, every frame needs at least one");
        this.translation("wormhole.portal_stabilizer.usage.form", "Right-click to form the portal and open its screen");
        this.translation("wormhole.portal_stabilizer.usage.dye", "Use dye on an open portal to color its target");

        // Energy cells
        this.block(Wormhole.basic_energy_cell, "Basic Energy Cell");
        this.block(Wormhole.advanced_energy_cell, "Advanced Energy Cell");
        this.block(Wormhole.creative_energy_cell, "Creative Energy Cell");
        this.translation("wormhole.energy_cell.info", "Stores energy for the portal it is part of");
        this.translation("wormhole.creative_energy_cell.info", "Gives a portal unlimited energy");

        // Target cells
        this.block(Wormhole.basic_target_cell, "Basic Target Cell");
        this.block(Wormhole.advanced_target_cell, "Advanced Target Cell");
        this.translation("wormhole.target_cell.info", "Stores targets for the portal it is part of");

        // Dimensional core
        this.block(Wormhole.dimensional_core, "Dimensional Core");
        this.translation("wormhole.dimensional_core.info", "Lets a portal open to targets in other dimensions");
        this.translation("wormhole.dimensional_core.info.not_required", "Decoration only, portals can open to other dimensions without it");

        // Redstone port
        this.block(Wormhole.redstone_port, "Redstone Port");
        this.translation("wormhole.redstone_port.info", "Controls a portal with redstone");
        this.translation("wormhole.redstone_port.usage.configure", "Right-click to configure");
        this.translation("wormhole.redstone_port.screen.input", "Input");
        this.translation("wormhole.redstone_port.screen.output", "Output");
        this.translation("wormhole.redstone_port.screen.signal", "Signal now: %s");
        this.translation("wormhole.redstone_port.screen.target", "Target");
        this.translation("wormhole.redstone_port.screen.no_portal", "Not part of a portal yet");
        this.translation("wormhole.redstone_port.screen.input.nothing", "Nothing");
        this.translation("wormhole.redstone_port.screen.input.open_while_powered", "Open while powered");
        this.translation("wormhole.redstone_port.screen.input.open_while_powered.info", "Opens the portal when the signal turns on and closes it when the signal turns off");
        this.translation("wormhole.redstone_port.screen.input.closed_while_powered", "Closed while powered");
        this.translation("wormhole.redstone_port.screen.input.closed_while_powered.info", "Closes the portal when the signal turns on and opens it when the signal turns off");
        this.translation("wormhole.redstone_port.screen.input.toggle", "Pulse: open or close");
        this.translation("wormhole.redstone_port.screen.input.toggle.info", "Every pulse opens a closed portal or closes an open one");
        this.translation("wormhole.redstone_port.screen.input.open_target", "Pulse: open one target");
        this.translation("wormhole.redstone_port.screen.input.open_target.info", "Every pulse opens the portal to the target chosen below");
        this.translation("wormhole.redstone_port.screen.input.next_target", "Pulse: next target");
        this.translation("wormhole.redstone_port.screen.input.next_target.info", "Every pulse switches the portal to its next target");
        this.translation("wormhole.redstone_port.screen.input.strength", "Strength picks target");
        this.translation("wormhole.redstone_port.screen.input.strength.info", "Signal 1 opens the first target, 2 the second and so on, without a signal the portal closes");
        this.translation("wormhole.redstone_port.screen.output.comparator", "For comparators");
        this.translation("wormhole.redstone_port.screen.output.comparator.info", "Only comparators can read it, because this port also has an input");
        this.translation("wormhole.redstone_port.screen.output.nothing", "Nothing");
        this.translation("wormhole.redstone_port.screen.output.open", "Portal is open");
        this.translation("wormhole.redstone_port.screen.output.open.info", "Gives a full signal while the portal is open");
        this.translation("wormhole.redstone_port.screen.output.trip", "Pulse on every trip");
        this.translation("wormhole.redstone_port.screen.output.trip.info", "Gives a short pulse when something travels through the portal");
        this.translation("wormhole.redstone_port.screen.output.energy", "Energy level, 0-15");
        this.translation("wormhole.redstone_port.screen.output.energy.info", "Gives a stronger signal the more energy the portal has");
        this.translation("wormhole.redstone_port.screen.output.target", "Target number");
        this.translation("wormhole.redstone_port.screen.output.target.info", "Gives 1 for the first target, 2 for the second and so on");

        // Portal display
        this.block(Wormhole.portal_display, "Portal Display");
        this.translation("wormhole.portal_display.info", "Shows the target or status of a portal");
        this.translation("wormhole.portal_display.usage.place", "Place against a frame");
        this.translation("wormhole.portal_display.usage.merge", "Neighboring displays merge");
        this.translation("wormhole.portal_display.no_portal", "No portal");
        this.translation("wormhole.portal_display.not_loaded", "Portal area not loaded");
        this.translation("wormhole.portal_display.no_target", "No target");
        this.translation("wormhole.portal_display.distance", "%s blocks");
        this.translation("wormhole.portal_display.travel_cost", "%s per trip");
        this.translation("wormhole.portal_display.idle_cost", "%s while open");
        this.translation("wormhole.portal_display.more_targets", "+%s more");
        this.translation("wormhole.portal_display.link.no_portal", "Sneak and right-click a portal first");
        this.translation("wormhole.portal_display.link.other_dimension", "The portal is in another dimension");
        this.translation("wormhole.portal_display.link.gone", "The portal is gone, sneak and right-click another one");
        this.translation("wormhole.portal_display.link.success", "The display now shows %s");
        this.translation("wormhole.portal_display.screen.mode", "Shows");
        this.translation("wormhole.portal_display.screen.settings", "Settings");
        this.translation("wormhole.portal_display.screen.no_portal", "Not linked to a portal");
        this.translation("wormhole.portal_display.screen.not_loaded", "%s (not loaded)");
        this.translation("wormhole.portal_display.screen.click_targets", "Click to open targets");
        this.translation("wormhole.portal_display.screen.click_targets.info", "Right-click a target in the target list to open the portal to it");
        this.translation("wormhole.portal_display.screen.mode.color", "Color");
        this.translation("wormhole.portal_display.screen.mode.color.info", "The surface of the portal in the color of its target");
        this.translation("wormhole.portal_display.screen.mode.target", "Target");
        this.translation("wormhole.portal_display.screen.mode.target.info", "The name of the target, bigger displays also show its dimension, distance and cost");
        this.translation("wormhole.portal_display.screen.mode.target_list", "Target list");
        this.translation("wormhole.portal_display.screen.mode.target_list.info", "All targets of the portal, the current one is lit");
        this.translation("wormhole.portal_display.screen.mode.status", "Status");
        this.translation("wormhole.portal_display.screen.mode.status.info", "Whether the portal is open, its energy and what it costs");

        // Generators
        this.block(Wormhole.coal_generator, "Coal Generator");
        this.translation("wormhole.coal_generator.info.power", "Burns coal and other fuels, generates %s");
        this.block(Wormhole.ender_generator, "Ender Generator");
        this.translation("wormhole.ender_generator.info.power", "Burns ender pearls, generates %s");
        this.translation("wormhole.generator.info.range", "Charges portals and machines within %s blocks");
        this.translation("wormhole.generator.screen.fuel", "Generates %s");
        this.translation("wormhole.generator.screen.fuel.stack", "Generates %s each, %s for the stack");
        this.translation("wormhole.generator.screen.item_energy", "This one: %s for %s");
        this.translation("wormhole.generator.screen.stack_energy", "With the stack: %s for %s");
        this.translation("wormhole.generator.screen.item_time", "%s left on this one");
        this.translation("wormhole.generator.screen.stack_time", "%s with the stack");
        this.translation("wormhole.generator.screen.nothing_to_charge", "Nothing to charge");
        this.translation("wormhole.generator.screen.full", "Full");
        this.translation("wormhole.generator.screen.no_fuel", "No fuel");
        this.translation("wormhole.generator.screen.charging", "Charging %s");
        this.translation("wormhole.generator.screen.charging.other", "and 1 other block");
        this.translation("wormhole.generator.screen.charging.others", "and %s other blocks");

        // Target devices
        this.item(Wormhole.target_device, "Target Definition Device");
        this.item(Wormhole.advanced_target_device, "Advanced Target Definition Device");
        this.translation("wormhole.target_device.info", "Saves locations as targets for portals");
        this.translation("wormhole.target_device.usage.save", "Right-click to save where you stand");
        this.translation("wormhole.target_device.linking", "Linking the portal at %s");
        this.translation("wormhole.target_device.usage.link", "Sneak and right-click two portals to make them each other's target");
        this.translation("wormhole.target_device.usage.display", "Sneak and right-click a portal and then a display to show that portal");
        this.translation("wormhole.target_device.screen.name", "Target name");
        this.translation("wormhole.target_device.screen.save", "Save");
        this.translation("wormhole.target_device.screen.no_name", "Enter a name first");
        this.translation("wormhole.target_device.screen.here", "You are here");
        this.translation("wormhole.target_device.screen.location", "%s, %s, %s, %s");
        this.translation("wormhole.target_device.screen.undo", "Undo");

        // Portal screen
        this.translation("wormhole.portal.screen.settings", "Settings");
        this.translation("wormhole.portal.screen.preview", "Preview of the portal");
        this.translation("wormhole.portal.screen.open", "Open");
        this.translation("wormhole.portal.screen.close", "Close portal");
        this.translation("wormhole.portal.screen.stay_closed", "Stay closed");
        this.translation("wormhole.portal.screen.stay_closed.info", "Reopens once there is enough energy");
        this.translation("wormhole.portal.screen.already_open", "The portal is already open to this target");
        this.translation("wormhole.portal.screen.not_enough_energy", "Not enough energy to open the portal");
        this.translation("wormhole.portal.screen.not_enough_energy_to_teleport", "Not enough energy to teleport");
        this.translation("wormhole.portal.screen.no_targets", "No targets yet");
        this.translation("wormhole.portal.screen.no_targets.hint", "Save one with a target device");
        this.translation("wormhole.portal.screen.no_targets.hint.device", "Drag one from the device");
        this.translation("wormhole.portal.screen.device", "Device");
        this.translation("wormhole.portal.screen.status.open", "Open");
        this.translation("wormhole.portal.screen.status.closed", "Closed");
        this.translation("wormhole.portal.screen.status.low_energy", "Low energy");
        this.translation("wormhole.portal.screen.idle_cost", "Energy used while the portal is open");
        this.translation("wormhole.portal.screen.teleport_cost", "Teleporting costs %s");
        this.translation("wormhole.portal.screen.copy_to_device", "Copy to the device");
        this.translation("wormhole.portal.screen.device_full", "The device has no free slots");
        this.translation("wormhole.portal.screen.copy_to_portal", "Drag or shift-click to copy to the portal");

        // Portal settings
        this.translation("wormhole.portal.settings.surface", "Surface");
        this.translation("wormhole.portal.settings.surface.info", "What the surface of the open portal looks like");
        this.translation("wormhole.portal.settings.surface.new", "New");
        this.translation("wormhole.portal.settings.surface.classic", "Classic");
        this.translation("wormhole.portal.settings.light", "Light");
        this.translation("wormhole.portal.settings.light.info", "How much light the open portal gives");
        this.translation("wormhole.portal.settings.light.off", "Off");
        this.translation("wormhole.portal.settings.light.dim", "Dim");
        this.translation("wormhole.portal.settings.light.bright", "Bright");
        this.translation("wormhole.portal.settings.after_trip", "After a trip");
        this.translation("wormhole.portal.settings.after_trip.info", "What the portal does after something traveled through it");
        this.translation("wormhole.portal.settings.after_trip.stay_open", "Stay open");
        this.translation("wormhole.portal.settings.after_trip.close", "Close");
        this.translation("wormhole.portal.settings.after_trip.next_target", "Next target");
        this.translation("wormhole.portal.settings.after_trip.random_target", "Random target");
        this.translation("wormhole.portal.settings.close_delay", "Close when unused");
        this.translation("wormhole.portal.settings.close_delay.info", "Closes the portal when nothing traveled through it for a while");
        this.translation("wormhole.portal.settings.close_delay.never", "Never");
        this.translation("wormhole.portal.settings.close_delay.ten_seconds", "10 s");
        this.translation("wormhole.portal.settings.close_delay.thirty_seconds", "30 s");
        this.translation("wormhole.portal.settings.close_delay.one_minute", "1 min");
        this.translation("wormhole.portal.settings.close_delay.five_minutes", "5 min");
        this.translation("wormhole.portal.settings.reopen_when_charged", "Reopen when charged");
        this.translation("wormhole.portal.settings.reopen_when_charged.info", "Opens the portal again after it ran out of energy");
        this.translation("wormhole.portal.settings.keep_speed", "Keep speed");
        this.translation("wormhole.portal.settings.keep_speed.info", "Whatever travels through the portal keeps moving on arrival");
        this.translation("wormhole.portal.settings.sounds", "Sounds");
        this.translation("wormhole.portal.settings.sounds.info", "Plays sounds when the portal opens or closes and on every trip");
        this.translation("wormhole.portal.settings.particles", "Particles");
        this.translation("wormhole.portal.settings.particles.info", "Shows particles on every trip and when the portal is low on energy");

        // Advancements
        this.translation("wormhole.advancement.portal.title", "Mind the Gap");
        this.translation("wormhole.advancement.portal.description", "Build a frame and turn it into a portal");
        this.translation("wormhole.advancement.trip.title", "There and Back Again");
        this.translation("wormhole.advancement.trip.description", "Travel through a portal");
        this.translation("wormhole.advancement.dimensional_core.title", "The Core of the Matter");
        this.translation("wormhole.advancement.dimensional_core.description", "Craft a dimensional core");
        this.translation("wormhole.advancement.other_dimension.title", "Out of This World");
        this.translation("wormhole.advancement.other_dimension.description", "Travel through a portal to another dimension");
        this.translation("wormhole.advancement.ender_generator.title", "Pearl Power");
        this.translation("wormhole.advancement.ender_generator.description", "Craft an ender generator");

        // Shared by the screens
        this.translation("wormhole.screen.targets", "Targets");
        this.translation("wormhole.screen.target_count", "%s / %s targets");
        this.translation("wormhole.screen.free", "Free");
        this.translation("wormhole.screen.no_free_slots", "No free slots");
        this.translation("wormhole.screen.search", "Search");
        this.translation("wormhole.screen.no_results", "No targets found");
        this.translation("wormhole.screen.choose_target", "Choose a target");
        this.translation("wormhole.screen.rename", "Rename");
        this.translation("wormhole.screen.remove", "Remove");
        this.translation("wormhole.screen.color", "Color");
        this.translation("wormhole.screen.color.random", "Changes every time");
        this.translation("wormhole.screen.position", "%s, %s, %s");
        this.translation("wormhole.screen.location", "%s, %s, %s facing %s");

        // Generic
        this.translation("wormhole.direction.north", "north");
        this.translation("wormhole.direction.east", "east");
        this.translation("wormhole.direction.south", "south");
        this.translation("wormhole.direction.west", "west");
        this.translation("wormhole.color.white", "White");
        this.translation("wormhole.color.orange", "Orange");
        this.translation("wormhole.color.magenta", "Magenta");
        this.translation("wormhole.color.light_blue", "Light Blue");
        this.translation("wormhole.color.yellow", "Yellow");
        this.translation("wormhole.color.lime", "Lime");
        this.translation("wormhole.color.pink", "Pink");
        this.translation("wormhole.color.gray", "Gray");
        this.translation("wormhole.color.light_gray", "Light Gray");
        this.translation("wormhole.color.cyan", "Cyan");
        this.translation("wormhole.color.purple", "Purple");
        this.translation("wormhole.color.blue", "Blue");
        this.translation("wormhole.color.brown", "Brown");
        this.translation("wormhole.color.green", "Green");
        this.translation("wormhole.color.red", "Red");
        this.translation("wormhole.color.black", "Black");
        // Dimensions from other mods can't be named on this version
        this.translation("wormhole.target.dimension_name", "Dimension %s");
    }
}
