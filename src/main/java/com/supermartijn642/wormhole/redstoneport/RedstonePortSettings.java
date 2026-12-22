package com.supermartijn642.wormhole.redstoneport;

import com.supermartijn642.wormhole.portal.PortalSettings;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Objects;
import java.util.UUID;

/**
 * Settings of a single redstone port.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class RedstonePortSettings {

    public static final RedstonePortSettings DEFAULT = new RedstonePortSettings(RedstoneInput.NOTHING, RedstoneOutput.NOTHING, null);

    public final RedstoneInput input;
    public final RedstoneOutput output;
    /**
     * Id of the target for {@link RedstoneInput#OPEN_TARGET}, {@code null} if none was chosen
     */
    public final UUID target;

    public RedstonePortSettings(RedstoneInput input, RedstoneOutput output, UUID target){
        this.input = input;
        this.output = output;
        this.target = target;
    }

    public RedstonePortSettings withInput(RedstoneInput input){
        return new RedstonePortSettings(input, this.output, this.target);
    }

    public RedstonePortSettings withOutput(RedstoneOutput output){
        return new RedstonePortSettings(this.input, output, this.target);
    }

    public RedstonePortSettings withTarget(UUID target){
        return new RedstonePortSettings(this.input, this.output, target);
    }

    /**
     * @return whether only comparators can read the output, because the port also has an input
     */
    public boolean isOutputForComparators(){
        return this.input != RedstoneInput.NOTHING && this.output != RedstoneOutput.NOTHING;
    }

    public NBTTagCompound write(){
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("input", this.input.getName());
        tag.setString("output", this.output.getName());
        if(this.target != null)
            tag.setUniqueId("target", this.target);
        return tag;
    }

    /**
     * Reads the settings from the given tag, anything missing or unknown gets its default value.
     */
    public static RedstonePortSettings read(NBTTagCompound tag){
        return new RedstonePortSettings(
            PortalSettings.readEnum(tag, "input", RedstoneInput.values(), DEFAULT.input),
            PortalSettings.readEnum(tag, "output", RedstoneOutput.values(), DEFAULT.output),
            tag.hasUniqueId("target") ? tag.getUniqueId("target") : null
        );
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof RedstonePortSettings))
            return false;
        RedstonePortSettings other = (RedstonePortSettings)o;
        return this.input == other.input && this.output == other.output && Objects.equals(this.target, other.target);
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.input, this.output, this.target);
    }
}
