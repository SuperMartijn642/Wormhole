package com.supermartijn642.wormhole;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.energycell.EnergyCellEnergyHandlerWrapper;
import com.supermartijn642.wormhole.portal.*;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.Objects;

/**
 * Created 7/21/2020 by SuperMartijn642
 */
public class StabilizerBlockEntity extends PortalGroupBlockEntity implements ITargetCellEntity, IEnergyCellEntity {

    private final SnapshotJournal<Integer> snapshotJournal = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot(){
            return StabilizerBlockEntity.this.energy;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot){
            StabilizerBlockEntity.this.energy = snapshot;
        }

        @Override
        protected void onRootCommit(Integer originalState){
            if(originalState != StabilizerBlockEntity.this.energy)
                StabilizerBlockEntity.this.energyChanged();
        }
    };
    public final EnergyHandler energyHandler = new EnergyCellEnergyHandlerWrapper(this);

    private final TargetList targets = new TargetList(this::getTargetCapacity);
    private int energy = 0;
    /**
     * Settings of the portal, {@code null} if nothing was changed
     */
    private PortalSettings settings;

    public StabilizerBlockEntity(BlockPos pos, BlockState state){
        super(Wormhole.stabilizer_tile, pos, state);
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
    public void formPortal(Player player){
        PortalShape shape = PortalShape.find(this.level, this.worldPosition);
        if(shape == null)
            FrameProblem.find(this.level, this.worldPosition).show((ServerPlayer)player);
        else{
            PortalGroupCapability.get(this.level).add(shape);
            WormholeAdvancements.PORTAL.award((ServerPlayer)player);
            this.level.playSound(null, this.worldPosition, SoundEvents.END_PORTAL_FRAME_FILL, SoundSource.BLOCKS, 1, 1);
            player.displayClientMessage(TextComponents.translation("wormhole.portal_stabilizer.success").color(ChatFormatting.WHITE).get(), true);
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
    public int receiveEnergy(int maxReceive, boolean fromGroup, TransactionContext transaction){
        if(!fromGroup && this.hasGroup())
            return this.getGroup().receiveEnergy(maxReceive, transaction);

        int absorb = Math.max(0, Math.min(this.getMaxEnergyStored(true) - this.energy, maxReceive));
        if(absorb > 0){
            this.snapshotJournal.updateSnapshots(transaction);
            this.energy += absorb;
        }
        return absorb;
    }

    @Override
    public int extractEnergy(int maxExtract, boolean fromGroup, TransactionContext transaction){
        if(!fromGroup)
            return 0;
        int drain = Math.min(this.energy, maxExtract);
        if(drain > 0){
            if(transaction != null)
                this.snapshotJournal.updateSnapshots(transaction);
            this.energy -= drain;
            if(transaction == null)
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
    public void setEnergyStored(int energy){
        this.energy = energy;
    }

    @Override
    public int getMaxEnergyStored(boolean fromGroup){
        if(!fromGroup && this.hasGroup())
            return this.getGroup().getEnergyCapacity();

        return WormholeConfig.stabilizerEnergyCapacity.get();
    }

    @Override
    protected void writeData(ValueOutput output){
        super.writeData(output);
        this.targets.write(output.child("targets"));
        output.putInt("energy", this.energy);
        if(this.settings != null)
            output.store("settings", CompoundTag.CODEC, this.settings.write());
    }

    @Override
    protected void readData(ValueInput input){
        super.readData(input);
        this.targets.read(input.childOrEmpty("targets"));
        this.energy = input.getIntOr("energy", 0);
        this.settings = input.read("settings", CompoundTag.CODEC).map(PortalSettings::read).orElse(null);
    }
}
