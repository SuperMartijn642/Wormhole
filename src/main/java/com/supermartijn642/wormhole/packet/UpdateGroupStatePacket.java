package com.supermartijn642.wormhole.packet;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.math.BlockPos;

/**
 * Sends everything about a portal which can change while its frame stays the same.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class UpdateGroupStatePacket implements BasePacket {

    private BlockPos pos;
    private CompoundNBT state;

    public UpdateGroupStatePacket(PortalGroup group){
        this.pos = group.shape.frame.get(0);
        this.state = group.writeClientState();
    }

    public UpdateGroupStatePacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        buffer.writeBlockPos(this.pos);
        buffer.writeNbt(this.state);
    }

    @Override
    public void read(PacketBuffer buffer){
        this.pos = buffer.readBlockPos();
        this.state = buffer.readNbt();
    }

    @Override
    public void handle(PacketContext context){
        PortalGroup group = PortalGroupCapability.get(context.getWorld()).getGroup(this.pos);
        if(group != null)
            group.readState(this.state);
    }
}
