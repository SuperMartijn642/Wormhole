package com.supermartijn642.wormhole.portal;

import com.google.common.collect.Lists;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.PortalBlockEntity;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumDyeColor;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import java.util.*;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
public class PortalShape {

    public static final Map<EnumFacing.Axis,List<BlockPos>> DIRECT_OFFSETS = new EnumMap<>(EnumFacing.Axis.class);
    private static final Map<EnumFacing.Axis,List<BlockPos>> INDIRECT_OFFSETS = new EnumMap<>(EnumFacing.Axis.class);
    static final Map<EnumFacing.Axis,List<BlockPos>> ALL_OFFSETS = new EnumMap<>(EnumFacing.Axis.class);

    static{
        DIRECT_OFFSETS.put(EnumFacing.Axis.X, Lists.newArrayList(BlockPos.ORIGIN.up(), BlockPos.ORIGIN.down(), BlockPos.ORIGIN.north(), BlockPos.ORIGIN.south()));
        DIRECT_OFFSETS.put(EnumFacing.Axis.Y, Lists.newArrayList(BlockPos.ORIGIN.north(), BlockPos.ORIGIN.east(), BlockPos.ORIGIN.south(), BlockPos.ORIGIN.west()));
        DIRECT_OFFSETS.put(EnumFacing.Axis.Z, Lists.newArrayList(BlockPos.ORIGIN.up(), BlockPos.ORIGIN.down(), BlockPos.ORIGIN.east(), BlockPos.ORIGIN.west()));

        INDIRECT_OFFSETS.put(EnumFacing.Axis.X, Lists.newArrayList(BlockPos.ORIGIN.up().north(), BlockPos.ORIGIN.up().south(), BlockPos.ORIGIN.down().north(), BlockPos.ORIGIN.down().south()));
        INDIRECT_OFFSETS.put(EnumFacing.Axis.Y, Lists.newArrayList(BlockPos.ORIGIN.north().east(), BlockPos.ORIGIN.north().west(), BlockPos.ORIGIN.south().east(), BlockPos.ORIGIN.south().west()));
        INDIRECT_OFFSETS.put(EnumFacing.Axis.Z, Lists.newArrayList(BlockPos.ORIGIN.up().east(), BlockPos.ORIGIN.up().west(), BlockPos.ORIGIN.down().east(), BlockPos.ORIGIN.down().west()));

        for(EnumFacing.Axis axis : EnumFacing.Axis.values()){
            List<BlockPos> pos = new ArrayList<>();
            pos.addAll(DIRECT_OFFSETS.get(axis));
            pos.addAll(INDIRECT_OFFSETS.get(axis));
            ALL_OFFSETS.put(axis, pos);
        }
    }

    public static PortalShape find(IBlockAccess level, BlockPos center){
        for(EnumFacing.Axis axis : EnumFacing.Axis.values()){
            PortalShape shape = find(level, center, axis);
            if(shape != null)
                return shape;
        }
        return null;
    }

    private static PortalShape find(IBlockAccess level, BlockPos center, EnumFacing.Axis axis){
        for(BlockPos offset : ALL_OFFSETS.get(axis)){
            IBlockState offsetBlock = level.getBlockState(center.add(offset));
            if(offsetBlock.getBlock().isAir(offsetBlock, level, center.add(offset)) || offsetBlock.getBlock() == Blocks.WATER){
                PortalShape shape = findArea(level, center.add(offset), axis);
                if(shape != null)
                    return shape;
            }
        }
        return null;
    }

    private static PortalShape findArea(IBlockAccess level, BlockPos start, EnumFacing.Axis axis){
        List<BlockPos> next = new LinkedList<>();
        List<BlockPos> current = new LinkedList<>();
        current.add(start);
        List<BlockPos> done = new ArrayList<>();
        FrameParts frame = new FrameParts();
        List<BlockPos> corners = new ArrayList<>();
        while(!current.isEmpty()){
            for(BlockPos pos : current){
                int frames = 0;
                for(BlockPos offset : DIRECT_OFFSETS.get(axis)){
                    BlockPos offPos = pos.add(offset);
                    IBlockState state = level.getBlockState(offPos);
                    TileEntity entity = level.getTileEntity(offPos);
                    if(state.getBlock().isAir(state, level, offPos) || state.getBlock() == Blocks.WATER){
                        if(!done.contains(offPos) && !current.contains(offPos) && !next.contains(offPos))
                            next.add(offPos);
                    }else if(entity instanceof IPortalGroupEntity && !((IPortalGroupEntity)entity).hasGroup()){
                        if(!frame.contains(offPos))
                            frame.add(offPos, entity);
                        frames++;
                    }else
                        return null;
                }
                if(frames >= 2)
                    corners.add(pos);
            }
            if(done.size() + current.size() + next.size() > WormholeConfig.maxPortalSize.get())
                return null;
            done.addAll(current);
            current.clear();
            current.addAll(next);
            next.clear();
        }

        boolean hasAllCorners = collectCorners(level, done, frame, corners, axis);
        if(!hasAllCorners && WormholeConfig.requireCorners.get())
            return null;

        if(frame.stabilizers.isEmpty())
            return null;

        return new PortalShape(axis, done, frame);
    }

