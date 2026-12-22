package com.supermartijn642.wormhole.particle;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Created 22/12/2026 by SuperMartijn642
 */
public class TravelRingParticleType extends ParticleType<TravelRingParticleType.Options> {

    private final MapCodec<Options> codec = RecordCodecBuilder.mapCodec(i -> i.group(
        Codec.INT.fieldOf("color").forGetter(Options::color),
        Codec.DOUBLE.fieldOf("width").forGetter(Options::width),
        Codec.DOUBLE.fieldOf("height").forGetter(Options::height),
        Codec.INT.fieldOf("delay").forGetter(Options::delay)
    ).apply(i, Options::new));
    private final StreamCodec<ByteBuf,Options> streamCodec = StreamCodec.composite(
        ByteBufCodecs.INT, Options::color,
        ByteBufCodecs.DOUBLE, Options::width,
        ByteBufCodecs.DOUBLE, Options::height,
        ByteBufCodecs.VAR_INT, Options::delay,
        Options::new
    );

    public TravelRingParticleType(){
        super(true);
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
    public MapCodec<Options> codec(){
        return this.codec;
    }

    @Override
    public StreamCodec<? super RegistryFriendlyByteBuf,Options> streamCodec(){
        return this.streamCodec;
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
    }
}
