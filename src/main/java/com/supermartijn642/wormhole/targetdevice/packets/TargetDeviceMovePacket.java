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
public class TargetDeviceMovePacket extends TargetDevicePacket {

    private UUID target;
    private int before;

    /**
     * @param before the target ends up in front of the target which has this index now
     */
    public TargetDeviceMovePacket(InteractionHand hand, UUID target, int before){
        super(hand);
        this.target = target;
        this.before = before;
    }

    public TargetDeviceMovePacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeUUID(this.target);
        buffer.writeInt(this.before);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.target = buffer.readUUID();
        this.before = buffer.readInt();
    }

    @Override
    protected void handle(ItemStack targetDevice, PacketContext context){
        TargetDeviceItem.moveTarget(targetDevice, TargetDeviceItem.getTargetIndex(targetDevice, this.target), this.before);
    }
}
