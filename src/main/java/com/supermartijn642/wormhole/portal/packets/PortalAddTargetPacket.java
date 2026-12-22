package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumHand;

import java.util.UUID;

/**
 * Copies a target from a target device to a portal.
 * <p>
 * Created 11/5/2020 by SuperMartijn642
 */
public class PortalAddTargetPacket extends PortalGroupPacket {

    private EnumHand hand;
    private UUID target;
    private int before;

    /**
     * @param target id of the target in the target device
     * @param before the target ends up in front of the slot with this index, {@code -1} for the first free slot
     */
    public PortalAddTargetPacket(PortalGroup group, EnumHand hand, UUID target, int before){
        super(group);
        this.hand = hand;
        this.target = target;
        this.before = before;
    }

    public PortalAddTargetPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeEnumValue(this.hand);
        buffer.writeUniqueId(this.target);
        buffer.writeInt(this.before);
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        this.hand = buffer.readEnumValue(EnumHand.class);
        this.target = buffer.readUniqueId();
        this.before = buffer.readInt();
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        ItemStack stack = context.getPlayer().getHeldItem(this.hand);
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
