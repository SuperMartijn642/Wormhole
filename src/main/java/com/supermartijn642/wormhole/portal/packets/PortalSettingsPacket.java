package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalSettings;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalSettingsPacket extends PortalGroupPacket {

    private PortalSettings settings;

    public PortalSettingsPacket(PortalGroup group, PortalSettings settings){
        super(group);
        this.settings = settings;
    }

    public PortalSettingsPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeNbt(this.settings.write());
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        CompoundNBT tag = buffer.readNbt();
        // Unknown values become the default ones and the name gets limited
        this.settings = PortalSettings.read(tag == null ? new CompoundNBT() : tag);
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        group.setSettings(this.settings);
    }
}
