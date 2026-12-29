package com.supermartijn642.wormhole.energycell;

import com.supermartijn642.wormhole.portal.IEnergyCellEntity;
import com.supermartijn642.wormhole.portal.PortalGroupBlockEntity;
import net.fabricmc.fabric.api.transfer.v1.transaction.TransactionContext;
import net.fabricmc.fabric.api.transfer.v1.transaction.base.SnapshotParticipant;
import team.reborn.energy.api.EnergyStorage;

import java.util.HashMap;
import java.util.Map;

/**
 * Created 25/03/2023 by SuperMartijn642
 */
public class EnergyHolderEnergyStorageWrapper extends SnapshotParticipant<Map<EnergyHolder,Integer>> implements EnergyStorage {

    private final EnergyHolder holder;

    public EnergyHolderEnergyStorageWrapper(EnergyHolder holder){
        this.holder = holder;
    }

    @Override
    protected Map<EnergyHolder,Integer> createSnapshot(){
        Map<EnergyHolder,Integer> snapshot = new HashMap<>();
        // Energy inserted into a part of a portal ends up in any of the portal's cells
        if(this.holder instanceof IEnergyCellEntity && this.holder instanceof PortalGroupBlockEntity entity && entity.hasGroup()){
            for(IEnergyCellEntity cell : entity.getGroup().getEnergyCells())
                snapshot.put(cell, cell.getEnergyStored(true));
        }else
            snapshot.put(this.holder, this.holder.getEnergyStored());
        return snapshot;
    }

    @Override
    protected void readSnapshot(Map<EnergyHolder,Integer> snapshot){
        snapshot.forEach(EnergyHolder::setEnergyStored);
    }

    @Override
    public boolean supportsInsertion(){
        return this.holder.canReceive();
    }

    @Override
    public long insert(long maxAmount, TransactionContext transaction){
        this.updateSnapshots(transaction);
        return this.holder.receiveEnergy((int)Math.min(maxAmount, Integer.MAX_VALUE), false);
    }

    @Override
    public boolean supportsExtraction(){
        return this.holder.canExtract();
    }

    @Override
    public long extract(long maxAmount, TransactionContext transaction){
        this.updateSnapshots(transaction);
        return this.holder.extractEnergy((int)Math.min(maxAmount, Integer.MAX_VALUE), false);
    }

    @Override
    public long getAmount(){
        // Generators keep the energy above a lowered capacity, which the snapshot needs to see
        return Math.min(this.holder.getEnergyStored(), this.holder.getMaxEnergyStored());
    }

    @Override
    public long getCapacity(){
        return this.holder.getMaxEnergyStored();
    }
}
