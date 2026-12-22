package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.network.PacketBuffer;

import java.util.UUID;

/**
 * Created 11/15/2020 by SuperMartijn642
 */
public class PortalColorTargetPacket extends PortalGroupPacket {

    private UUID target;
    private EnumDyeColor color;

    /**
     * @param color the new color, {@code null} for random
     */
    public PortalColorTargetPacket(PortalGroup group, UUID target, EnumDyeColor color){
        super(group);
        this.target = target;
        this.color = color;
    }

    public PortalColorTargetPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeUniqueId(this.target);
        buffer.writeInt(this.color == null ? -1 : this.color.getDyeDamage());
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        this.target = buffer.readUniqueId();
        int color = buffer.readInt();
        this.color = color < 0 ? null : EnumDyeColor.byDyeDamage(color);
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        int index = group.getTargetIndex(this.target);
        if(index >= 0)
            group.setTarget(index, group.getTarget(index).withColor(this.color));
    }
}
