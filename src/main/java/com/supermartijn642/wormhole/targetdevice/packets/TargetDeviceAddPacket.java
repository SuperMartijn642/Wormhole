package com.supermartijn642.wormhole.targetdevice.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.TargetDevicePacket;
import com.supermartijn642.wormhole.portal.PortalTarget;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Created 10/25/2020 by SuperMartijn642
 */
public class TargetDeviceAddPacket extends TargetDevicePacket {

    private String name;

    public TargetDeviceAddPacket(InteractionHand hand, String name){
        super(hand);
        this.name = name;
    }

    public TargetDeviceAddPacket(){
    }

    @Override
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeUtf(this.name);
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        this.name = PortalTarget.limitName(buffer.readUtf());
    }

    @Override
    public boolean verify(PacketContext context){
        return !this.name.isEmpty();
    }

    @Override
    protected void handle(ItemStack targetDevice, PacketContext context){
        List<PortalTarget> targets = TargetDeviceItem.getTargets(targetDevice);
        if(targets.size() < TargetDeviceItem.getMaxTargetCount(targetDevice)){
            Player player = context.getSendingPlayer();
            TargetDeviceItem.addTarget(targetDevice, new PortalTarget(player.level(), player.blockPosition(), Math.round(player.getYRot() / 90) * 90, this.name));
        }
    }
}
