package com.supermartijn642.wormhole.targetdevice.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.TargetDevicePacket;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Created 10/25/2020 by SuperMartijn642
 */
public class TargetDeviceRemovePacket extends TargetDevicePacket {

    private UUID id;

    public TargetDeviceRemovePacket(InteractionHand hand, UUID id){
        super(hand);
        this.id = id;
    }

    public TargetDeviceRemovePacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeUUID(this.id);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.id = buffer.readUUID();
    }

    @Override
    protected void handle(ItemStack targetDevice, PacketContext context){
        TargetDeviceItem.removeTarget(targetDevice, TargetDeviceItem.getTargetIndex(targetDevice, this.id));
    }
}
