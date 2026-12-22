package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * Copies a target from a target device to a portal.
 * <p>
 * Created 11/5/2020 by SuperMartijn642
 */
public class PortalAddTargetPacket extends PortalGroupPacket {

    private InteractionHand hand;
    private UUID target;
    private int before;

    /**
     * @param target id of the target in the target device
     * @param before the target ends up in front of the slot with this index, {@code -1} for the first free slot
     */
    public PortalAddTargetPacket(PortalGroup group, InteractionHand hand, UUID target, int before){
        super(group);
        this.hand = hand;
        this.target = target;
        this.before = before;
    }

    public PortalAddTargetPacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeEnum(this.hand);
        buffer.writeUUID(this.target);
        buffer.writeInt(this.before);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.hand = buffer.readEnum(InteractionHand.class);
        this.target = buffer.readUUID();
        this.before = buffer.readInt();
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        ItemStack stack = context.getSendingPlayer().getItemInHand(this.hand);
        if(stack.isEmpty() || !(stack.getItem() instanceof TargetDeviceItem))
            return;
        int index = TargetDeviceItem.getTargetIndex(stack, this.target);
        if(index < 0)
            return;
        int slot = group.addTarget(TargetDeviceItem.getTargets(stack).get(index).copy());
        if(slot >= 0 && this.before >= 0)
            group.moveTarget(slot, this.before);
    }
}
