package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.core.network.BlockPosBasePacket;
import com.supermartijn642.core.network.PacketContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.common.ForgeMod;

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
        buffer.writeNbt(this.settings.write());
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        CompoundNBT tag = buffer.readNbt();
        this.settings = RedstonePortSettings.read(tag == null ? new CompoundNBT() : tag);
    }

    @Override
    protected void handle(BlockPos pos, PacketContext context){
        PlayerEntity player = context.getSendingPlayer();
        if(player == null)
            return;
        // The same range as later versions' canInteractWith(pos, 4)
        double range = player.getAttributeValue(ForgeMod.REACH_DISTANCE.get()) + (player.isCreative() ? 0.5 : 0) + 4;
        if(player.getEyePosition(1).distanceToSqr(Vector3d.atCenterOf(pos)) >= range * range)
            return;
        TileEntity entity = player.level.getBlockEntity(pos);
        if(entity instanceof RedstonePortBlockEntity)
            ((RedstonePortBlockEntity)entity).setSettings(this.settings);
    }
}
