package com.supermartijn642.wormhole.portal;

import com.google.common.collect.Lists;
import com.supermartijn642.wormhole.PortalBlock;
import com.supermartijn642.wormhole.Wormhole;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;

import java.util.*;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
public class PortalShape {

    public static final Map<Direction.Axis,List<BlockPos>> DIRECT_OFFSETS = new EnumMap<>(Direction.Axis.class);
    private static final Map<Direction.Axis,List<BlockPos>> INDIRECT_OFFSETS = new EnumMap<>(Direction.Axis.class);
    static final Map<Direction.Axis,List<BlockPos>> ALL_OFFSETS = new EnumMap<>(Direction.Axis.class);

    static{
        DIRECT_OFFSETS.put(Direction.Axis.X, Lists.newArrayList(BlockPos.ZERO.above(), BlockPos.ZERO.below(), BlockPos.ZERO.north(), BlockPos.ZERO.south()));
        DIRECT_OFFSETS.put(Direction.Axis.Y, Lists.newArrayList(BlockPos.ZERO.north(), BlockPos.ZERO.east(), BlockPos.ZERO.south(), BlockPos.ZERO.west()));
        DIRECT_OFFSETS.put(Direction.Axis.Z, Lists.newArrayList(BlockPos.ZERO.above(), BlockPos.ZERO.below(), BlockPos.ZERO.east(), BlockPos.ZERO.west()));

        INDIRECT_OFFSETS.put(Direction.Axis.X, Lists.newArrayList(BlockPos.ZERO.above().north(), BlockPos.ZERO.above().south(), BlockPos.ZERO.below().north(), BlockPos.ZERO.below().south()));
        INDIRECT_OFFSETS.put(Direction.Axis.Y, Lists.newArrayList(BlockPos.ZERO.north().east(), BlockPos.ZERO.north().west(), BlockPos.ZERO.south().east(), BlockPos.ZERO.south().west()));
        INDIRECT_OFFSETS.put(Direction.Axis.Z, Lists.newArrayList(BlockPos.ZERO.above().east(), BlockPos.ZERO.above().west(), BlockPos.ZERO.below().east(), BlockPos.ZERO.below().west()));

        for(Direction.Axis axis : Direction.Axis.values()){
            List<BlockPos> pos = new ArrayList<>();
            pos.addAll(DIRECT_OFFSETS.get(axis));
            pos.addAll(INDIRECT_OFFSETS.get(axis));
            ALL_OFFSETS.put(axis, pos);
        }
    }

    public static PortalShape find(BlockGetter level, BlockPos center){
        for(Direction.Axis axis : Direction.Axis.values()){
            PortalShape shape = find(level, center, axis);
            if(shape != null)
                return shape;
        }
        return null;
    }

    private static PortalShape find(BlockGetter level, BlockPos center, Direction.Axis axis){
        for(BlockPos offset : ALL_OFFSETS.get(axis)){
            Block offsetBlock = level.getBlockState(center.offset(offset)).getBlock();
            if(offsetBlock.defaultBlockState().isAir() || offsetBlock == Blocks.WATER){
                PortalShape shape = findArea(level, center.offset(offset), axis);
                if(shape != null)
                    return shape;
            }
        }
        return null;
    }

