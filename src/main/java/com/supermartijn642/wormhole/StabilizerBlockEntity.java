package com.supermartijn642.wormhole;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.portal.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvents;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;

import java.util.Objects;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class StabilizerBlockEntity extends PortalGroupBlockEntity implements ITargetCellEntity, IEnergyCellEntity {

    private final LazyOptional<IEnergyStorage> energyCapability = LazyOptional.of(() -> this);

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
        if(!this.level.isClientSide() && this.getBlockState().getBlock() instanceof StabilizerBlock && this.hasGroup() != this.getBlockState().getValue(StabilizerBlock.ON_PROPERTY))
            this.level.setBlock(this.worldPosition, Wormhole.portal_stabilizer.defaultBlockState().setValue(StabilizerBlock.ON_PROPERTY, this.hasGroup()), 2);
    }

    /**
     * Turns the frame around this stabilizer into a portal.
     */
    public void formPortal(PlayerEntity player){
        PortalShape shape = PortalShape.find(this.level, this.worldPosition);
        if(shape == null)
            FrameProblem.find(this.level, this.worldPosition).show((ServerPlayerEntity)player);
        else{
            PortalGroupCapability.get(this.level).add(shape);
            WormholeAdvancements.PORTAL.award((ServerPlayerEntity)player);
            this.level.playSound(null, this.worldPosition, SoundEvents.END_PORTAL_FRAME_FILL, SoundCategory.BLOCKS, 1, 1);
            player.displayClientMessage(TextComponents.translation("wormhole.portal_stabilizer.success").color(TextFormatting.WHITE).get(), true);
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
            this.setChanged();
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
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side){
        //noinspection removal
        if(cap == CapabilityEnergy.ENERGY)
            return this.energyCapability.cast();
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps(){
        super.invalidateCaps();
        this.energyCapability.invalidate();
    }

    @Override
    protected CompoundNBT writeData(){
        CompoundNBT tag = super.writeData();
        tag.put("targets", this.targets.write());
        tag.putInt("energy", this.energy);
        if(this.settings != null)
            tag.put("settings", this.settings.write());
        return tag;
    }

    @Override
    protected void readData(CompoundNBT tag){
        super.readData(tag);
        this.targets.read(tag.getCompound("targets"));
        this.energy = tag.contains("energy") ? tag.getInt("energy") : 0;
        this.settings = tag.contains("settings") ? PortalSettings.read(tag.getCompound("settings")) : null;

        if(tag.contains("group")){ // for older versions
            CompoundNBT groupTag = tag.getCompound("group");
            if(groupTag.contains("target"))
                this.targets.set(0, PortalTarget.read(groupTag.getCompound("target")));
        }
    }
}
