package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.ModelGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.targetcell.TargetCellType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

import java.util.function.Consumer;

/**
 * Created 06/10/2022 by SuperMartijn642
 */
public class WormholeModelGenerator extends ModelGenerator {

    public WormholeModelGenerator(ResourceCache cache){
        super("wormhole", cache);
    }

    @Override
    public void generate(){
        // Portal frame
        this.cubeAll("block/portal_frame", ResourceLocation.fromNamespaceAndPath("wormhole", "portal_frame"));
        this.model("item/portal_frame").parent("block/portal_frame");

        // Portal templates
        this.model("block/portals/portal_x")
            .parent("minecraft", "block/block")
            .texture("portal", "#all")
            .particleTexture("#all")
            .element(
                element -> element.shape(6, 0, 0, 10, 16, 16)
                    .face(Direction.EAST, face -> face.texture("portal"))
                    .face(Direction.WEST, face -> face.texture("portal"))
            );
        this.model("block/portals/portal_y")
            .parent("minecraft", "block/block")
            .texture("portal", "#all")
            .particleTexture("#all")
            .element(
                element -> element.shape(0, 6, 0, 16, 10, 16)
                    .face(Direction.UP, face -> face.texture("portal"))
                    .face(Direction.DOWN, face -> face.texture("portal"))
            );
        this.model("block/portals/portal_z")
            .parent("minecraft", "block/block")
            .texture("portal", "#all")
            .particleTexture("#all")
            .element(
                element ->
                    element.shape(0, 0, 6, 16, 16, 10)
                        .face(Direction.NORTH, face -> face.texture("portal"))
                        .face(Direction.SOUTH, face -> face.texture("portal"))
            );
        // Actual portals
        for(DyeColor color : DyeColor.values()){
            this.model("block/portals/portal_x_" + color.getName()).parent("block/portals/portal_x").texture("all", "portal/portal_" + color.getName());
            this.model("block/portals/portal_y_" + color.getName()).parent("block/portals/portal_y").texture("all", "portal/portal_" + color.getName());
            this.model("block/portals/portal_z_" + color.getName()).parent("block/portals/portal_z").texture("all", "portal/portal_" + color.getName());
            this.model("block/portals/new/portal_x_" + color.getName()).parent("block/portals/portal_x").texture("all", "portal/new/portal_" + color.getName());
            this.model("block/portals/new/portal_y_" + color.getName()).parent("block/portals/portal_y").texture("all", "portal/new/portal_" + color.getName());
            this.model("block/portals/new/portal_z_" + color.getName()).parent("block/portals/portal_z").texture("all", "portal/new/portal_" + color.getName());
        }
        this.model("item/portal").parent("block/portals/portal_x_red");

        // Portal stabilizer
        this.cubeAll("block/portal_stabilizer_off", ResourceLocation.fromNamespaceAndPath("wormhole", "portal_stabilizer_off"));
        this.cubeAll("block/portal_stabilizer_on", ResourceLocation.fromNamespaceAndPath("wormhole", "portal_stabilizer_on"));
        this.model("item/portal_stabilizer").parent("block/portal_stabilizer_off");

        // Energy cells
        for(int i = 0; i < 16; i++){
            this.cubeAll("block/energy_cells/basic_energy_cell_" + i, ResourceLocation.fromNamespaceAndPath("wormhole", "energy_cells/basic_energy_cell_" + i));
            this.cubeAll("block/energy_cells/advanced_energy_cell_" + i, ResourceLocation.fromNamespaceAndPath("wormhole", "energy_cells/advanced_energy_cell_" + i));
        }
        this.cubeAll("block/energy_cells/creative_energy_cell", ResourceLocation.fromNamespaceAndPath("wormhole", "energy_cells/creative_energy_cell"));
        this.model("item/basic_energy_cell").parent("block/energy_cells/basic_energy_cell_0");
        this.model("item/advanced_energy_cell").parent("block/energy_cells/advanced_energy_cell_0");
        this.model("item/creative_energy_cell").parent("block/energy_cells/creative_energy_cell");

        // Target cells
        for(TargetCellType type : TargetCellType.values()){
            for(int i = 0; i <= type.getVisualCapacity(); i++)
                this.cubeAll("block/target_cells/" + type.getRegistryName() + "_" + i, ResourceLocation.fromNamespaceAndPath("wormhole", "target_cells/" + type.getRegistryName() + "_" + i));
            this.model("item/" + type.getRegistryName()).parent("block/target_cells/" + type.getRegistryName() + "_0");
        }

        // Coal generator
        this.model("item/coal_generator").parent("block/coal_generator");

        // Ender generator
        this.model("item/ender_generator").parent("block/ender_generator/item");

        // Dimensional core
        this.cubeAll("block/dimensional_core_off", ResourceLocation.fromNamespaceAndPath("wormhole", "dimensional_core_off"));
        this.cubeAll("block/dimensional_core_on", ResourceLocation.fromNamespaceAndPath("wormhole", "dimensional_core_on"));
        this.model("item/dimensional_core").parent("block/dimensional_core_off");

        // Redstone port
        this.cubeAll("block/redstone_port_off", ResourceLocation.fromNamespaceAndPath("wormhole", "redstone_port_off"));
        this.cubeAll("block/redstone_port_on", ResourceLocation.fromNamespaceAndPath("wormhole", "redstone_port_on"));
        this.model("item/redstone_port").parent("block/redstone_port_off");

        // Portal display
        for(int i = 0; i < 16; i++){
            boolean left = (i & 1) != 0, right = (i & 2) != 0, up = (i & 4) != 0, down = (i & 8) != 0;
            this.portalDisplay(getPortalDisplayModel(left, right, up, down), 14, left, right, up, down);
        }
        this.portalDisplay("item/portal_display", 7, false, false, false, false);

        // Target devices
        this.itemGenerated("item/target_device", ResourceLocation.fromNamespaceAndPath("wormhole", "target_device"));
        this.itemGenerated("item/advanced_target_device", ResourceLocation.fromNamespaceAndPath("wormhole", "advanced_target_device"));
    }

