package com.supermartijn642.wormhole.portaldisplay;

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
        buffer.writeNbt(this.settings.write());
    }

    @Override
    public void read(PacketBuffer buffer){
        super.read(buffer);
        CompoundNBT tag = buffer.readNbt();
        this.settings = PortalDisplaySettings.read(tag == null ? new CompoundNBT() : tag);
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
        // The linked portal can only be changed with a target device
        TileEntity entity = player.level.getBlockEntity(pos);
        if(entity instanceof PortalDisplayBlockEntity)
            ((PortalDisplayBlockEntity)entity).setSettings(this.settings.withLink(((PortalDisplayBlockEntity)entity).getSettings().link));
    }
}
