package com.supermartijn642.wormhole.portaldisplay;

import net.minecraft.util.EnumFacing;
import net.minecraft.util.IStringSerializable;
import net.minecraft.util.Mirror;
import net.minecraft.util.Rotation;

/**
 * The side a display faces and the side its top points to. The order is used for the block's metadata.
 * <p>
 * Created 23/12/2026 by SuperMartijn642
 */
public enum DisplayOrientation implements IStringSerializable {
    DOWN_EAST("down_east", EnumFacing.DOWN, EnumFacing.EAST),
    DOWN_NORTH("down_north", EnumFacing.DOWN, EnumFacing.NORTH),
    DOWN_SOUTH("down_south", EnumFacing.DOWN, EnumFacing.SOUTH),
    DOWN_WEST("down_west", EnumFacing.DOWN, EnumFacing.WEST),
    UP_EAST("up_east", EnumFacing.UP, EnumFacing.EAST),
    UP_NORTH("up_north", EnumFacing.UP, EnumFacing.NORTH),
    UP_SOUTH("up_south", EnumFacing.UP, EnumFacing.SOUTH),
    UP_WEST("up_west", EnumFacing.UP, EnumFacing.WEST),
    WEST_UP("west_up", EnumFacing.WEST, EnumFacing.UP),
    EAST_UP("east_up", EnumFacing.EAST, EnumFacing.UP),
    NORTH_UP("north_up", EnumFacing.NORTH, EnumFacing.UP),
    SOUTH_UP("south_up", EnumFacing.SOUTH, EnumFacing.UP);

    public static DisplayOrientation fromFrontAndTop(EnumFacing front, EnumFacing top){
        for(DisplayOrientation orientation : values()){
            if(orientation.front == front && orientation.top == top)
                return orientation;
        }
        throw new IllegalArgumentException("No display orientation with front '" + front + "' and top '" + top + "'!");
    }

    private final String name;
    private final EnumFacing front, top;

    DisplayOrientation(String name, EnumFacing front, EnumFacing top){
        this.name = name;
        this.front = front;
        this.top = top;
    }

    public EnumFacing front(){
        return this.front;
    }

    public EnumFacing top(){
        return this.top;
    }

    public DisplayOrientation rotate(Rotation rotation){
        return fromFrontAndTop(rotation.rotate(this.front), rotation.rotate(this.top));
    }

    public DisplayOrientation mirror(Mirror mirror){
        return fromFrontAndTop(mirror.mirror(this.front), mirror.mirror(this.top));
    }

    @Override
    public String getName(){
        return this.name;
    }
}
