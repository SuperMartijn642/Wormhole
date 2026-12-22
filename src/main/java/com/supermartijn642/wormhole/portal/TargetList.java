package com.supermartijn642.wormhole.portal;

import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Target slots of a block entity. Targets in slots above the capacity can't be used, but are kept in case the capacity gets raised again.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TargetList {

    private final Supplier<Integer> capacity;
    /**
     * May be shorter than the capacity, missing slots are empty
     */
    private final List<PortalTarget> targets = new ArrayList<>();

    public TargetList(Supplier<Integer> capacity){
        this.capacity = capacity;
    }

    public int getCapacity(){
        return this.capacity.get();
    }

    public PortalTarget get(int index){
        return index >= 0 && index < this.getCapacity() && index < this.targets.size() ? this.targets.get(index) : null;
    }

    public void set(int index, PortalTarget target){
        while(this.targets.size() <= index)
            this.targets.add(null);
        this.targets.set(index, target);
    }

    /**
     * @return the number of slots which have a target
     */
    public int getTargetCount(){
        int count = 0;
        for(int i = 0; i < this.getCapacity(); i++){
            if(this.get(i) != null)
                count++;
        }
        return count;
    }

    /**
     * Counts the targets in the block entity data stored on an item.
     */
    public static int getTargetCount(CompoundTag data, int capacity){
        if(data == null)
            return 0;
        CompoundTag targets = data.getCompoundOrEmpty("targets");
        int count = 0;
        for(int i = 0; i < capacity; i++){
            if(targets.contains("target" + i))
                count++;
        }
        return count;
    }

    public void write(ValueOutput output){
        for(int i = 0; i < this.targets.size(); i++){
            if(this.targets.get(i) != null)
                this.targets.get(i).write(output.child("target" + i));
        }
    }

    public void read(ValueInput input){
        this.targets.clear();
        for(int i = 0; i < WormholeConfig.MAX_TARGET_CAPACITY; i++)
            this.targets.add(input.child("target" + i).map(PortalTarget::read).orElse(null));
    }
}
