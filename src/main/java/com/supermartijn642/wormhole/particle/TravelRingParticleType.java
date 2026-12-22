package com.supermartijn642.wormhole.particle;

import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;

import java.util.Locale;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class TravelRingParticleType extends ParticleType<TravelRingParticleType.Options> {

    private static final ParticleOptions.Deserializer<Options> DESERIALIZER = new ParticleOptions.Deserializer<Options>() {
        @Override
        public Options fromCommand(ParticleType<Options> type, StringReader reader) throws CommandSyntaxException {
            reader.expect(' ');
            int color = reader.readInt();
            reader.expect(' ');
            double width = reader.readDouble();
            reader.expect(' ');
            double height = reader.readDouble();
            reader.expect(' ');
            int delay = reader.readInt();
            return ((TravelRingParticleType)type).create(color, width, height, delay);
        }

        @Override
        public Options fromNetwork(ParticleType<Options> type, FriendlyByteBuf buffer){
            return ((TravelRingParticleType)type).create(buffer.readInt(), buffer.readDouble(), buffer.readDouble(), buffer.readVarInt());
        }
    };

    private final Codec<Options> codec = RecordCodecBuilder.create(i -> i.group(
        Codec.INT.fieldOf("color").forGetter(Options::color),
        Codec.DOUBLE.fieldOf("width").forGetter(Options::width),
        Codec.DOUBLE.fieldOf("height").forGetter(Options::height),
        Codec.INT.fieldOf("delay").forGetter(Options::delay)
    ).apply(i, this::create));

    public TravelRingParticleType(){
        super(true, DESERIALIZER);
    }

    /**
     * @param width  width of the entity the ring moves along
     * @param height height of the entity, negative if the ring should move down instead of up
     * @param delay  number of ticks before the ring appears
     */
    public Options create(int color, double width, double height, int delay){
        return new Options(color, width, height, delay);
    }

    @Override
    public Codec<Options> codec(){
        return this.codec;
    }

    public class Options implements ParticleOptions {

        private final int color;
        private final double width, height;
        private final int delay;

        private Options(int color, double width, double height, int delay){
            this.color = color;
            this.width = width;
            this.height = height;
            this.delay = delay;
        }

        public int color(){
            return this.color;
        }

        public double width(){
            return this.width;
        }

        public double height(){
            return this.height;
        }

        public int delay(){
            return this.delay;
        }

        @Override
        public ParticleType<?> getType(){
            return TravelRingParticleType.this;
        }

        @Override
        public void writeToNetwork(FriendlyByteBuf buffer){
            buffer.writeInt(this.color);
            buffer.writeDouble(this.width);
            buffer.writeDouble(this.height);
            buffer.writeVarInt(this.delay);
        }

        @Override
        public String writeToString(){
            return String.format(Locale.ROOT, "%s %d %.2f %.2f %d", BuiltInRegistries.PARTICLE_TYPE.getKey(TravelRingParticleType.this), this.color, this.width, this.height, this.delay);
        }
    }
}
