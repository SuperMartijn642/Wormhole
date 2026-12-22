package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.network.PacketBuffer;

import java.util.UUID;

/**
 * Created 11/5/2020 by SuperMartijn642
 */
public class PortalMoveTargetPacket extends PortalGroupPacket {

    private UUID target;
    private int before;

    /**
     * @param before the target ends up in front of the slot which has this index now
     */
    public PortalMoveTargetPacket(PortalGroup group, UUID target, int before){
        super(group);
        this.target = target;
        this.before = before;
    }

    public PortalMoveTargetPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeUniqueId(this.target);
        buffer.writeInt(this.before);
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        this.target = buffer.readUniqueId();
        this.before = buffer.readInt();
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        int index = group.getTargetIndex(this.target);
        if(index >= 0)
            group.moveTarget(index, this.before);
    }
}
