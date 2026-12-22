package com.supermartijn642.wormhole.particle;

import com.supermartijn642.core.network.BasePacket;
import com.supermartijn642.core.network.PacketContext;
import net.minecraft.network.PacketBuffer;

/**
 * Sends a ring of the travel effect to a client. This version has no particle types of its own which the server could send.
 * <p>
 * Created 23/12/2026 by SuperMartijn642
 */
public class TravelRingPacket implements BasePacket {

    private int color;
    private double x, y, z;
    private double width, height;
    private int delay;

    public TravelRingPacket(double x, double y, double z, int color, double width, double height, int delay){
        this.x = x;
        this.y = y;
        this.z = z;
        this.color = color;
        this.width = width;
        this.height = height;
        this.delay = delay;
    }

    public TravelRingPacket(){
    }

    @Override
    public void write(PacketBuffer buffer){
        buffer.writeDouble(this.x);
        buffer.writeDouble(this.y);
        buffer.writeDouble(this.z);
        buffer.writeInt(this.color);
        buffer.writeDouble(this.width);
        buffer.writeDouble(this.height);
        buffer.writeInt(this.delay);
    }

    @Override
    public void read(PacketBuffer buffer){
        this.x = buffer.readDouble();
        this.y = buffer.readDouble();
        this.z = buffer.readDouble();
        this.color = buffer.readInt();
        this.width = buffer.readDouble();
        this.height = buffer.readDouble();
        this.delay = buffer.readInt();
    }

    @Override
    public void handle(PacketContext context){
        TravelRingParticle.spawn(this.x, this.y, this.z, this.color, this.width, this.height, this.delay);
    }
}
