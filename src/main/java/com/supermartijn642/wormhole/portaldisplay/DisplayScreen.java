package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.wormhole.WormholeConfig;
import net.minecraft.block.properties.PropertyBool;
import net.minecraft.block.state.IBlockState;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.*;

/**
 * A rectangle of portal displays which are merged into one. Left, right, top, and bottom are as seen by someone looking at the screen.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public final class DisplayScreen {

    /**
     * Largest size the config allows
     */
    public static final int MAX_SIZE = 32;

    private final BlockPos origin;
    private final int width;
    private final int height;
    private final DisplayOrientation orientation;

    /**
     * @param origin the display in the top left corner, it has the content of the screen
     * @param width  number of columns
     * @param height number of rows
     */
    public DisplayScreen(BlockPos origin, int width, int height, DisplayOrientation orientation){
        this.origin = origin;
        this.width = width;
        this.height = height;
        this.orientation = orientation;
    }

    public BlockPos origin(){
        return this.origin;
    }

    public int width(){
        return this.width;
    }

    public int height(){
        return this.height;
    }

    public DisplayOrientation orientation(){
        return this.orientation;
    }

    /**
     * @return the direction to the right of someone looking at a display with the given orientation
     */
    public static EnumFacing getRight(DisplayOrientation orientation){
        EnumFacing front = orientation.front(), top = orientation.top();
        // The cross product of top and front
        return EnumFacing.getFacingFromVector(
            top.getFrontOffsetY() * front.getFrontOffsetZ() - top.getFrontOffsetZ() * front.getFrontOffsetY(),
            top.getFrontOffsetZ() * front.getFrontOffsetX() - top.getFrontOffsetX() * front.getFrontOffsetZ(),
            top.getFrontOffsetX() * front.getFrontOffsetY() - top.getFrontOffsetY() * front.getFrontOffsetX()
        );
    }

    /**
     * @return the screen the display at the given position is part of, or {@code null} if there is no display or its screen isn't complete,
     * for example because a part of it isn't loaded
     */
    public static DisplayScreen find(World level, BlockPos pos){
        return level.isBlockLoaded(pos) ? find(level, pos, getActualState(level, pos)) : null;
    }

    /**
     * @param state the actual state to use for the given position, may be different from the block that is there now
     */
    private static DisplayScreen find(World level, BlockPos pos, IBlockState state){
        if(!(state.getBlock() instanceof PortalDisplayBlock))
            return null;
        DisplayOrientation orientation = state.getValue(PortalDisplayBlock.ORIENTATION);

        // Walk to the top left corner
        BlockPos origin = pos;
        for(Side side : new Side[]{Side.LEFT, Side.UP}){
            int distance = getLength(level, pos, state, origin, orientation, side);
            if(distance < 0)
                return null;
            origin = origin.offset(side.getDirection(orientation), distance);
        }
        int width = getLength(level, pos, state, origin, orientation, Side.RIGHT) + 1;
        int height = getLength(level, pos, state, origin, orientation, Side.DOWN) + 1;
        if(width < 1 || height < 1)
            return null;

        // Every display in the rectangle must be joined with exactly its neighbors in the rectangle
        DisplayScreen screen = new DisplayScreen(origin.toImmutable(), width, height, orientation);
        for(int row = 0; row < height; row++){
            for(int column = 0; column < width; column++){
                IBlockState part = getState(level, pos, state, screen.getPos(column, row));
                if(part == null || !(part.getBlock() instanceof PortalDisplayBlock) || part.getValue(PortalDisplayBlock.ORIENTATION) != orientation || screen.join(part, column, row) != part)
                    return null;
            }
        }
        return screen;
    }

    /**
     * @return the number of displays which are joined after each other in the given direction, or {@code -1} if they don't end
     */
    private static int getLength(World level, BlockPos pos, IBlockState state, BlockPos start, DisplayOrientation orientation, Side side){
        EnumFacing direction = side.getDirection(orientation);
        for(int i = 0; i < MAX_SIZE; i++){
            IBlockState part = getState(level, pos, state, start.offset(direction, i));
            if(part == null || !(part.getBlock() instanceof PortalDisplayBlock) || part.getValue(PortalDisplayBlock.ORIENTATION) != orientation)
                return -1;
            if(!part.getValue(side.property))
                return i;
        }
        return -1;
    }

    private static IBlockState getState(World level, BlockPos pos, IBlockState state, BlockPos part){
        return part.equals(pos) ? state : level.isBlockLoaded(part) ? getActualState(level, part) : null;
    }

    /**
     * The sides which are joined are stored in the block entity, so they are only part of the actual state
     */
    private static IBlockState getActualState(World level, BlockPos pos){
        return level.getBlockState(pos).getActualState(level, pos);
    }

    /**
     * Merges the screen at the given position with the screens next to it until nothing fits anymore.
     */
    public static void merge(World level, BlockPos pos){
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

    private DisplayScreen merge(World level, Side side){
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
        TileEntity entity = level.getTileEntity(largest.origin);
        PortalDisplaySettings settings = entity instanceof PortalDisplayBlockEntity ? ((PortalDisplayBlockEntity)entity).getSettings() : PortalDisplaySettings.DEFAULT;
        DisplayScreen merged = new DisplayScreen(first.origin, width, height, this.orientation);
        merged.apply(level, settings);
        return merged;
    }

    /**
     * Divides the screen into smaller screens after one of its displays was removed.
     * @param state the actual state of the removed display
     */
    public static void split(World level, BlockPos pos, IBlockState state){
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
    public static void repair(World level, BlockPos pos){
        Set<BlockPos> positions = new LinkedHashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        positions.add(pos);
        queue.add(pos);
        while(!queue.isEmpty()){
            BlockPos part = queue.remove();
            IBlockState state = getActualState(level, part);
            for(Side side : Side.values()){
                if(!state.getValue(side.property))
                    continue;
                BlockPos neighbor = part.offset(side.getDirection(state.getValue(PortalDisplayBlock.ORIENTATION)));
                // Wait until everything is loaded
                if(!level.isBlockLoaded(neighbor))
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
     * @param state the actual state of the display
     */
    public static boolean isJoinedCorrectly(World level, BlockPos pos, IBlockState state){
        DisplayOrientation orientation = state.getValue(PortalDisplayBlock.ORIENTATION);
        for(Side side : Side.values()){
            BlockPos neighborPos = pos.offset(side.getDirection(orientation));
            if(!state.getValue(side.property) || !level.isBlockLoaded(neighborPos))
                continue;
            IBlockState neighbor = getActualState(level, neighborPos);
            if(!(neighbor.getBlock() instanceof PortalDisplayBlock) || neighbor.getValue(PortalDisplayBlock.ORIENTATION) != orientation || !neighbor.getValue(side.getOpposite().property))
                return false;
        }
        return true;
    }

    private static int getOffset(BlockPos offset, EnumFacing direction){
        int value = direction.getAxis() == EnumFacing.Axis.X ? offset.getX() : direction.getAxis() == EnumFacing.Axis.Y ? offset.getY() : offset.getZ();
        return value * direction.getAxisDirection().getOffset();
    }

    private DisplayScreen getPart(int column, int row, int width, int height){
        return new DisplayScreen(this.getPos(column, row), width, height, this.orientation);
    }

    public BlockPos getPos(int column, int row){
        return this.origin.offset(getRight(this.orientation), column).offset(this.orientation.top(), -row);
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
    public double getPixel(Vec3d location, boolean horizontal){
        Vec3d offset = location.subtract(new Vec3d(this.origin).addVector(0.5, 0.5, 0.5));
        EnumFacing direction = horizontal ? getRight(this.orientation) : this.orientation.top().getOpposite();
        return 8 + 16 * (offset.x * direction.getFrontOffsetX() + offset.y * direction.getFrontOffsetY() + offset.z * direction.getFrontOffsetZ());
    }

    private IBlockState join(IBlockState state, int column, int row){
        return state.withProperty(PortalDisplayBlock.LEFT, column > 0)
            .withProperty(PortalDisplayBlock.RIGHT, column < this.width - 1)
            .withProperty(PortalDisplayBlock.UP, row > 0)
            .withProperty(PortalDisplayBlock.DOWN, row < this.height - 1);
    }

    /**
     * Joins all displays in this screen.
     * @param settings the settings for all displays, or {@code null} to keep the ones they have
     */
    private void apply(World level, PortalDisplaySettings settings){
        for(int row = 0; row < this.height; row++){
            for(int column = 0; column < this.width; column++){
                BlockPos pos = this.getPos(column, row);
                if(!(level.getBlockState(pos).getBlock() instanceof PortalDisplayBlock))
                    continue;
                TileEntity entity = level.getTileEntity(pos);
                if(entity instanceof PortalDisplayBlockEntity){
                    PortalDisplayBlockEntity display = (PortalDisplayBlockEntity)entity;
                    display.setJoined(column > 0, column < this.width - 1, row > 0, row < this.height - 1);
                    display.onScreenChanged(settings == null ? display.getSettings() : settings);
                }
            }
        }
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof DisplayScreen))
            return false;
        DisplayScreen other = (DisplayScreen)o;
        return this.width == other.width && this.height == other.height && this.orientation == other.orientation && Objects.equals(this.origin, other.origin);
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.origin, this.width, this.height, this.orientation);
    }

    private enum Side {

        LEFT(PortalDisplayBlock.LEFT),
        RIGHT(PortalDisplayBlock.RIGHT),
        UP(PortalDisplayBlock.UP),
        DOWN(PortalDisplayBlock.DOWN);

        private final PropertyBool property;

        Side(PropertyBool property){
            this.property = property;
        }

        private EnumFacing getDirection(DisplayOrientation orientation){
            switch(this){
                case LEFT:
                    return getRight(orientation).getOpposite();
                case RIGHT:
                    return getRight(orientation);
                case UP:
                    return orientation.top();
                default:
                    return orientation.top().getOpposite();
            }
        }

        private Side getOpposite(){
            switch(this){
                case LEFT:
                    return RIGHT;
                case RIGHT:
                    return LEFT;
                case UP:
                    return DOWN;
                default:
                    return UP;
            }
        }
    }
}
