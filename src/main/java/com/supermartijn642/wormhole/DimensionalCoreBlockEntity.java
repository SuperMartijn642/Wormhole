package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class DimensionalCoreBlockEntity extends PortalGroupBlockEntity {

    public DimensionalCoreBlockEntity(BlockPos pos, BlockState state){
        super(Wormhole.dimensional_core_tile, pos, state);
    }

    @Override
    public void update(){
        super.update();
        BlockState state = this.getBlockState();
        if(!this.level.isClientSide() && state.getBlock() instanceof DimensionalCoreBlock && this.hasGroup() != state.getValue(DimensionalCoreBlock.ON_PROPERTY))
            this.level.setBlock(this.worldPosition, state.setValue(DimensionalCoreBlock.ON_PROPERTY, this.hasGroup()), 2);
    }
}
