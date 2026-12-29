### Wormhole (Portals) 1.2.1.1
- Added config screen with interactive previews of power costs, portals and generators
- Added option to use different config values per world
- Config changes now apply immediately, also to placed generators
- Now requires Papyrus instead of SuperMartijn642's Config Library

### Wormhole (Portals) 1.2.1
- Added Ukrainian and Russian translations (thanks to SMN47!)
- Fixed portal displays showing a box instead of a space in distances in some languages

### Wormhole (Portals) 1.2.0
- Overhauled all screens:
  - Portal screen now has search, drag to reorder, and shows why a target can't be opened
  - Targets can be dragged between a portal and a target device
  - Portal preview now only turns when dragged
- Added settings to portals for their name, surface, light, sounds, particles, and more
- Portals can now close or switch to the next or a random target after a trip
- Added new textures for all blocks and portals, the old portal texture can be selected in the portal's settings
- Added dimensional core, required in a portal's frame to open targets in other dimensions
  - Existing portals don't need one until their frame is broken
- Added ender generator to generate energy from ender pearls
- Added redstone port to control portals with redstone
- Added portal display to show and select a portal's targets
- Two portals can now be linked by sneaking and right-clicking both with a target device
- Added travel effect, sounds, and advancements
- Portals now show what is wrong with their frame and why a trip failed
- Portals can now be opened by clicking any block of their frame
- Generators now highlight their area when looked at
- Generators now drop their contents when broken
- Improved tooltips for all items
- Halved default idle energy cost per portal block, existing configs keep their old value
- Coal generators now generate 16,000 RF from a coal instead of 6,400
- Added config option to disable travel to other dimensions
- Added config option to make energy cost scale linearly with distance
- Updated mod icon
- Fixed portals getting lost when upgrading a world from Minecraft 1.21.11
- Fixed energy cells, target cells and target devices losing their contents when upgraded
- Fixed lowering target capacity in the config deleting stored targets
- Fixed entities bouncing between two portals
- Fixed lag spike when a large portal closes
- Fixed portals using energy for entities that can't be teleported
- Fixed editing a target in a portal also changing it on the target device
- Fixed creative energy cells not connecting to cables from other mods
- Fixed energy overflowing with many creative energy cells in one portal
- Fixed generators getting stuck on blocks that don't accept energy
- Fixed hoppers inserting items that aren't fuel into coal generators
- Fixed hoppers stacking lava buckets in coal generators
- Fixed empty buckets not being extractable from coal generators
- Fixed waterlogged portal blocks removing their water when the portal closes
- Fixed missing textures for the color buttons in the portal target color screen
- Fixed disabled move buttons still moving targets
- Fixed tooltips for portal stabilizers and target cells always showing 0 targets
- Fixed missing block outline when looking at generators
- Fixed modified clients being able to change portals from anywhere
- Fixed some of the Brazilian Portuguese translations

## Update to Minecraft 26.4

### Wormhole (Portals) 1.1.18
- Fixed portals using energy on mounts with a player riding them without teleporting them
- Fixed crash when coal generators run out of fuel after teleporting
- Fixed portal target list not scrolling with touchpads or high-resolution mouse wheels
- Fixed portals sometimes showing as inactive while still active
- Fixed old copies of portals building up in memory on the client
- Fixed underpowered portals losing all their energy when an entity enters them
- Fixed teleporting through portals not working correctly in some cases
- Added a draggable scrollbar to the portal target list

## Update to Minecraft 26.3

### Wormhole 1.1.17a
- Added icon and banner images for new NeoForge 26.2.0.50-beta mod list

### Wormhole 1.1.17
- Added Turkish translations (thanks to RuyaSavascisi!)
- Fixed portals not draining energy

## Update to Minecraft 26.2

## Update to Minecraft 26.1

### Wormhole 1.1.16
- Initial release of Wormhole for Minecraft 1.21.11
