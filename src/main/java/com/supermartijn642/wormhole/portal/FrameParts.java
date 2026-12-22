package com.supermartijn642.wormhole.portal;

import com.supermartijn642.wormhole.DimensionalCoreBlockEntity;
import com.supermartijn642.wormhole.StabilizerBlockEntity;
import com.supermartijn642.wormhole.redstoneport.RedstonePortBlockEntity;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;

import java.util.ArrayList;
import java.util.List;

/**
 * The blocks in the frame of a portal, sorted by what they do. New kinds of frame parts only have to be added here.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class FrameParts {

    /**
     * All blocks of the frame, including the ones in the other lists
     */
    public final List<BlockPos> all = new ArrayList<>();
    public final List<BlockPos> stabilizers = new ArrayList<>();
    public final List<BlockPos> energyCells = new ArrayList<>();
    public final List<BlockPos> targetCells = new ArrayList<>();
    public final List<BlockPos> redstonePorts = new ArrayList<>();
    public final List<BlockPos> dimensionalCores = new ArrayList<>();

    public FrameParts(){
    }

    public FrameParts(NBTTagCompound tag){
        readPositions(tag, "frame", this.all);
        readPositions(tag, "stabilizers", this.stabilizers);
        readPositions(tag, "energyCells", this.energyCells);
        readPositions(tag, "targetCells", this.targetCells);
        readPositions(tag, "redstonePorts", this.redstonePorts);
        readPositions(tag, "dimensionalCores", this.dimensionalCores);
    }

    public void write(NBTTagCompound tag){
        writePositions(tag, "frame", this.all);
        writePositions(tag, "stabilizers", this.stabilizers);
        writePositions(tag, "energyCells", this.energyCells);
        writePositions(tag, "targetCells", this.targetCells);
        writePositions(tag, "redstonePorts", this.redstonePorts);
        writePositions(tag, "dimensionalCores", this.dimensionalCores);
    }

    public void add(BlockPos pos, TileEntity entity){
        this.all.add(pos);
        if(entity instanceof StabilizerBlockEntity)
            this.stabilizers.add(pos);
        if(entity instanceof IEnergyCellEntity)
            this.energyCells.add(pos);
        if(entity instanceof ITargetCellEntity)
            this.targetCells.add(pos);
        if(entity instanceof RedstonePortBlockEntity)
            this.redstonePorts.add(pos);
        if(entity instanceof DimensionalCoreBlockEntity)
            this.dimensionalCores.add(pos);
    }

    public boolean contains(BlockPos pos){
        return this.all.contains(pos);
    }

    static void writePositions(NBTTagCompound tag, String key, List<BlockPos> positions){
        int[] data = new int[positions.size() * 3];
        for(int i = 0; i < positions.size(); i++){
            data[i * 3] = positions.get(i).getX();
            data[i * 3 + 1] = positions.get(i).getY();
            data[i * 3 + 2] = positions.get(i).getZ();
        }
        tag.setIntArray(key, data);
    }

    static void readPositions(NBTTagCompound tag, String key, List<BlockPos> positions){
        if(tag.hasKey(key, Constants.NBT.TAG_COMPOUND)){
            // Use old behaviour to load the data
            NBTTagCompound positionsTag = tag.getCompoundTag(key);
            for(int i = 0; i < positionsTag.getSize(); i++){
                NBTTagCompound pos = positionsTag.getCompoundTag("" + i);
                positions.add(new BlockPos(pos.getInteger("x"), pos.getInteger("y"), pos.getInteger("z")));
            }
            return;
        }
        int[] data = tag.getIntArray(key);
        for(int i = 0; i < data.length / 3; i++)
            positions.add(new BlockPos(data[i * 3], data[i * 3 + 1], data[i * 3 + 2]));
    }
}
