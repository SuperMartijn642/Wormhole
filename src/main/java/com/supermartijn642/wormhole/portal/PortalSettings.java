package com.supermartijn642.wormhole.portal;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;
import java.util.Objects;

/**
 * Settings of a single portal, these are kept in the portal's stabilizers.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalSettings {

    public static final PortalSettings DEFAULT = new PortalSettings("", PortalSurface.NEW, PortalLight.BRIGHT, AfterTrip.STAY_OPEN, CloseDelay.NEVER, true, false, true, true);

    /**
     * Custom name of the portal, empty if the portal has no name
     */
    public final String name;
    public final PortalSurface surface;
    public final PortalLight light;
    public final AfterTrip afterTrip;
    public final CloseDelay closeDelay;
    public final boolean reopenWhenCharged;
    public final boolean keepSpeed;
    public final boolean sounds;
    public final boolean particles;

    public PortalSettings(String name, PortalSurface surface, PortalLight light, AfterTrip afterTrip, CloseDelay closeDelay, boolean reopenWhenCharged, boolean keepSpeed, boolean sounds, boolean particles){
        this.name = PortalTarget.limitName(name);
        this.surface = surface;
        this.light = light;
        this.afterTrip = afterTrip;
        this.closeDelay = closeDelay;
        this.reopenWhenCharged = reopenWhenCharged;
        this.keepSpeed = keepSpeed;
        this.sounds = sounds;
        this.particles = particles;
    }

    public PortalSettings withName(String name){
        return new PortalSettings(name, this.surface, this.light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withSurface(PortalSurface surface){
        return new PortalSettings(this.name, surface, this.light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withLight(PortalLight light){
        return new PortalSettings(this.name, this.surface, light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withAfterTrip(AfterTrip afterTrip){
        return new PortalSettings(this.name, this.surface, this.light, afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withCloseDelay(CloseDelay closeDelay){
        return new PortalSettings(this.name, this.surface, this.light, this.afterTrip, closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withReopenWhenCharged(boolean reopenWhenCharged){
        return new PortalSettings(this.name, this.surface, this.light, this.afterTrip, this.closeDelay, reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withKeepSpeed(boolean keepSpeed){
        return new PortalSettings(this.name, this.surface, this.light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, keepSpeed, this.sounds, this.particles);
    }

    public PortalSettings withSounds(boolean sounds){
        return new PortalSettings(this.name, this.surface, this.light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, sounds, this.particles);
    }

    public PortalSettings withParticles(boolean particles){
        return new PortalSettings(this.name, this.surface, this.light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, particles);
    }

    public CompoundTag write(){
        CompoundTag tag = new CompoundTag();
        tag.putString("name", this.name);
        tag.putString("surface", this.surface.getSerializedName());
        tag.putString("light", this.light.getSerializedName());
        tag.putString("afterTrip", this.afterTrip.getSerializedName());
        tag.putString("closeDelay", this.closeDelay.getSerializedName());
        tag.putBoolean("reopenWhenCharged", this.reopenWhenCharged);
        tag.putBoolean("keepSpeed", this.keepSpeed);
        tag.putBoolean("sounds", this.sounds);
        tag.putBoolean("particles", this.particles);
        return tag;
    }

    /**
     * Reads the settings from the given tag, anything missing or unknown gets its default value.
     */
    public static PortalSettings read(CompoundTag tag){
        return new PortalSettings(
            tag.contains("name") ? tag.getString("name") : DEFAULT.name,
            readEnum(tag, "surface", PortalSurface.values(), DEFAULT.surface),
            readEnum(tag, "light", PortalLight.values(), DEFAULT.light),
            readEnum(tag, "afterTrip", AfterTrip.values(), DEFAULT.afterTrip),
            readEnum(tag, "closeDelay", CloseDelay.values(), DEFAULT.closeDelay),
            tag.contains("reopenWhenCharged") ? tag.getBoolean("reopenWhenCharged") : DEFAULT.reopenWhenCharged,
            tag.contains("keepSpeed") ? tag.getBoolean("keepSpeed") : DEFAULT.keepSpeed,
            tag.contains("sounds") ? tag.getBoolean("sounds") : DEFAULT.sounds,
            tag.contains("particles") ? tag.getBoolean("particles") : DEFAULT.particles
        );
    }

    /**
     * @return the value whose name is stored in the given tag, or the default value if the name is missing or unknown
     */
    public static <T extends StringRepresentable> T readEnum(CompoundTag tag, String key, T[] values, T defaultValue){
        String name = tag.getString(key);
        for(T value : values){
            if(value.getSerializedName().equals(name))
                return value;
        }
        return defaultValue;
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof PortalSettings))
            return false;
        PortalSettings other = (PortalSettings)o;
        return this.name.equals(other.name) && this.surface == other.surface && this.light == other.light
            && this.afterTrip == other.afterTrip && this.closeDelay == other.closeDelay
            && this.reopenWhenCharged == other.reopenWhenCharged && this.keepSpeed == other.keepSpeed
            && this.sounds == other.sounds && this.particles == other.particles;
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.name, this.surface, this.light, this.afterTrip, this.closeDelay, this.reopenWhenCharged, this.keepSpeed, this.sounds, this.particles);
    }

    /**
     * What the portal does after something traveled through it.
     */
    public enum AfterTrip implements StringRepresentable {

        STAY_OPEN,
        CLOSE,
        NEXT_TARGET,
        RANDOM_TARGET;

        @Override
        public String getSerializedName(){
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * How long the portal stays open without anything travelling through it.
     */
    public enum CloseDelay implements StringRepresentable {

        NEVER(0),
        TEN_SECONDS(10),
        THIRTY_SECONDS(30),
        ONE_MINUTE(60),
        FIVE_MINUTES(5 * 60);

        private final int seconds;

        CloseDelay(int seconds){
            this.seconds = seconds;
        }

        /**
         * @return the delay in ticks, or {@code 0} if the portal should never close
         */
        public int getTicks(){
            return this.seconds * 20;
        }

        @Override
        public String getSerializedName(){
            return this.name().toLowerCase(Locale.ROOT);
        }
    }
}
