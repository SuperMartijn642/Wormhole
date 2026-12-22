package com.supermartijn642.wormhole;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.portal.*;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.SoundEvents;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.energy.CapabilityEnergy;

import javax.annotation.Nullable;
import java.util.Objects;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class StabilizerBlockEntity extends PortalGroupBlockEntity implements ITargetCellEntity, IEnergyCellEntity {

    private final TargetList targets = new TargetList(this::getTargetCapacity);
    private int energy = 0;
    /**
     * Settings of the portal, {@code null} if nothing was changed
     */
    private PortalSettings settings;

    public StabilizerBlockEntity(){
        super(Wormhole.stabilizer_tile);
    }

    @Override
    public void update(){
        super.update();
        if(!this.world.isRemote && this.getBlockState().getBlock() instanceof StabilizerBlock && this.hasGroup() != this.getBlockState().getValue(StabilizerBlock.ON_PROPERTY))
            this.world.setBlockState(this.pos, Wormhole.portal_stabilizer.getDefaultState().withProperty(StabilizerBlock.ON_PROPERTY, this.hasGroup()), 2);
    }

    /**
     * Turns the frame around this stabilizer into a portal.
     */
    public void formPortal(EntityPlayer player){
        PortalShape shape = PortalShape.find(this.world, this.pos);
        if(shape == null)
            FrameProblem.find(this.world, this.pos).show((EntityPlayerMP)player);
        else{
            PortalGroupCapability.get(this.world).add(shape);
            WormholeAdvancements.PORTAL.award((EntityPlayerMP)player);
            this.world.playSound(null, this.pos, SoundEvents.BLOCK_END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, 1, 1);
            player.sendStatusMessage(TextComponents.translation("wormhole.portal_stabilizer.success").color(TextFormatting.WHITE).get(), true);
        }
    }

    /**
     * @return the settings for the portal this stabilizer is part of, or {@code null} if it has none
     */
    public PortalSettings getSettings(){
        return this.settings;
    }

    public void setSettings(PortalSettings settings){
        if(PortalSettings.DEFAULT.equals(settings))
            settings = null;
        if(!Objects.equals(settings, this.settings)){
            this.settings = settings;
            this.markDirty();
        }
    }

    @Override
    public int getTargetCapacity(){
        return WormholeConfig.stabilizerTargetCapacity.get();
    }

    @Override
    public PortalTarget getTarget(int index){
        return this.targets.get(index);
    }

    @Override
    public void setTarget(int index, PortalTarget target){
        this.targets.set(index, target);
        this.dataChanged();
    }

    @Override
    public int getNonNullTargetCount(){
        return this.targets.getTargetCount();
    }

    @Override
    public int receiveEnergy(int maxReceive, boolean simulate, boolean fromGroup){
        if(!fromGroup && this.hasGroup())
            return this.getGroup().receiveEnergy(maxReceive, simulate);

        int absorb = Math.max(0, Math.min(this.getMaxEnergyStored(true) - this.energy, maxReceive));
        if(!simulate && absorb > 0){
            this.energy += absorb;
            this.energyChanged();
        }
        return absorb;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean simulate, boolean fromGroup){
        if(!fromGroup)
            return 0;
        int drain = Math.max(0, Math.min(this.energy, maxExtract));
        if(!simulate && drain > 0){
            this.energy -= drain;
            this.energyChanged();
        }
        return drain;
    }

    @Override
    public int getEnergyStored(boolean fromGroup){
        if(!fromGroup && this.hasGroup())
            return this.getGroup().getStoredEnergy();

        return Math.min(this.energy, this.getMaxEnergyStored(true));
    }

    @Override
    public int getMaxEnergyStored(boolean fromGroup){
        if(!fromGroup && this.hasGroup())
            return this.getGroup().getEnergyCapacity();

        return WormholeConfig.stabilizerEnergyCapacity.get();
    }

    @Override
    public boolean canExtract(){
        return false;
    }

    @Override
    public boolean canReceive(){
        return true;
    }

    @Override
    public boolean hasCapability(Capability<?> cap, @Nullable EnumFacing side){
        return cap == CapabilityEnergy.ENERGY || super.hasCapability(cap, side);
    }

    @Override
    public <T> T getCapability(Capability<T> cap, EnumFacing side){
        if(cap == CapabilityEnergy.ENERGY)
            return CapabilityEnergy.ENERGY.cast(this);
        return super.getCapability(cap, side);
    }

    @Override
    protected NBTTagCompound writeData(){
        NBTTagCompound tag = super.writeData();
        tag.setTag("targets", this.targets.write());
        tag.setInteger("energy", this.energy);
        if(this.settings != null)
            tag.setTag("settings", this.settings.write());
        return tag;
    }

    @Override
    protected void readData(NBTTagCompound tag){
        super.readData(tag);
        this.targets.read(tag.getCompoundTag("targets"));
        this.energy = tag.hasKey("energy") ? tag.getInteger("energy") : 0;
        this.settings = tag.hasKey("settings") ? PortalSettings.read(tag.getCompoundTag("settings")) : null;

        if(tag.hasKey("group")){ // for older versions
            NBTTagCompound groupTag = tag.getCompoundTag("group");
            if(groupTag.hasKey("target"))
                this.targets.set(0, PortalTarget.read(groupTag.getCompoundTag("target")));
        }
    }
}
