package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.FrontAndTop;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * A rectangle of portal displays which are merged into one. Left, right, top, and bottom are as seen by someone looking at the screen.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 * @param origin the display in the top left corner, it has the content of the screen
 * @param width  number of columns
 * @param height number of rows
 */
public record DisplayScreen(BlockPos origin, int width, int height, FrontAndTop orientation) {

    /**
     * Largest size the config allows
     */
    public static final int MAX_SIZE = 32;
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    /**
     * @return the direction to the right of someone looking at a display with the given orientation
     */
    public static Direction getRight(FrontAndTop orientation){
        Direction front = orientation.front(), top = orientation.top();
        // The cross product of top and front
        return Direction.getApproximateNearest(
            top.getStepY() * front.getStepZ() - top.getStepZ() * front.getStepY(),
            top.getStepZ() * front.getStepX() - top.getStepX() * front.getStepZ(),
            top.getStepX() * front.getStepY() - top.getStepY() * front.getStepX()
        );
    }

    /**
     * @return the screen the display at the given position is part of, or {@code null} if there is no display or its screen isn't complete,
     * for example because a part of it isn't loaded
     */
    public static DisplayScreen find(Level level, BlockPos pos){
        return level.isLoaded(pos) ? find(level, pos, level.getBlockState(pos)) : null;
    }

    /**
     * @param state the state to use for the given position, may be different from the block that is there now
     */
    private static DisplayScreen find(Level level, BlockPos pos, BlockState state){
        if(!(state.getBlock() instanceof PortalDisplayBlock))
            return null;
        FrontAndTop orientation = state.getValue(PortalDisplayBlock.ORIENTATION);

        // Walk to the top left corner
        BlockPos origin = pos;
        for(Side side : new Side[]{Side.LEFT, Side.UP}){
            int distance = getLength(level, pos, state, origin, orientation, side);
            if(distance < 0)
                return null;
            origin = origin.relative(side.getDirection(orientation), distance);
        }
        int width = getLength(level, pos, state, origin, orientation, Side.RIGHT) + 1;
        int height = getLength(level, pos, state, origin, orientation, Side.DOWN) + 1;
        if(width < 1 || height < 1)
            return null;

        // Every display in the rectangle must be joined with exactly its neighbors in the rectangle
        DisplayScreen screen = new DisplayScreen(origin.immutable(), width, height, orientation);
        for(int row = 0; row < height; row++){
            for(int column = 0; column < width; column++){
                BlockState part = getState(level, pos, state, screen.getPos(column, row));
                if(part == null || !(part.getBlock() instanceof PortalDisplayBlock) || part.getValue(PortalDisplayBlock.ORIENTATION) != orientation || screen.join(part, column, row) != part)
                    return null;
            }
        }
        return screen;
    }

    /**
     * @return the number of displays which are joined after each other in the given direction, or {@code -1} if they don't end
     */
    private static int getLength(Level level, BlockPos pos, BlockState state, BlockPos start, FrontAndTop orientation, Side side){
        Direction direction = side.getDirection(orientation);
        for(int i = 0; i < MAX_SIZE; i++){
            BlockState part = getState(level, pos, state, start.relative(direction, i));
            if(part == null || !(part.getBlock() instanceof PortalDisplayBlock) || part.getValue(PortalDisplayBlock.ORIENTATION) != orientation)
                return -1;
            if(!part.getValue(side.property))
                return i;
        }
        return -1;
    }

    private static BlockState getState(Level level, BlockPos pos, BlockState state, BlockPos part){
        return part.equals(pos) ? state : level.isLoaded(part) ? level.getBlockState(part) : null;
    }

    /**
     * Merges the screen at the given position with the screens next to it until nothing fits anymore.
     */
    public static void merge(Level level, BlockPos pos){
        DisplayScreen screen = find(level, pos);
        while(screen != null){
            DisplayScreen merged = null;
            for(Side side : Side.values()){
                merged = screen.merge(level, side);
                if(merged != null)
                    break;
            }
            screen = merged;
        }
    }

