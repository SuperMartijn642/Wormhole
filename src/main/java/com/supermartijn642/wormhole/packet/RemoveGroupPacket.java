package com.supermartijn642.wormhole.packet;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class RemoveGroupPacket implements BasePacket {

    private BlockPos pos;

    public RemoveGroupPacket(PortalGroup group){
        this.pos = group.shape.frame.get(0);
    }

    public RemoveGroupPacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        buffer.writeBlockPos(this.pos);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        this.pos = buffer.readBlockPos();
    }

    @Override
    public void handle(PacketContext context){
        PortalGroupCapability groups = PortalGroupCapability.get(context.getWorld());
        PortalGroup group = groups.getGroup(this.pos);
        if(group != null)
            groups.remove(group);
    }
}
