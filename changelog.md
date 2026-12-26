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
- Lowered default energy costs of portals and default energy capacities, existing configs keep their old values
- Added config option to disable travel to other dimensions
- Added config option to make energy cost scale linearly with distance
- Updated mod icon
- Fixed energy cells, target cells and target devices losing their contents when upgraded
- Fixed lowering target capacity in the config deleting stored targets
- Fixed entities bouncing between two portals
- Fixed lag spike when a large portal closes
- Fixed portals using energy for entities that can't be teleported
- Fixed players appearing dismounted after riding through a portal within the same dimension
- Fixed editing a target in a portal also changing it on the target device
- Fixed creative energy cells not providing any energy
- Fixed energy cells and portal stabilizers not accepting energy from some mods
- Fixed energy cells in portals gaining or losing energy when another mod only checks how much fits
- Fixed energy overflowing with many creative energy cells in one portal
- Fixed generators getting stuck on blocks that don't accept energy
- Fixed empty buckets not being extractable from coal generators
- Fixed waterlogged portal blocks removing their water when the portal closes
- Fixed disabled move buttons still moving targets
- Fixed tooltips for portal stabilizers and target cells always showing 0 targets
- Fixed modified clients being able to change portals from anywhere
- Fixed some of the Brazilian Portuguese translations

### Wormhole (Portals) 1.1.18
- Fixed portals using energy on mounts with a player riding them without teleporting them
- Fixed crash when coal generators run out of fuel after teleporting
- Fixed portal target list not scrolling with touchpads or high-resolution mouse wheels
- Fixed portals sometimes showing as inactive while still active
- Fixed portals from very old versions loading with missing or extra frame blocks
- Fixed portal stabilizers losing their target when loaded from old worlds
- Fixed old copies of portals building up in memory on the client
- Fixed underpowered portals losing all their energy when an entity enters them
- Fixed teleporting through portals not working correctly in some cases
- Added a draggable scrollbar to the portal target list

### Wormhole 1.1.17
- Added Turkish translations (thanks to RuyaSavascisi!)

### Wormhole 1.1.16
- Fixed coal generator still charging blocks from original position when picked up and moved
- Fixed coal generator consuming crafting remainders like buckets

### Wormhole 1.1.15
- Fixed coal generator breaking instantly

### Wormhole 1.1.14
- Fixed portal targets not working when Lithium is installed

### Wormhole 1.1.13b
- Added the relevant energy unit to the teleport cost info inside the gui
- Fixed teleport cost always being the cross-dimension cost

### Wormhole 1.1.13a
- Fixed other blocks not being able to insert items into the coal generator

### Wormhole 1.1.13
- Reduced coal generator burn duration by a factor 2.5
- Fixed portals not forming due to void air or cave air
- Fixed energy transfer with other mods not working
- Fixed coal generator model

### Wormhole 1.1.12b
- Fixed teleportation between dimensions for players

### Wormhole 1.1.12a
- Fixed crash on dedicated server

### Wormhole 1.1.12
- Initial release of Wormhole for Fabric
