package com.supermartijn642.wormhole.targetdevice.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.TargetDevicePacket;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.Hand;

import java.util.List;

/**
 * Created 10/25/2020 by SuperMartijn642
 */
public class TargetDeviceAddPacket extends TargetDevicePacket {

    private String name;

    public TargetDeviceAddPacket(Hand hand, String name){
        super(hand);
        this.name = name;
    }

    public TargetDeviceAddPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeUtf(this.name);
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        this.name = PortalTarget.limitName(buffer.readUtf(32767));
    }

    @Override
    public boolean verify(PacketContext context){
        return !this.name.isEmpty();
    }

    @Override
    protected void handle(ItemStack targetDevice, PacketContext context){
        List<PortalTarget> targets = TargetDeviceItem.getTargets(targetDevice);
        if(targets.size() < TargetDeviceItem.getMaxTargetCount(targetDevice)){
            PlayerEntity player = context.getSendingPlayer();
            TargetDeviceItem.addTarget(targetDevice, new PortalTarget(player.level, player.getCommandSenderBlockPosition(), Math.round(player.yRot / 90) * 90, this.name));
        }
    }
}