    private DisplayScreen merge(Level level, Side side){
        BlockPos neighbor = side == Side.LEFT ? this.getPos(-1, 0) : side == Side.UP ? this.getPos(0, -1) : side == Side.RIGHT ? this.getPos(this.width, 0) : this.getPos(0, this.height);
        DisplayScreen other = find(level, neighbor);
        if(other == null || other.orientation != this.orientation)
            return null;

        // The shared edges must line up
        boolean isHorizontal = side == Side.LEFT || side == Side.RIGHT;
        if(isHorizontal ? other.height != this.height : other.width != this.width)
            return null;
        DisplayScreen first = side == Side.LEFT || side == Side.UP ? other : this;
        DisplayScreen second = first == this ? other : this;
        if(!second.origin.equals(isHorizontal ? first.getPos(first.width, 0) : first.getPos(0, first.height)))
            return null;
        int width = isHorizontal ? this.width + other.width : this.width;
        int height = isHorizontal ? this.height : this.height + other.height;
        if(Math.max(width, height) > WormholeConfig.maxDisplaySize.get())
            return null;

        // The largest screen keeps its settings
        DisplayScreen largest = this.width * this.height > other.width * other.height ? this : other;
        PortalDisplaySettings settings = level.getBlockEntity(largest.origin) instanceof PortalDisplayBlockEntity entity ? entity.getSettings() : PortalDisplaySettings.DEFAULT;
        DisplayScreen merged = new DisplayScreen(first.origin, width, height, this.orientation);
        merged.apply(level, settings);
        return merged;
    }

    /**
     * Divides the screen into smaller screens after one of its displays was removed.
     * @param state the state of the removed display
     */
    public static void split(Level level, BlockPos pos, BlockState state){
        DisplayScreen screen = find(level, pos, state);
        if(screen == null || (screen.width == 1 && screen.height == 1))
            return;
        BlockPos offset = pos.subtract(screen.origin);
        int column = getOffset(offset, getRight(screen.orientation)), row = -getOffset(offset, screen.orientation.top());

        List<DisplayScreen> parts = new ArrayList<>();
        if(row > 0)
            parts.add(screen.getPart(0, 0, screen.width, row));
        if(row < screen.height - 1)
            parts.add(screen.getPart(0, row + 1, screen.width, screen.height - row - 1));
        if(column > 0)
            parts.add(screen.getPart(0, row, column, 1));
        if(column < screen.width - 1)
            parts.add(screen.getPart(column + 1, row, screen.width - column - 1, 1));
        for(DisplayScreen part : parts)
            part.apply(level, null);
        for(DisplayScreen part : parts)
            merge(level, part.origin);
    }

    /**
     * Separates and merges all displays which are joined with the display at the given position,
     * for when blocks were changed without the displays knowing about it.
     */
    public static void repair(Level level, BlockPos pos){
        Set<BlockPos> positions = new LinkedHashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        positions.add(pos);
        queue.add(pos);
        while(!queue.isEmpty()){
            BlockPos part = queue.remove();
            BlockState state = level.getBlockState(part);
            for(Side side : Side.values()){
                if(!state.getValue(side.property))
                    continue;
                BlockPos neighbor = part.relative(side.getDirection(state.getValue(PortalDisplayBlock.ORIENTATION)));
                // Wait until everything is loaded
                if(!level.isLoaded(neighbor))
                    return;
                if(level.getBlockState(neighbor).getBlock() instanceof PortalDisplayBlock && positions.size() < MAX_SIZE * MAX_SIZE && positions.add(neighbor))
                    queue.add(neighbor);
            }
        }
        for(BlockPos part : positions)
            new DisplayScreen(part, 1, 1, level.getBlockState(part).getValue(PortalDisplayBlock.ORIENTATION)).apply(level, null);
        for(BlockPos part : positions)
            merge(level, part);
    }

