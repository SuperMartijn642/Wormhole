package com.supermartijn642.wormhole.packet;

import com.supermartijn642.core.network.BlockPosBasePacket;
import com.supermartijn642.core.network.PacketContext;
import com.supermartijn642.wormhole.PortalGroupCapability;
import com.supermartijn642.wormhole.portal.PortalGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

/**
 * Created 10/8/2020 by SuperMartijn642
 */
public abstract class PortalGroupPacket extends BlockPosBasePacket {

    /**
     * Maximum distance between a player and the closest block of a portal to change the portal
     */
    private static final int MAX_DISTANCE = 10;

    public PortalGroupPacket(PortalGroup group){
        this.pos = group.shape.frame.get(0);
    }

    public PortalGroupPacket(){
    }

    @Override
    protected void handle(BlockPos pos, PacketContext context){
        PlayerEntity player = context.getSendingPlayer();
        if(player == null)
            return;
        World level = context.getWorld();
        if(level == null)
            return;
        PortalGroupCapability groups = level.getCapability(PortalGroupCapability.CAPABILITY).orElse(null);
        if(groups == null)
            return;
        PortalGroup group = groups.getGroup(this.pos);
        if(group == null || !isNearPortal(player, group))
            return;
        this.handle(group, context);
    }

    private static boolean isNearPortal(PlayerEntity player, PortalGroup group){
        for(BlockPos pos : group.shape.frame){
            if(player.position().distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= MAX_DISTANCE * MAX_DISTANCE)
                return true;
        }
        return false;
    }

    protected abstract void handle(PortalGroup group, PacketContext context);
}
