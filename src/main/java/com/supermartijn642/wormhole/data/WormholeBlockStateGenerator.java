package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.BlockStateGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.DimensionalCoreBlock;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.StabilizerBlock;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.energycell.EnergyCellBlock;
import com.supermartijn642.wormhole.generator.GeneratorBlock;
import com.supermartijn642.wormhole.portal.PortalSurface;
import com.supermartijn642.wormhole.portaldisplay.DisplayOrientation;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayBlock;
import com.supermartijn642.wormhole.redstoneport.RedstonePortBlock;
import com.supermartijn642.wormhole.targetcell.TargetCellBlock;
import com.supermartijn642.wormhole.targetcell.TargetCellType;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.util.EnumFacing;

/**
 * Created 06/10/2022 by SuperMartijn642
 */
public class WormholeBlockStateGenerator extends BlockStateGenerator {

    public WormholeBlockStateGenerator(ResourceCache cache){
        super("wormhole", cache);
    }

    @Override
    public void generate(){
        // Portal frame
        this.blockState(Wormhole.portal_frame).emptyVariant(variant -> variant.model("block/portal_frame"));

        // Portals
        for(PortalBlock portal : new PortalBlock[]{Wormhole.portal_x, Wormhole.portal_y, Wormhole.portal_z}){
            this.blockState(portal).variantsForAll((state, variant) -> {
                EnumDyeColor color = state.get(PortalBlock.COLOR_PROPERTY);
                String folder = state.get(PortalBlock.SURFACE_PROPERTY) == PortalSurface.NEW ? "block/portals/new/" : "block/portals/";
                variant.model(folder + "portal_" + portal.axis.getName() + "_" + color.getName());
            });
        }

        // Portal stabilizer
        this.blockState(Wormhole.portal_stabilizer).variantsForProperty(StabilizerBlock.ON_PROPERTY, (state, variant) -> variant.model("block/portal_stabilizer_" + (state.get(StabilizerBlock.ON_PROPERTY) ? "on" : "off")));

        // Energy cells
        this.blockState(Wormhole.basic_energy_cell).variantsForProperty(EnergyCellBlock.ENERGY_LEVEL, (state, variant) -> variant.model("block/energy_cells/basic_energy_cell_" + state.get(EnergyCellBlock.ENERGY_LEVEL)));
        this.blockState(Wormhole.advanced_energy_cell).variantsForProperty(EnergyCellBlock.ENERGY_LEVEL, (state, variant) -> variant.model("block/energy_cells/advanced_energy_cell_" + state.get(EnergyCellBlock.ENERGY_LEVEL)));
        this.blockState(Wormhole.creative_energy_cell).variantsForAll((state, variant) -> variant.model("block/energy_cells/creative_energy_cell"));

        // Target cells
        for(TargetCellType type : TargetCellType.values())
            this.blockState(type.getBlock()).variantsForProperty(TargetCellBlock.VISUAL_TARGETS, (state, variant) -> variant.model("block/target_cells/" + type.getRegistryName() + "_" + Math.min(type.getVisualCapacity(), state.get(TargetCellBlock.VISUAL_TARGETS))));

        // Dimensional core
        this.blockState(Wormhole.dimensional_core).variantsForProperty(DimensionalCoreBlock.ON_PROPERTY, (state, variant) -> variant.model("block/dimensional_core_" + (state.get(DimensionalCoreBlock.ON_PROPERTY) ? "on" : "off")));

        // Redstone port
        this.blockState(Wormhole.redstone_port).variantsForProperty(RedstonePortBlock.ON_PROPERTY, (state, variant) -> variant.model("block/redstone_port_" + (state.get(RedstonePortBlock.ON_PROPERTY) ? "on" : "off")));

        // Portal display
        this.blockState(Wormhole.portal_display).variantsForAll((state, variant) -> {
            DisplayOrientation orientation = state.get(PortalDisplayBlock.ORIENTATION);
            String model = WormholeModelGenerator.getPortalDisplayModel(state.get(PortalDisplayBlock.LEFT), state.get(PortalDisplayBlock.RIGHT), state.get(PortalDisplayBlock.UP), state.get(PortalDisplayBlock.DOWN));
            EnumFacing front = orientation.front();
            int xRotation = front == EnumFacing.UP ? 270 : front == EnumFacing.DOWN ? 90 : 0;
            // The top of a display which faces up points to the south before it is turned
            EnumFacing direction = front == EnumFacing.UP ? orientation.top().getOpposite() : front == EnumFacing.DOWN ? orientation.top() : front;
            variant.model(model, xRotation, ((int)direction.getHorizontalAngle() + 180) % 360);
        });

        // Coal generator
        this.blockState(Wormhole.coal_generator).variantsForAll((state, variant) -> {
            boolean lit = state.get(GeneratorBlock.LIT);
            int rotation = ((int)state.get(GeneratorBlock.FACING).getHorizontalAngle() + 180) % 360;
            variant.model(lit ? "block/coal_generator_lit" : "block/coal_generator", 0, rotation);
        });
        // Ender generator, the rings are rendered by the block entity renderer
        this.blockState(Wormhole.ender_generator).variantsForAll((state, variant) -> {
            boolean lit = state.get(GeneratorBlock.LIT);
            int rotation = ((int)state.get(GeneratorBlock.FACING).getHorizontalAngle() + 180) % 360;
            variant.model(lit ? "block/ender_generator/base_on" : "block/ender_generator/base", 0, rotation);
        });
    }
}