    /**
     * Checks whether the display at the given position and its neighbors agree about being joined.
     */
    public static boolean isJoinedCorrectly(Level level, BlockPos pos, BlockState state){
        FrontAndTop orientation = state.getValue(PortalDisplayBlock.ORIENTATION);
        for(Side side : Side.values()){
            BlockPos neighborPos = pos.relative(side.getDirection(orientation));
            if(!state.getValue(side.property) || !level.isLoaded(neighborPos))
                continue;
            BlockState neighbor = level.getBlockState(neighborPos);
            if(!(neighbor.getBlock() instanceof PortalDisplayBlock) || neighbor.getValue(PortalDisplayBlock.ORIENTATION) != orientation || !neighbor.getValue(side.getOpposite().property))
                return false;
        }
        return true;
    }

    private static int getOffset(BlockPos offset, Direction direction){
        return offset.get(direction.getAxis()) * direction.getAxisDirection().getStep();
    }

    private DisplayScreen getPart(int column, int row, int width, int height){
        return new DisplayScreen(this.getPos(column, row), width, height, this.orientation);
    }

    public BlockPos getPos(int column, int row){
        return this.origin.relative(getRight(this.orientation), column).relative(this.orientation.top(), -row);
    }

    public List<BlockPos> getPositions(){
        List<BlockPos> positions = new ArrayList<>(this.width * this.height);
        for(int row = 0; row < this.height; row++){
            for(int column = 0; column < this.width; column++)
                positions.add(this.getPos(column, row));
        }
        return positions;
    }

    /**
     * @param horizontal whether to measure from the left edge of the screen, else from the top edge
     * @return the number of pixels between the edge of the screen and the given location
     */
    public double getPixel(Vec3 location, boolean horizontal){
        Vec3 offset = location.subtract(Vec3.atCenterOf(this.origin));
        Direction direction = horizontal ? getRight(this.orientation) : this.orientation.top().getOpposite();
        return 8 + 16 * (offset.x * direction.getStepX() + offset.y * direction.getStepY() + offset.z * direction.getStepZ());
    }

    private BlockState join(BlockState state, int column, int row){
        return state.setValue(PortalDisplayBlock.LEFT, column > 0)
            .setValue(PortalDisplayBlock.RIGHT, column < this.width - 1)
            .setValue(PortalDisplayBlock.UP, row > 0)
            .setValue(PortalDisplayBlock.DOWN, row < this.height - 1);
    }

    /**
     * Joins all displays in this screen.
     * @param settings the settings for all displays, or {@code null} to keep the ones they have
     */
    private void apply(Level level, PortalDisplaySettings settings){
        for(int row = 0; row < this.height; row++){
            for(int column = 0; column < this.width; column++){
                BlockPos pos = this.getPos(column, row);
                BlockState state = level.getBlockState(pos);
                if(!(state.getBlock() instanceof PortalDisplayBlock))
                    continue;
                level.setBlock(pos, this.join(state, column, row), UPDATE_FLAGS);
                if(level.getBlockEntity(pos) instanceof PortalDisplayBlockEntity entity)
                    entity.onScreenChanged(settings == null ? entity.getSettings() : settings);
            }
        }
    }

    private enum Side {

        LEFT(PortalDisplayBlock.LEFT),
        RIGHT(PortalDisplayBlock.RIGHT),
        UP(PortalDisplayBlock.UP),
        DOWN(PortalDisplayBlock.DOWN);

        private final BooleanProperty property;

        Side(BooleanProperty property){
            this.property = property;
        }

        private Direction getDirection(FrontAndTop orientation){
            return switch(this){
                case LEFT -> getRight(orientation).getOpposite();
                case RIGHT -> getRight(orientation);
                case UP -> orientation.top();
                case DOWN -> orientation.top().getOpposite();
            };
        }

        private Side getOpposite(){
            return switch(this){
                case LEFT -> RIGHT;
                case RIGHT -> LEFT;
                case UP -> DOWN;
                case DOWN -> UP;
            };
        }
    }
}
