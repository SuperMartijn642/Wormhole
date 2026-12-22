package com.supermartijn642.wormhole.targetdevice.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.TargetDevicePacket;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class TargetDeviceColorPacket extends TargetDevicePacket {

    private UUID target;
    private DyeColor color;

    /**
     * @param color the new color, {@code null} for random
     */
    public TargetDeviceColorPacket(InteractionHand hand, UUID target, DyeColor color){
        super(hand);
        this.target = target;
        this.color = color;
    }

    public TargetDeviceColorPacket(){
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
    protected void handle(ItemStack targetDevice, PacketContext context){
        TargetDeviceItem.changeTargetColor(targetDevice, TargetDeviceItem.getTargetIndex(targetDevice, this.target), this.color);
    }
}