    private static PortalShape findArea(BlockGetter level, BlockPos start, Direction.Axis axis){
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
                    BlockPos offPos = pos.offset(offset);
                    BlockState state = level.getBlockState(offPos);
                    BlockEntity entity = level.getBlockEntity(offPos);
                    if(state.isAir() || state.getBlock() == Blocks.WATER){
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
    private static boolean collectCorners(BlockGetter level, List<BlockPos> area, FrameParts frame, List<BlockPos> corners, Direction.Axis axis){
        BlockPos dir1pos = axis == Direction.Axis.Y ? BlockPos.ZERO.east() : BlockPos.ZERO.above();
        BlockPos dir1neg = axis == Direction.Axis.Y ? BlockPos.ZERO.west() : BlockPos.ZERO.below();
        BlockPos dir2pos = axis == Direction.Axis.Z ? BlockPos.ZERO.east() : BlockPos.ZERO.north();
        BlockPos dir2neg = axis == Direction.Axis.Z ? BlockPos.ZERO.west() : BlockPos.ZERO.south();
        boolean hasAllCorners = true;
        for(BlockPos corner : corners){
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1pos, dir2pos);
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1pos, dir2neg);
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1neg, dir2pos);
            hasAllCorners &= collectCorner(level, area, frame, corner, dir1neg, dir2neg);
        }
        return hasAllCorners;
    }

    private static boolean collectCorner(BlockGetter level, List<BlockPos> area, FrameParts frame, BlockPos corner, BlockPos dir1, BlockPos dir2){
        if(frame.contains(corner.offset(dir1)) && frame.contains(corner.offset(dir2))){
            BlockPos pos = corner.offset(dir1).offset(dir2);
            BlockEntity entity = level.getBlockEntity(pos);
            if(entity instanceof IPortalGroupEntity ? ((IPortalGroupEntity)entity).hasGroup() : !area.contains(pos))
                return false;
            else if(!frame.contains(pos))
                frame.add(pos, entity);
        }
        return true;
    }

    public final Direction.Axis axis;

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

    public PortalShape(Direction.Axis axis, List<BlockPos> area, FrameParts frameParts){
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
                double distance = pos1.distSqr(pos2);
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

    public PortalShape(CompoundTag tag){
        this.axis = tag.getString("axis").map(Direction.Axis::valueOf)
            .or(() -> tag.getInt("axis").filter(i -> i >= 0 && i < Direction.Axis.values().length).map(i -> Direction.Axis.values()[i]))
            .orElse(Direction.Axis.X);

        // Load blocks
        FrameParts.readPositions(tag, "area", this.area);
        this.frameParts = new FrameParts(tag);
        this.frame = this.frameParts.all;
        this.stabilizers = this.frameParts.stabilizers;
        this.energyCells = this.frameParts.energyCells;
        this.targetCells = this.frameParts.targetCells;
        this.redstonePorts = this.frameParts.redstonePorts;
        this.dimensionalCores = this.frameParts.dimensionalCores;

        this.span = tag.getDoubleOr("span", 1);

        this.minCorner = new BlockPos(tag.getIntOr("minCornerX", 0), tag.getIntOr("minCornerY", 0), tag.getIntOr("minCornerZ", 0));
        this.maxCorner = new BlockPos(tag.getIntOr("maxCornerX", 1), tag.getIntOr("maxCornerY", 1), tag.getIntOr("maxCornerZ", 1));
    }

    /**
     * Fills the opening with portal blocks.
     * @param color color of the portal, or {@code null} for a random color
     */
    public void createPortals(Level level, DyeColor color, PortalSurface surface, PortalLight light){
        if(color == null)
            color = DyeColor.values()[level.getRandom().nextInt(DyeColor.values().length)];
        BlockState portalState = Wormhole.portal.defaultBlockState()
            .setValue(PortalBlock.AXIS_PROPERTY, this.axis)
            .setValue(PortalBlock.COLOR_PROPERTY, color)
            .setValue(PortalBlock.SURFACE_PROPERTY, surface)
            .setValue(PortalBlock.LIGHT_PROPERTY, light);
        for(BlockPos pos : this.area){
            BlockState state = portalState.setValue(PortalBlock.WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
            if(level.getBlockState(pos) != state)
                level.setBlockAndUpdate(pos, state);
        }
    }

    /**
     * Changes the look of the present portal blocks, their color stays the same.
     */
    public void updatePortals(Level level, PortalSurface surface, PortalLight light){
        for(BlockPos pos : this.area){
            BlockState state = level.getBlockState(pos);
            if(state.getBlock() instanceof PortalBlock && (state.getValue(PortalBlock.SURFACE_PROPERTY) != surface || state.getValue(PortalBlock.LIGHT_PROPERTY) != light))
                level.setBlockAndUpdate(pos, state.setValue(PortalBlock.SURFACE_PROPERTY, surface).setValue(PortalBlock.LIGHT_PROPERTY, light));
        }
    }

    public void destroyPortals(Level world){
        for(BlockPos pos : this.area){
            BlockState state = world.getBlockState(pos);
            if(state.getBlock() instanceof PortalBlock){
                if(state.getValue(PortalBlock.WATERLOGGED))
                    world.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                else
                    world.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
        }
    }

    public boolean validatePortal(BlockGetter world){
        for(BlockPos pos : this.area){
            BlockState state = world.getBlockState(pos);
            if(!(state.getBlock() instanceof PortalBlock && state.getValue(PortalBlock.AXIS_PROPERTY) == this.axis) && !state.isAir() && state.getBlock() != Blocks.WATER)
                return false;
        }
        return true;
    }

    public CompoundTag write(){
        CompoundTag tag = new CompoundTag();
        tag.putInt("axis", this.axis.ordinal());

        FrameParts.writePositions(tag, "area", this.area);
        this.frameParts.write(tag);

        tag.putDouble("span", this.span);

        tag.putInt("minCornerX", this.minCorner.getX());
        tag.putInt("minCornerY", this.minCorner.getY());
        tag.putInt("minCornerZ", this.minCorner.getZ());

        tag.putInt("maxCornerX", this.maxCorner.getX());
        tag.putInt("maxCornerY", this.maxCorner.getY());
        tag.putInt("maxCornerZ", this.maxCorner.getZ());

        return tag;
    }

    public static PortalShape read(CompoundTag tag){
        return new PortalShape(tag);
    }
}
