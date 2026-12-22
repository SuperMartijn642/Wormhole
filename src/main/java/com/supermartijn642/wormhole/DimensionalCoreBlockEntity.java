package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import net.minecraft.block.state.IBlockState;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class DimensionalCoreBlockEntity extends PortalGroupBlockEntity {

    public DimensionalCoreBlockEntity(){
        super(Wormhole.dimensional_core_tile);
    }

    @Override
    public void update(){
        super.update();
        IBlockState state = this.getBlockState();
        if(!this.world.isRemote && state.getBlock() instanceof DimensionalCoreBlock && this.hasGroup() != state.getValue(DimensionalCoreBlock.ON_PROPERTY))
            this.world.setBlockState(this.pos, state.withProperty(DimensionalCoreBlock.ON_PROPERTY, this.hasGroup()), 2);
    }
}
