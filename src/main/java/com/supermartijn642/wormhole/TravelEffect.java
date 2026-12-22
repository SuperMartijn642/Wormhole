package com.supermartijn642.wormhole;

import com.supermartijn642.wormhole.portal.PortalGroup;
import com.supermartijn642.wormhole.portal.PortalSettings;
import com.supermartijn642.wormhole.portal.PortalTarget;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Rings and sounds at both ends of a trip. Has to be created before the trip, since the portal may change because of it.
 * <p>
 * Created 22/12/2026 by SuperMartijn642
 */
public class TravelEffect {

    private static final int RING_COUNT = 3;
    /**
     * Number of ticks between two rings
     */
    private static final int RING_INTERVAL = 4;
    /**
     * Number of ticks before the first ring appears where the entity arrives
     */
    private static final int ARRIVE_DELAY = 6;
    /**
     * Anything up to this height gets a single ring and softer sounds, so a stream of items isn't too much
     */
    private static final double SMALL_HEIGHT = 0.5;
    /**
     * Colors darker than this are made lighter, since they'd barely be visible otherwise
     */
    private static final double MIN_BRIGHTNESS = 0.35;

    private final ServerLevel level;
    private final Vec3 pos;
    private final PortalSettings settings;
    private final int color;
    private final double width, height;
    private final boolean hasPlayer;

    /**
     * @param entity the lowest entity
     * @param bounds space taken up by the entity and its passengers
     */
    public TravelEffect(PortalGroup group, PortalTarget target, Entity entity, AABB bounds){
        this.level = (ServerLevel)group.level;
        this.pos = entity.position();
        this.settings = group.getSettings();
        this.color = lighten(PortalTarget.getTextColor(getColor(group, target)));
        this.width = Math.max(bounds.getXsize(), bounds.getZsize());
        this.height = bounds.getYsize();
        this.hasPlayer = entity.getSelfAndPassengers().anyMatch(Player.class::isInstance);
    }

    /**
     * @return the target's color, or the color the portal has right now if the target has a random color
     */
    private static DyeColor getColor(PortalGroup group, PortalTarget target){
        if(target.color != null)
            return target.color;
        BlockState state = group.level.getBlockState(group.shape.area.get(0));
        return state.getBlock() instanceof PortalBlock ? state.getValue(PortalBlock.COLOR_PROPERTY) : null;
    }

    private static int lighten(int color){
        int red = color >> 16 & 255, green = color >> 8 & 255, blue = color & 255;
        double brightness = (0.299 * red + 0.587 * green + 0.114 * blue) / 255;
        if(brightness >= MIN_BRIGHTNESS)
            return color & 0xFFFFFF;
        double white = (MIN_BRIGHTNESS - brightness) / (1 - brightness);
        red += (int)((255 - red) * white);
        green += (int)((255 - green) * white);
        blue += (int)((255 - blue) * white);
        return red << 16 | green << 8 | blue;
    }

    public void play(ServerLevel targetLevel, Vec3 targetPos){
        boolean isSmall = this.height <= SMALL_HEIGHT;
        if(this.settings.particles){
            for(int i = 0; i < (isSmall ? 1 : RING_COUNT); i++){
                this.sendRing(this.level, this.pos, -this.height, i * RING_INTERVAL);
                this.sendRing(targetLevel, targetPos, this.height, ARRIVE_DELAY + i * RING_INTERVAL);
            }
        }
        if(this.settings.sounds){
            SoundEvent arriveSound = this.hasPlayer && this.level != targetLevel ? SoundEvents.PORTAL_TRAVEL : SoundEvents.ENDERMAN_TELEPORT;
            playSound(this.level, this.pos, SoundEvents.ENDERMAN_TELEPORT, isSmall ? 0.25f : 1);
            playSound(targetLevel, targetPos, arriveSound, isSmall ? 0.25f : 0.5f);
        }
    }

    private void sendRing(ServerLevel level, Vec3 pos, double height, int delay){
        level.sendParticles(Wormhole.travel_ring_particle.create(this.color, this.width, height, delay), pos.x, pos.y, pos.z, 1, 0, 0, 0, 0);
    }

    private static void playSound(ServerLevel level, Vec3 pos, SoundEvent sound, float volume){
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, 1);
    }
}
