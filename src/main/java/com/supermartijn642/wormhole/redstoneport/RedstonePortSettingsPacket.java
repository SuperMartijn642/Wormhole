package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.core.network.BlockPosBasePacket;
import com.supermartijn642.core.network.PacketContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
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
    public void write(FriendlyByteBuf buffer){
        super.write(buffer);
        buffer.writeNbt(this.settings.write());
    }

    @Override
    public void read(FriendlyByteBuf buffer){
        super.read(buffer);
        CompoundTag tag = buffer.readNbt();
        this.settings = RedstonePortSettings.read(tag == null ? new CompoundTag() : tag);
    }

    @Override
    protected void handle(BlockPos pos, PacketContext context){
        Player player = context.getSendingPlayer();
        if(player == null)
            return;
        // The same range as Forge's canInteractWith(pos, 4), which 1.18 and 1.18.1 don't have yet
        double range = player.getAttributeValue(ForgeMod.REACH_DISTANCE.get()) + (player.isCreative() ? 0.5 : 0) + 4;
        if(player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) < range * range && player.level.getBlockEntity(pos) instanceof RedstonePortBlockEntity entity)
            entity.setSettings(this.settings);
    }
}
