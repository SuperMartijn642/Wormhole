package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.block.BaseBlockEntity;
import com.supermartijn642.core.block.BaseBlockEntityType;
import com.supermartijn642.core.block.TickableBlockEntity;
import com.supermartijn642.wormhole.PortalGroupCapability;
import net.minecraft.nbt.NBTTagCompound;

/**
 * Created 7/24/2020 by SuperMartijn642
 */
public class PortalGroupBlockEntity extends BaseBlockEntity implements TickableBlockEntity, IPortalGroupEntity {

    public PortalGroupBlockEntity(BaseBlockEntityType<?> blockEntityType){
        super(blockEntityType);
    }

    @Override
    public boolean hasGroup(){
        PortalGroupCapability groups = this.world.getCapability(PortalGroupCapability.CAPABILITY, null);
        return groups != null && groups.getGroup(this) != null;
    }

    @Override
    public PortalGroup getGroup(){
        PortalGroupCapability groups = this.world.getCapability(PortalGroupCapability.CAPABILITY, null);
        return groups == null ? null : groups.getGroup(this);
    }

    @Override
    public void update(){
        if(this.hasGroup())
            this.getGroup().tick();
    }

    /**
     * Should be called when the energy in this block entity changed. While it is part of a portal, clients get the
     * energy from the portal instead of from this block entity.
     */
    public void energyChanged(){
        if(this.hasGroup())
            this.markDirty();
        else
            this.dataChanged();
    }

    @Override
    protected NBTTagCompound writeData(){
        return new NBTTagCompound();
    }

    @Override
    protected void readData(NBTTagCompound tag){
    }

    @Override
    public void onBreak(){
        // A block placed in the opening of a closed portal isn't part of the portal
        PortalGroup group = this.getGroup();
        if(group != null && group.shape.frame.contains(this.pos))
            group.destroy();
    }
}
