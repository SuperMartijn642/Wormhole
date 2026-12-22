package com.supermartijn642.wormhole.portal.packets;

import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.packet.PortalGroupPacket;
import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalSettings;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fml.common.network.ByteBufUtils;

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
        ByteBufUtils.writeTag(buffer, this.settings.write());
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        NBTTagCompound tag = ByteBufUtils.readTag(buffer);
        // Unknown values become the default ones and the name gets limited
        this.settings = PortalSettings.read(tag == null ? new NBTTagCompound() : tag);
    }

    @Override
    protected void handle(PortalGroup group, PacketContext context){
        group.setSettings(this.settings);
    }
}
