package com.supermartijn642.wormhole.portaldisplay;

import net.minecraft.util.Direction;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;

/**
 * The side a display faces and the side its top points to.
 * <p>
 * Created 23/12/2026 by SuperMartijn642
 */
public enum DisplayOrientation implements IStringSerializable {
    DOWN_EAST("down_east", Direction.DOWN, Direction.EAST),
    DOWN_NORTH("down_north", Direction.DOWN, Direction.NORTH),
    DOWN_SOUTH("down_south", Direction.DOWN, Direction.SOUTH),
    DOWN_WEST("down_west", Direction.DOWN, Direction.WEST),
    UP_EAST("up_east", Direction.UP, Direction.EAST),
    UP_NORTH("up_north", Direction.UP, Direction.NORTH),
    UP_SOUTH("up_south", Direction.UP, Direction.SOUTH),
    UP_WEST("up_west", Direction.UP, Direction.WEST),
    WEST_UP("west_up", Direction.WEST, Direction.UP),
    EAST_UP("east_up", Direction.EAST, Direction.UP),
    NORTH_UP("north_up", Direction.NORTH, Direction.UP),
    SOUTH_UP("south_up", Direction.SOUTH, Direction.UP);

    public static DisplayOrientation fromFrontAndTop(Direction front, Direction top){
        for(DisplayOrientation orientation : values()){
            if(orientation.front == front && orientation.top == top)
                return orientation;
        }
        throw new IllegalArgumentException("No display orientation with front '" + front + "' and top '" + top + "'!");
    }

    private final String name;
    private final Direction front, top;

    DisplayOrientation(String name, Direction front, Direction top){
        this.name = name;
        this.front = front;
        this.top = top;
    }

    public Direction front(){
        return this.front;
    }

    public Direction top(){
        return this.top;
    }

    public DisplayOrientation rotate(Rotation rotation){
        return fromFrontAndTop(rotation.rotate(this.front), rotation.rotate(this.top));
    }

    public DisplayOrientation mirror(Mirror mirror){
        return fromFrontAndTop(mirror.mirror(this.front), mirror.mirror(this.top));
    }

    @Override
    public String getSerializedName(){
        return this.name;
    }
}
