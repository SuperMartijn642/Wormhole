package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import com.supermartijn642.wormhole.portal.PortalLight;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalSurface;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.item.ItemDye;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumHand;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class PortalBlockEntity extends PortalGroupBlockEntity {

    // The block's metadata is used up by the color
    private PortalSurface surface = PortalSurface.NEW;
    private PortalLight light = PortalLight.BRIGHT;

    public PortalBlockEntity(){
        super(Wormhole.portal_tile);
    }

    public PortalSurface getSurface(){
        return this.surface;
    }

    public PortalLight getLight(){
        return this.light;
    }

    public void setSurfaceAndLight(PortalSurface surface, PortalLight light){
        if(surface == this.surface && light == this.light)
            return;
        this.surface = surface;
        this.light = light;
        this.world.checkLight(this.pos);
        this.dataChanged();
    }

    public void teleport(Entity entity){
        if(this.hasGroup())
            this.getGroup().teleport(entity);
    }

    public boolean activate(EntityPlayer player, EnumHand hand){
        if(player.getHeldItem(hand).getItem() instanceof ItemDye){
            EnumDyeColor color = EnumDyeColor.byDyeDamage(player.getHeldItem(hand).getMetadata());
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

    @Override
    protected NBTTagCompound writeData(){
        NBTTagCompound tag = super.writeData();
        tag.setString("surface", this.surface.getName());
        tag.setString("light", this.light.getName());
        return tag;
    }

    @Override
    protected void readData(NBTTagCompound tag){
        super.readData(tag);
        PortalSurface surface = PortalSettings.readEnum(tag, "surface", PortalSurface.values(), PortalSurface.NEW);
        PortalLight light = PortalSettings.readEnum(tag, "light", PortalLight.values(), PortalLight.BRIGHT);
        if(surface == this.surface && light == this.light)
            return;
        this.surface = surface;
        this.light = light;
        if(this.world != null && this.world.isRemote){
            this.world.checkLight(this.pos);
            this.world.markBlockRangeForRenderUpdate(this.pos, this.pos);
        }
    }
}