    /**
     * @return the model for a portal display which is merged with the displays on the given sides
     */
    static String getPortalDisplayModel(boolean left, boolean right, boolean up, boolean down){
        return "block/portal_display/display" + (left ? "_left" : "") + (right ? "_right" : "") + (up ? "_up" : "") + (down ? "_down" : "");
    }

    /**
     * Creates a panel of 2 pixels deep which faces north. All sides are as seen by someone looking at the front.
     * @param front the z coordinate of the front of the panel
     */
    private void portalDisplay(String location, float front, boolean left, boolean right, boolean up, boolean down){
        ModelBuilder model = this.model(location)
            .parent("minecraft", "block/block")
            .noAmbientOcclusion()
            .texture("screen", "portal_display/screen")
            .texture("border", "portal_display/border")
            .texture("side", "portal_display/side")
            .texture("back", "portal_display/back")
            .texture("back_border", "portal_display/back_border")
            .particleTexture("portal_display/back");
        float back = front + 2;

        // The screen and the back lie slightly behind their borders
        model.element(element -> element.shape(0, 0, front + 0.4f, 16, 16, front + 0.4f).face(Direction.NORTH, face -> face.uv(0, 0, 16, 16).texture("screen")));
        model.element(element -> element.shape(0, 0, back - 0.2f, 16, 16, back - 0.2f).face(Direction.SOUTH, face -> face.uv(0, 0, 16, 16).texture("back").cullface()));

        // Edges, these leave room for a corner when the adjacent edge is also there
        // Only the middle of the texture is used, as the pixels of the corners would show up as lines between displays
        int minX = left ? 0 : 4, maxX = right ? 16 : 12, minY = up ? 0 : 4, maxY = down ? 16 : 12;
        if(!up)
            borderPart(model, front, minX, 0, maxX, 4, 6, 0, 10, 4);
        if(!down)
            borderPart(model, front, minX, 12, maxX, 16, 6, 12, 10, 16);
        if(!left)
            borderPart(model, front, 0, minY, 4, maxY, 0, 6, 4, 10);
        if(!right)
            borderPart(model, front, 12, minY, 16, maxY, 12, 6, 16, 10);

        // Corners
        if(!left && !up)
            borderPart(model, front, 0, 0, 4, 4, 0, 0, 4, 4);
        if(!right && !up)
            borderPart(model, front, 12, 0, 16, 4, 12, 0, 16, 4);
        if(!left && !down)
            borderPart(model, front, 0, 12, 4, 16, 0, 12, 4, 16);
        if(!right && !down)
            borderPart(model, front, 12, 12, 16, 16, 12, 12, 16, 16);

        // Sides, the texture has one strip which continues and one with ends
        for(int half = 0; half < 2; half++){
            int start = half * 8;
            if(!up){
                int row = (half == 0 ? right : left) ? 0 : 4;
                sidePart(model, Direction.UP, start, 16, front, start + 8, 16, back, face -> face.uv(start, row, start + 8, row + 2));
            }
            if(!down){
                int row = (half == 0 ? right : left) ? 0 : 4;
                sidePart(model, Direction.DOWN, start, 0, front, start + 8, 0, back, face -> face.uv(start, row + 2, start + 8, row));
            }
            if(!left){
                int row = (half == 0 ? up : down) ? 0 : 4;
                sidePart(model, Direction.EAST, 16, 8 - start, front, 16, 16 - start, back, face -> face.uv(start, row, start + 8, row + 2).rotation(90));
            }
            if(!right){
                int row = (half == 0 ? down : up) ? 0 : 4;
                sidePart(model, Direction.WEST, 0, start, front, 0, start + 8, back, face -> face.uv(start, row, start + 8, row + 2).rotation(270));
            }
        }
    }

    /**
     * Adds a part of the border to both the front and the back of a portal display. Positions are in pixels from the top left of the front.
     */
    private static void borderPart(ModelBuilder model, float front, int left, int top, int right, int bottom, int minU, int minV, int maxU, int maxV){
        model.element(element -> element.shape(16 - right, 16 - bottom, front, 16 - left, 16 - top, front)
            .face(Direction.NORTH, face -> face.uv(minU, minV, maxU, maxV).texture("border")));
        model.element(element -> element.shape(16 - right, 16 - bottom, front + 2, 16 - left, 16 - top, front + 2)
            .face(Direction.SOUTH, face -> face.uv(16 - maxU, minV, 16 - minU, maxV).texture("back_border").cullface()));
    }

    private static void sidePart(ModelBuilder model, Direction side, float minX, float minY, float minZ, float maxX, float maxY, float maxZ, Consumer<FaceBuilder> face){
        model.element(element -> element.shape(minX, minY, minZ, maxX, maxY, maxZ).face(side, builder -> face.accept(builder.texture("side").cullface())));
    }
}