    /**
     * Adds the blocks in the corners of the frame.
     * @return whether all corners are part of the frame
     */
    private static boolean collectCorners(IBlockAccess level, List<BlockPos> area, FrameParts frame, List<BlockPos> corners, EnumFacing.Axis axis){
        BlockPos dir1pos = axis == EnumFacing.Axis.Y ? BlockPos.ORIGIN.east() : BlockPos.ORIGIN.up();
        BlockPos dir1neg = axis == EnumFacing.Axis.Y ? BlockPos.ORIGIN.west() : BlockPos.ORIGIN.down();
        BlockPos dir2pos = axis == EnumFacing.Axis.Z ? BlockPos.ORIGIN.east() : BlockPos.ORIGIN.north();
        BlockPos dir2neg = axis == EnumFacing.Axis.Z ? BlockPos.ORIGIN.west() : BlockPos.ORIGIN.south();
        boolean hasAllCorners = true;
        for(BlockPos corner : corners){
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1pos, dir2pos);
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1pos, dir2neg);
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1neg, dir2pos);
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1neg, dir2neg);
        }
        return hasAllCorners;
    }

    private static boolean collectCorner(IBlockAccess level, List<BlockPos> area, FrameParts frame, BlockPos corner, BlockPos dir1, BlockPos dir2){
        if(frame.contains(corner.add(dir1)) && frame.contains(corner.add(dir2))){
            BlockPos pos = corner.add(dir1).add(dir2);
            TileEntity entity = level.getTileEntity(pos);
            if(entity instanceof IPortalGroupEntity ? ((IPortalGroupEntity)entity).hasGroup() : !area.contains(pos))
                return false;
            else if(!frame.contains(pos))
                frame.add(pos, entity);
        }
        return true;
    }

    public final EnumFacing.Axis axis;

    public final List<BlockPos> area = new ArrayList<>();
    public final List<BlockPos> frame;
    public final List<BlockPos> stabilizers;
    public final List<BlockPos> energyCells;
    public final List<BlockPos> targetCells;
    public final List<BlockPos> redstonePorts;
    public final List<BlockPos> dimensionalCores;
    private final FrameParts frameParts;

    /**
     * The distance the portal stretches
     */
    public final double span;
    /**
     * The lowest xyz corner, not necessarily part of the portal
     */
    public final BlockPos minCorner;
    /**
     * The highest xyz corner, not necessarily part of the portal
     */
    public final BlockPos maxCorner;

    public PortalShape(EnumFacing.Axis axis, List<BlockPos> area, FrameParts frameParts){
        this.axis = axis;
        this.area.addAll(area);
        this.frameParts = frameParts;
        this.frame = frameParts.all;
        this.stabilizers = frameParts.stabilizers;
        this.energyCells = frameParts.energyCells;
        this.targetCells = frameParts.targetCells;
        this.redstonePorts = frameParts.redstonePorts;
        this.dimensionalCores = frameParts.dimensionalCores;

        double span = 0;
        int minX = this.frame.get(0).getX(), minY = this.frame.get(0).getY(), minZ = this.frame.get(0).getZ();
        int maxX = this.frame.get(0).getX(), maxY = this.frame.get(0).getY(), maxZ = this.frame.get(0).getZ();
        for(int i = 0; i < this.frame.size(); i++){
            BlockPos pos1 = this.frame.get(i);
            for(int j = i + 1; j < this.frame.size(); j++){
                BlockPos pos2 = this.frame.get(j);
                double distance = pos1.distanceSq(pos2);
                if(distance > span)
                    span = distance;
            }
            if(pos1.getX() < minX)
                minX = pos1.getX();
            if(pos1.getY() < minY)
                minY = pos1.getY();
            if(pos1.getZ() < minZ)
                minZ = pos1.getZ();
            if(pos1.getX() > maxX)
                maxX = pos1.getX();
            if(pos1.getY() > maxY)
                maxY = pos1.getY();
            if(pos1.getZ() > maxZ)
                maxZ = pos1.getZ();
        }
        this.span = Math.sqrt((maxX - minX + 1) * (maxX - minX + 1) + (maxY - minY + 1) * (maxY - minY + 1) + (maxZ - minZ + 1) * (maxZ - minZ + 1));
        this.minCorner = new BlockPos(minX, minY, minZ);
        this.maxCorner = new BlockPos(maxX, maxY, maxZ);
    }

    public PortalShape(NBTTagCompound tag){
        this.axis = Enum.valueOf(EnumFacing.Axis.class, tag.getString("axis"));

        // Load blocks
        FrameParts.readPositions(tag, "area", this.area);
        this.frameParts = new FrameParts(tag);
        this.frame = this.frameParts.all;
        this.stabilizers = this.frameParts.stabilizers;
        this.energyCells = this.frameParts.energyCells;
        this.targetCells = this.frameParts.targetCells;
        this.redstonePorts = this.frameParts.redstonePorts;
        this.dimensionalCores = this.frameParts.dimensionalCores;

        this.span = tag.getDouble("span");

        this.minCorner = new BlockPos(tag.getInteger("minCornerX"), tag.getInteger("minCornerY"), tag.getInteger("minCornerZ"));
        this.maxCorner = new BlockPos(tag.getInteger("maxCornerX"), tag.getInteger("maxCornerY"), tag.getInteger("maxCornerZ"));
    }

    /**
     * Fills the opening with portal blocks.
     * @param color color of the portal, or {@code null} for a random color
     */
    public void createPortals(World level, EnumDyeColor color, PortalSurface surface, PortalLight light){
        if(color == null)
            color = EnumDyeColor.values()[level.rand.nextInt(EnumDyeColor.values().length)];
        PortalBlock portalBlock = this.getPortalBlock();
        for(BlockPos pos : this.area){
            IBlockState state = level.getBlockState(pos);
            if(state.getBlock() != portalBlock || state.getValue(PortalBlock.COLOR_PROPERTY) != color)
                level.setBlockState(pos, portalBlock.getDefaultState().withProperty(PortalBlock.COLOR_PROPERTY, color));
            TileEntity entity = level.getTileEntity(pos);
            if(entity instanceof PortalBlockEntity)
                ((PortalBlockEntity)entity).setSurfaceAndLight(surface, light);
        }
    }

    /**
     * Changes the look of the present portal blocks, their color stays the same.
     */
    public void updatePortals(World level, PortalSurface surface, PortalLight light){
        for(BlockPos pos : this.area){
            TileEntity entity = level.getTileEntity(pos);
            if(entity instanceof PortalBlockEntity)
                ((PortalBlockEntity)entity).setSurfaceAndLight(surface, light);
        }
    }

    public void destroyPortals(World world){
        for(BlockPos pos : this.area){
            IBlockState state = world.getBlockState(pos);
            if(state.getBlock() instanceof PortalBlock)
                world.setBlockState(pos, Blocks.AIR.getDefaultState());
        }
    }

    public boolean validatePortal(IBlockAccess world){
        PortalBlock portalBlock = this.getPortalBlock();
        for(BlockPos pos : this.area){
            IBlockState state = world.getBlockState(pos);
            if(state.getBlock() != portalBlock && !state.getBlock().isAir(state, world, pos) && state.getBlock() != Blocks.WATER)
                return false;
        }
        return true;
    }

    private PortalBlock getPortalBlock(){
        return this.axis == EnumFacing.Axis.X ? Wormhole.portal_x : this.axis == EnumFacing.Axis.Y ? Wormhole.portal_y : Wormhole.portal_z;
    }

    public NBTTagCompound write(){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("axis", this.axis.name());

        FrameParts.writePositions(tag, "area", this.area);
        this.frameParts.write(tag);

        tag.setDouble("span", this.span);

        tag.setInteger("minCornerX", this.minCorner.getX());
        tag.setInteger("minCornerY", this.minCorner.getY());
        tag.setInteger("minCornerZ", this.minCorner.getZ());

        tag.setInteger("maxCornerX", this.maxCorner.getX());
        tag.setInteger("maxCornerY", this.maxCorner.getY());
        tag.setInteger("maxCornerZ", this.maxCorner.getZ());

        return tag;
    }

    public static PortalShape read(NBTTagCompound tag){
        return new PortalShape(tag);
    }
}
