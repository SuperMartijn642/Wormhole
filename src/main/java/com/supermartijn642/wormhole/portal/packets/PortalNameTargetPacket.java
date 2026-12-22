package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.network.FriendlyByteBuf;

import java.util.UUID;

/**
 * Created 11/5/2020 by SuperMartijn642
 */
public class PortalNameTargetPacket extends PortalGroupPacket {

    private UUID target;
    private String name;

    public PortalNameTargetPacket(PortalGroup group, UUID target, String name){
        super(group);
        this.target = target;
        this.name = name;
    }

    public PortalNameTargetPacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeUUID(this.target);
        buffer.writeUtf(this.name);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.target = buffer.readUUID();
        this.name = PortalTarget.limitName(buffer.readUtf());
    }

    @Override
    public boolean verify(PacketContext context){
        return !this.name.isEmpty();
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        int index = group.getTargetIndex(this.target);
        if(index >= 0)
            group.setTarget(index, group.getTarget(index).withName(this.name));
    }
}
