package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.PortalGroupCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Created 7/24/2020 by SuperMartijn642
 */
public class PortalGroupBlockEntity extends BaseBlockEntity implements TickableBlockEntity, IPortalGroupEntity {

    public PortalGroupBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState state){
        super(blockEntityType, pos, state);
    }

    @Override
    public boolean hasGroup(){
        PortalGroupCapability groups = this.level.getCapability(PortalGroupCapability.CAPABILITY).orElse(null);
        return groups != null && groups.getGroup(this) != null;
    }

    @Override
    public PortalGroup getGroup(){
        PortalGroupCapability groups = this.level.getCapability(PortalGroupCapability.CAPABILITY).orElse(null);
        return groups == null ? null : groups.getGroup(this);
    }

    @Override
    public void update(){
        if(!this.level.isClientSide() && this.hasGroup())
            this.getGroup().tick();
    }

    /**
     * Should be called when the energy in this block entity changed. While it is part of a portal, clients get the
     * energy from the portal instead of from this block entity.
     */
    public void energyChanged(){
        if(this.hasGroup())
            this.setChanged();
        else
            this.dataChanged();
    }

    @Override
    protected void writeData(ValueOutput output){
    }

    @Override
    protected void readData(ValueInput input){
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state){
        // A block placed in the opening of a closed portal isn't part of the portal
        PortalGroup group = this.getGroup();
        if(group != null && group.shape.frame.contains(pos))
            group.destroy();
    }
}
