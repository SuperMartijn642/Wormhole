package com.supermartijn642.wormhole.targetdevice.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.TargetDevicePacket;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;

import java.util.UUID;

/**
 * Created 10/25/2020 by SuperMartijn642
 */
public class TargetDeviceRemovePacket extends TargetDevicePacket {

    private UUID id;

    public TargetDeviceRemovePacket(EnumHand hand, UUID id){
        super(hand);
        this.id = id;
    }

    public TargetDeviceRemovePacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeUniqueId(this.id);
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        this.id = buffer.readUniqueId();
    }

    @Override
    protected void handle(ItemStack targetDevice, PacketContext context){
        TargetDeviceItem.removeTarget(targetDevice, TargetDeviceItem.getTargetIndex(targetDevice, this.id));
    }
}
