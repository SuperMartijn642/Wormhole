package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.DyeColor;

import java.util.UUID;

/**
 * Created 11/15/2020 by SuperMartijn642
 */
public class PortalColorTargetPacket extends PortalGroupPacket {

    private UUID target;
    private DyeColor color;

    /**
     * @param color the new color, {@code null} for random
     */
    public PortalColorTargetPacket(PortalGroup group, UUID target, DyeColor color){
        super(group);
        this.target = target;
        this.color = color;
    }

    public PortalColorTargetPacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeUUID(this.target);
        buffer.writeInt(this.color == null ? -1 : this.color.getId());
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.target = buffer.readUUID();
        int color = buffer.readInt();
        this.color = color < 0 ? null : DyeColor.byId(color);
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        int index = group.getTargetIndex(this.target);
        if(index >= 0)
            group.setTarget(index, group.getTarget(index).withColor(this.color));
    }
}
