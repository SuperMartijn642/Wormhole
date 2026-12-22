package com.supermartijn642.wormhole.targetdevice.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.TargetDevicePacket;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;

import java.util.UUID;

/**
 * Created 10/25/2020 by SuperMartijn642
 */
public class TargetDeviceNamePacket extends TargetDevicePacket {

    private UUID target;
    private String name;

    public TargetDeviceNamePacket(EnumHand hand, UUID target, String name){
        super(hand);
        this.target = target;
        this.name = name;
    }

    public TargetDeviceNamePacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeUniqueId(this.target);
        buffer.writeString(this.name);
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        this.target = buffer.readUniqueId();
        this.name = PortalTarget.limitName(buffer.readString(32767));
    }

    @Override
    public boolean verify(PacketContext context){
        return !this.name.isEmpty();
    }

    @Override
    protected void handle(ItemStack targetDevice, PacketContext context){
        TargetDeviceItem.changeTargetName(targetDevice, TargetDeviceItem.getTargetIndex(targetDevice, this.target), this.name);
    }
}
