package com.supermartijn642.wormhole.portal;

import com.supermartijn642.core.TextComponents;
import com.supermartijn642.wormhole.StabilizerBlockEntity;
import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.particles.RedstoneParticleData;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.Direction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.IBlockReader;
import net.minecraft.world.server.ServerWorld;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Finds out why a frame can't be turned into a portal.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class FrameProblem {

    /**
     * Most blocks to look at when searching for a gap in the frame
     */
    private static final int MAX_GAP_SEARCH = 50000;
    private static final int MAX_MARKED_POSITIONS = 8;

    /**
     * In order of how certain the problem is
     */
    public enum Type {
        MISSING_CORNER, NO_STABILIZER, TOO_LARGE, GAP, OTHER_PORTAL, BLOCK_IN_THE_WAY, NOT_CLOSED;

        private String getTranslationKey(){
            return "wormhole.portal.frame_problem." + this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * Finds what is wrong with the frame around the given stabilizer, assuming it can't be turned into a portal.
     */
    public static FrameProblem find(IBlockReader level, BlockPos stabilizer){
        FrameProblem bestProblem = null;
        int bestFrameSize = 0;
        for(Direction.Axis axis : Direction.Axis.values()){
            Search search = new Search(level, axis);
            Set<BlockPos> frame = search.findConnectedFrame(stabilizer);
            FrameProblem problem = search.findProblem(stabilizer, frame);
            int comparison = bestProblem == null ? -1 : problem.type.compareTo(bestProblem.type);
            if(comparison < 0 || (comparison == 0 && frame.size() > bestFrameSize)){
                bestProblem = problem;
                bestFrameSize = frame.size();
            }
        }
        return bestProblem;
    }

    /**
     * @return the problem if the given block is part of a complete frame without a stabilizer, {@code null} otherwise
     */
    public static FrameProblem findMissingStabilizer(IBlockReader level, BlockPos framePart){
        for(Direction.Axis axis : Direction.Axis.values()){
            Search search = new Search(level, axis);
            for(BlockPos offset : PortalShape.ALL_OFFSETS.get(axis)){
                Region region = search.findRegion(framePart.offset(offset), null, WormholeConfig.maxPortalSize.get());
                if(region != null && region.obstacles.isEmpty() && search.findConnectedFrame(framePart).stream().noneMatch(pos -> level.getBlockEntity(pos) instanceof StabilizerBlockEntity))
                    return new FrameProblem(Type.NO_STABILIZER, Collections.singletonList(framePart));
            }
        }
        return null;
    }

    public final Type type;
    /**
     * Where the problem is
     */
    public final List<BlockPos> positions;

    private FrameProblem(Type type, Collection<BlockPos> positions){
        this.type = type;
        this.positions = positions.stream().limit(MAX_MARKED_POSITIONS).collect(Collectors.toList());
    }

    public ITextComponent getMessage(){
        return (this.type == Type.TOO_LARGE ?
            TextComponents.translation(this.type.getTranslationKey(), TextComponents.number(WormholeConfig.maxPortalSize.get()).color(TextFormatting.GOLD).get()) :
            TextComponents.translation(this.type.getTranslationKey())).color(TextFormatting.RED).get();
    }

    /**
     * Tells the player what is wrong and marks the spot with particles only they can see.
     */
    public void show(ServerPlayerEntity player){
        player.displayClientMessage(this.getMessage(), true);
        for(BlockPos pos : this.positions)
            ((ServerWorld)player.level).sendParticles(player, new RedstoneParticleData(1, 0x30 / 255f, 0x30 / 255f, 1.5f), true, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 25, 0.35, 0.35, 0.35, 0);
    }

    private enum Cell {
        EMPTY, FRAME, OTHER_PORTAL, BLOCK
    }

    /**
     * An area closed off by frame parts and other blocks.
     */
    private static final class Region {

        private final Set<BlockPos> area;
        private final Set<BlockPos> frame;
        private final Set<BlockPos> obstacles;

        private Region(Set<BlockPos> area, Set<BlockPos> frame, Set<BlockPos> obstacles){
            this.area = area;
            this.frame = frame;
            this.obstacles = obstacles;
        }

        public Set<BlockPos> area(){
            return this.area;
        }

        public Set<BlockPos> frame(){
            return this.frame;
        }

        public Set<BlockPos> obstacles(){
            return this.obstacles;
        }

        @Override
        public boolean equals(Object o){
            if(this == o)
                return true;
            if(!(o instanceof Region))
                return false;
            Region other = (Region)o;
            return this.area.equals(other.area) && this.frame.equals(other.frame) && this.obstacles.equals(other.obstacles);
        }

        @Override
        public int hashCode(){
            return Objects.hash(this.area, this.frame, this.obstacles);
        }
    }

    private static class Search {

        private final IBlockReader level;
        private final List<BlockPos> directOffsets;
        private final List<BlockPos> allOffsets;
        private final Map<BlockPos,Cell> cells = new HashMap<>();
        private int visitedCells;

        private Search(IBlockReader level, Direction.Axis axis){
            this.level = level;
            this.directOffsets = PortalShape.DIRECT_OFFSETS.get(axis);
            this.allOffsets = PortalShape.ALL_OFFSETS.get(axis);
        }

        private Cell getCell(BlockPos pos){
            return this.cells.computeIfAbsent(pos, p -> {
                BlockState state = this.level.getBlockState(p);
                if(state.isAir() || state.getBlock() == Blocks.WATER)
                    return Cell.EMPTY;
                TileEntity entity = this.level.getBlockEntity(p);
                return !(entity instanceof IPortalGroupEntity) ? Cell.BLOCK : ((IPortalGroupEntity)entity).hasGroup() ? Cell.OTHER_PORTAL : Cell.FRAME;
            });
        }

        private Set<BlockPos> findConnectedFrame(BlockPos start){
            int limit = 8 * WormholeConfig.maxPortalSize.get();
            Set<BlockPos> frame = new LinkedHashSet<>();
            Deque<BlockPos> next = new ArrayDeque<>();
            frame.add(start);
            next.add(start);
            while(!next.isEmpty() && frame.size() < limit){
                BlockPos pos = next.remove();
                for(BlockPos offset : this.allOffsets){
                    BlockPos neighbor = pos.offset(offset);
                    if(this.getCell(neighbor) == Cell.FRAME && frame.add(neighbor))
                        next.add(neighbor);
                }
            }
            return frame;
        }

        /**
         * @param extraFrame position to handle as if there is a frame part, may be {@code null}
         * @return the closed off region around the given position, or {@code null} if it is larger than the given size
         */
        private Region findRegion(BlockPos start, BlockPos extraFrame, int maxSize){
            if(this.getCell(start) != Cell.EMPTY || start.equals(extraFrame))
                return null;
            Region region = new Region(new HashSet<>(), new LinkedHashSet<>(), new LinkedHashSet<>());
            Deque<BlockPos> next = new ArrayDeque<>();
            region.area.add(start);
            next.add(start);
            while(!next.isEmpty()){
                BlockPos pos = next.remove();
                this.visitedCells++;
                for(BlockPos offset : this.directOffsets){
                    BlockPos neighbor = pos.offset(offset);
                    Cell cell = neighbor.equals(extraFrame) ? Cell.FRAME : this.getCell(neighbor);
                    if(cell == Cell.FRAME)
                        region.frame.add(neighbor);
                    else if(cell != Cell.EMPTY)
                        region.obstacles.add(neighbor);
                    else if(region.area.add(neighbor)){
                        if(region.area.size() > maxSize)
                            return null;
                        next.add(neighbor);
                    }
                }
            }
            return region;
        }

        private FrameProblem findProblem(BlockPos stabilizer, Set<BlockPos> frame){
            int maxSize = WormholeConfig.maxPortalSize.get();
            List<Region> regions = new ArrayList<>();
            for(BlockPos offset : this.allOffsets){
                BlockPos start = stabilizer.offset(offset);
                if(regions.stream().noneMatch(region -> region.area.contains(start))){
                    Region region = this.findRegion(start, null, 4 * maxSize);
                    if(region != null)
                        regions.add(region);
                }
            }

            // The frame is closed
            for(Region region : regions){
                if(!region.obstacles.isEmpty())
                    continue;
                if(region.area.size() > maxSize)
                    return new FrameProblem(Type.TOO_LARGE, Collections.singletonList(stabilizer));
                Set<BlockPos> missingCorners = this.findMissingCorners(region);
                return WormholeConfig.requireCorners.get() && !missingCorners.isEmpty() ?
                    new FrameProblem(Type.MISSING_CORNER, missingCorners) :
                    new FrameProblem(Type.NO_STABILIZER, Collections.singletonList(stabilizer));
            }

            BlockPos gap = this.findGap(frame, maxSize);
            if(gap != null)
                return new FrameProblem(Type.GAP, Collections.singletonList(gap));

            // Something other than the frame closes off the opening
            for(Region region : regions){
                if(region.area.size() > maxSize)
                    continue;
                List<BlockPos> otherPortal = region.obstacles.stream().filter(pos -> this.getCell(pos) == Cell.OTHER_PORTAL).collect(Collectors.toList());
                int blocks = region.obstacles.size() - otherPortal.size();
                // With many other blocks it's likely just the space around an unfinished frame
                if(blocks * 3 <= region.frame.size() + otherPortal.size())
                    return blocks == 0 ? new FrameProblem(Type.OTHER_PORTAL, otherPortal) :
                        new FrameProblem(Type.BLOCK_IN_THE_WAY, region.obstacles.stream().filter(pos -> this.getCell(pos) == Cell.BLOCK).collect(Collectors.toList()));
            }

            // Mark the ends of the frame
            List<BlockPos> ends = frame.stream().filter(pos -> this.allOffsets.stream().map(pos::offset).filter(frame::contains).count() <= 1).collect(Collectors.toList());
            return new FrameProblem(Type.NOT_CLOSED, ends.isEmpty() ? Collections.singletonList(stabilizer) : ends);
        }

        private Set<BlockPos> findMissingCorners(Region region){
            Set<BlockPos> corners = new LinkedHashSet<>();
            for(BlockPos pos : region.area){
                for(BlockPos first : this.directOffsets){
                    for(BlockPos second : this.directOffsets){
                        BlockPos corner = pos.offset(first).offset(second);
                        // Skip the same and opposite directions
                        if(first.equals(second) || corner.equals(pos))
                            continue;
                        if(region.frame.contains(pos.offset(first)) && region.frame.contains(pos.offset(second))
                            && this.getCell(corner) != Cell.FRAME && !region.area.contains(corner))
                            corners.add(corner);
                    }
                }
            }
            return corners;
        }

        /**
         * Finds the position where a single extra frame part would close the frame.
         */
        private BlockPos findGap(Set<BlockPos> frame, int maxSize){
            Set<BlockPos> candidates = new LinkedHashSet<>();
            for(BlockPos pos : frame){
                for(BlockPos offset : this.allOffsets){
                    BlockPos neighbor = pos.offset(offset);
                    if(this.getCell(neighbor) == Cell.EMPTY)
                        candidates.add(neighbor);
                }
            }

            BlockPos bestGap = null;
            long bestConnections = 0;
            int bestSize = 0;
            this.visitedCells = 0;
            for(BlockPos candidate : candidates){
                long connections = this.directOffsets.stream().map(candidate::offset).filter(frame::contains).count();
                if(this.allOffsets.stream().map(candidate::offset).filter(frame::contains).count() < 2 || connections < bestConnections)
                    continue;
                for(BlockPos offset : this.directOffsets){
                    if(this.visitedCells > MAX_GAP_SEARCH)
                        return bestGap;
                    Region region = this.findRegion(candidate.offset(offset), candidate, maxSize);
                    // Positions next to the gap can close the frame as well, the actual gap touches the most frame parts
                    if(region != null && region.obstacles.isEmpty() && (bestGap == null || connections > bestConnections || region.area.size() > bestSize)){
                        bestGap = candidate;
                        bestConnections = connections;
                        bestSize = region.area.size();
                    }
                }
            }
            return bestGap;
        }
    }
}
