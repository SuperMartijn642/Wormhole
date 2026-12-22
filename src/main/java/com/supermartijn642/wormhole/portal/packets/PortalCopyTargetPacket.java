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
 * Copies a target from a portal to a target device.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalCopyTargetPacket extends PortalGroupPacket {

    private EnumHand hand;
    private UUID target;
    private int before;

    /**
     * @param target id of the target in the portal
     * @param before the target ends up in front of the target with this index in the device, {@code -1} for the end
     */
    public PortalCopyTargetPacket(PortalGroup group, EnumHand hand, UUID target, int before){
        super(group);
        this.hand = hand;
        this.target = target;
        this.before = before;
    }

    public PortalCopyTargetPacket(){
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
        int index = group.getTargetIndex(this.target);
        int count = TargetDeviceItem.getTargets(stack).size();
        if(index < 0 || count >= TargetDeviceItem.getMaxTargetCount(stack))
            return;
        TargetDeviceItem.addTarget(stack, group.getTarget(index).copy());
        if(this.before >= 0)
            TargetDeviceItem.moveTarget(stack, count, this.before);
    }
}
