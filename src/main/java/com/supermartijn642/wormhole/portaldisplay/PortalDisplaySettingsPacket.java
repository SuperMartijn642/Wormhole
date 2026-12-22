package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.core.network.BlockPosBasePacket;
import com.supermartijn642.core.network.PacketContext;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;

import java.io.IOException;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplaySettingsPacket extends BlockPosBasePacket {

    private PortalDisplaySettings settings;

    /**
     * @param pos position of any display in the screen
     */
    public PortalDisplaySettingsPacket(BlockPos pos, PortalDisplaySettings settings){
        super(pos);
        this.settings = settings;
    }

    public PortalDisplaySettingsPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        super.write(buffer);
        buffer.writeCompoundTag(this.settings.write());
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        NBTTagCompound tag;
        try{
            tag = buffer.readCompoundTag();
        }catch(IOException e){
            throw new RuntimeException(e);
        }
        this.settings = PortalDisplaySettings.read(tag == null ? new NBTTagCompound() : tag);
    }

    @Override
    protected void handle(BlockPos pos, PacketContext context){
        EntityPlayer player = context.getPlayer();
        if(player == null)
            return;
        // The same range as later versions' canInteractWith(pos, 4)
        double range = player.getEntityAttribute(EntityPlayer.REACH_DISTANCE).getAttributeValue() + (player.isCreative() ? 0.5 : 0) + 4;
        double x = player.posX - pos.getX() - 0.5, y = player.posY + player.getEyeHeight() - pos.getY() - 0.5, z = player.posZ - pos.getZ() - 0.5;
        if(x * x + y * y + z * z >= range * range || !player.world.isBlockLoaded(pos))
            return;
        // The linked portal can only be changed with a target device
        TileEntity entity = player.world.getTileEntity(pos);
        if(entity instanceof PortalDisplayBlockEntity)
            ((PortalDisplayBlockEntity)entity).setSettings(this.settings.withLink(((PortalDisplayBlockEntity)entity).getSettings().link));
    }
}
