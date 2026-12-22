package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.DyeColor;
import net.minecraft.item.DyeItem;
import net.minecraft.util.Hand;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class PortalBlockEntity extends PortalGroupBlockEntity {

    public PortalBlockEntity(){
        super(Wormhole.portal_tile);
    }

    public void teleport(Entity entity){
        if(this.hasGroup())
            this.getGroup().teleport(entity);
    }

    public boolean activate(PlayerEntity player, Hand hand){
        if(player.getItemInHand(hand).getItem() instanceof DyeItem){
            DyeColor color = ((DyeItem)player.getItemInHand(hand).getItem()).getDyeColor();
            if(this.hasGroup() && this.getGroup().getActiveTarget() != null){
                PortalGroup group = this.getGroup();
                PortalTarget target = group.getTarget(group.getActiveTargetIndex());
                if(target != null)
                    group.setTarget(group.getActiveTargetIndex(), target.withColor(color));
            }
            return true;
        }
        return false;
    }

    @Override
    public void onBreak(){
        // A portal which is closing removes its portal blocks itself
        if(this.hasGroup() && this.getGroup().isActive())
            this.getGroup().deactivate();
    }
}
