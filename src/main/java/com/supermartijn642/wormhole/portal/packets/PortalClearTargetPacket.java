package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/**
 * Created 11/5/2020 by SuperMartijn642
 */
public class PortalClearTargetPacket extends PortalGroupPacket {

    private UUID target;

    public PortalClearTargetPacket(PortalGroup group, UUID target){
        super(group);
        this.target = target;
    }

    public PortalClearTargetPacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeUUID(this.target);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.target = buffer.readUUID();
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        int index = group.getTargetIndex(this.target);
        if(index >= 0)
            group.clearTarget(index);
    }
}
