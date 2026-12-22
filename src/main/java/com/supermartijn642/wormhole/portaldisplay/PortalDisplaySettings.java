package com.supermartijn642.wormhole.portaldisplay;

import com.supermartijn642.wormhole.portal.PortalSettings;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.common.util.Constants;

import java.util.Objects;

/**
 * Settings of a whole screen of portal displays, every display in the screen has a copy.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class PortalDisplaySettings {

    public static final PortalDisplaySettings DEFAULT = new PortalDisplaySettings(null, true, null);

    /**
     * What to show, {@code null} if it wasn't chosen and depends on the size of the screen
     */
    public final DisplayMode mode;
    /**
     * Whether clicking a target in the target list opens the portal to that target
     */
    public final boolean clickTargets;
    /**
     * Position of any part of the linked portal, {@code null} to use the portal the screen touches
     */
    public final BlockPos link;

    public PortalDisplaySettings(DisplayMode mode, boolean clickTargets, BlockPos link){
        this.mode = mode;
        this.clickTargets = clickTargets;
        this.link = link;
    }

    /**
     * @return what a screen of the given size shows with these settings
     */
    public DisplayMode getMode(int width, int height){
        if(this.mode != null)
            return this.mode;
        return width == 1 && height == 1 ? DisplayMode.COLOR : DisplayMode.TARGET;
    }

    public PortalDisplaySettings withMode(DisplayMode mode){
        return new PortalDisplaySettings(mode, this.clickTargets, this.link);
    }

    public PortalDisplaySettings withClickTargets(boolean clickTargets){
        return new PortalDisplaySettings(this.mode, clickTargets, this.link);
    }

    public PortalDisplaySettings withLink(BlockPos link){
        return new PortalDisplaySettings(this.mode, this.clickTargets, link);
    }

    public NBTTagCompound write(){
        NBTTagCompound tag = new NBTTagCompound();
        if(this.mode != null)
            tag.setString("mode", this.mode.getName());
        tag.setBoolean("clickTargets", this.clickTargets);
        if(this.link != null)
            tag.setTag("link", NBTUtil.createPosTag(this.link));
        return tag;
    }

    /**
     * Reads the settings from the given tag, anything missing or unknown gets its default value.
     */
    public static PortalDisplaySettings read(NBTTagCompound tag){
        return new PortalDisplaySettings(
            PortalSettings.readEnum(tag, "mode", DisplayMode.values(), DEFAULT.mode),
            tag.hasKey("clickTargets") ? tag.getBoolean("clickTargets") : DEFAULT.clickTargets,
            tag.hasKey("link", Constants.NBT.TAG_COMPOUND) ? NBTUtil.getPosFromTag(tag.getCompoundTag("link")) : null
        );
    }

    @Override
    public boolean equals(Object o){
        if(this == o)
            return true;
        if(!(o instanceof PortalDisplaySettings))
            return false;
        PortalDisplaySettings other = (PortalDisplaySettings)o;
        return this.mode == other.mode && this.clickTargets == other.clickTargets && Objects.equals(this.link, other.link);
    }

    @Override
    public int hashCode(){
        return Objects.hash(this.mode, this.clickTargets, this.link);
    }
}
