package com.supermartijn642.wormhole.redstoneport;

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
public class RedstonePortSettingsPacket extends BlockPosBasePacket {

    private RedstonePortSettings settings;

    public RedstonePortSettingsPacket(BlockPos pos, RedstonePortSettings settings){
        super(pos);
        this.settings = settings;
    }

    public RedstonePortSettingsPacket(){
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
        this.settings = RedstonePortSettings.read(tag == null ? new NBTTagCompound() : tag);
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
        TileEntity entity = player.world.getTileEntity(pos);
        if(entity instanceof RedstonePortBlockEntity)
            ((RedstonePortBlockEntity)entity).setSettings(this.settings);
    }
}
