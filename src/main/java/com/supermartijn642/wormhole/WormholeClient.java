package com.supermartijn642.wormhole;

import com.supermartijn642.core.ClientUtils;
import com.supermartijn642.core.block.BlockShape;
import com.supermartijn642.core.gui.WidgetContainerScreen;
import com.supermartijn642.core.gui.WidgetScreen;
import com.supermartijn642.core.registry.ClientRegistrationHandler;
import com.supermartijn642.core.render.RenderUtils;
import com.supermartijn642.wormhole.generator.EnderGeneratorRenderer;
import com.supermartijn642.wormhole.generator.GeneratorBlockEntity;
import com.supermartijn642.wormhole.generator.GeneratorScreen;
import com.supermartijn642.wormhole.portal.screen.PortalScreen;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayRenderer;
import com.supermartijn642.wormhole.portaldisplay.PortalDisplayScreen;
import com.supermartijn642.wormhole.redstoneport.RedstonePortScreen;
import com.supermartijn642.wormhole.screen.ScreenParts;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceScreen;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumHand;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.client.event.DrawBlockHighlightEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Created 7/23/2020 by SuperMartijn642
 */
@Mod.EventBusSubscriber(Side.CLIENT)
public class WormholeClient {

    public static void register(){
        // Resource packs can change how the parts of the screens are stretched
        ((IReloadableResourceManager)ClientUtils.getMinecraft().getResourceManager()).registerReloadListener((IResourceManagerReloadListener)manager -> ScreenParts.clearCache());

        ClientRegistrationHandler handler = ClientRegistrationHandler.get("wormhole");

        // Set translucent render type for the portal
        handler.registerBlockModelTranslucentRenderType(() -> Wormhole.portal_x);
        handler.registerBlockModelTranslucentRenderType(() -> Wormhole.portal_y);
        handler.registerBlockModelTranslucentRenderType(() -> Wormhole.portal_z);
        // The borders of a display have holes, this version doesn't figure that out from the textures
        handler.registerBlockModelCutoutRenderType(() -> Wormhole.portal_display);

        // Register container screens for the generators
        handler.registerContainerScreen(() -> Wormhole.coal_generator_container, container -> WidgetContainerScreen.of(new GeneratorScreen(), container, false));
        handler.registerContainerScreen(() -> Wormhole.ender_generator_container, container -> WidgetContainerScreen.of(new GeneratorScreen(), container, false));
        // Register renderer for the rings and pearl of ender generators
        EnderGeneratorRenderer.registerModels(handler);
        handler.registerCustomBlockEntityRenderer(() -> Wormhole.ender_generator_tile, new EnderGeneratorRenderer());
        // Register renderer for the content of portal displays
        handler.registerCustomBlockEntityRenderer(() -> Wormhole.portal_display_tile, new PortalDisplayRenderer());
        // Register the ring for the travel effect
        handler.registerAtlasSprite(TextureMap.LOCATION_BLOCKS_TEXTURE, "particle/travel_ring");
    }

    public static void openTargetDeviceScreen(EnumHand hand, BlockPos pos, float yaw){
        ClientUtils.displayScreen(WidgetScreen.of(new TargetDeviceScreen(hand, pos, yaw)));
    }

    public static void openPortalScreen(BlockPos pos){
        ClientUtils.displayScreen(WidgetScreen.of(new PortalScreen(pos)));
    }

    public static void openRedstonePortScreen(BlockPos pos){
        ClientUtils.displayScreen(WidgetScreen.of(new RedstonePortScreen(pos)));
    }

    public static void openPortalDisplayScreen(BlockPos pos){
        ClientUtils.displayScreen(WidgetScreen.of(new PortalDisplayScreen(pos)));
    }

    /**
     * Adds a spark coming off an unstable portal. This version has no electric spark, so a tinted critical hit particle takes its place.
     */
    public static void addPortalSpark(double x, double y, double z, double speedX, double speedY, double speedZ, Random random){
        Minecraft minecraft = ClientUtils.getMinecraft();
        // Creating a particle directly skips the particle setting
        int setting = minecraft.gameSettings.particleSetting;
        if(setting == 2 || (setting == 1 && random.nextInt(3) == 0))
            return;

        // The critical hit particle moves at 0.4 times the given speed, the spark at 0.25 times
        Particle particle = minecraft.effectRenderer.spawnEffectParticle(EnumParticleTypes.CRIT.getParticleID(), x, y, z, speedX * 0.625, speedY * 0.625, speedZ * 0.625);
        if(particle != null){
            particle.setRBGColorF(1, 0.9f, 1);
            particle.setMaxAge(random.nextInt(2) + 2);
        }
    }

    /**
     * Show how much energy items generate in the screens of the generators
     */
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent e){
        GeneratorScreen.addItemTooltip(e.getItemStack(), text -> e.getToolTip().add(text.getFormattedText()));
    }

    @SubscribeEvent
    public static void onBlockHighlight(DrawBlockHighlightEvent e){
        if(e.getTarget().typeOfHit != RayTraceResult.Type.BLOCK)
            return;

        World level = ClientUtils.getWorld();
        BlockPos generatorPos = e.getTarget().getBlockPos();
        TileEntity entity = level.getTileEntity(generatorPos);
        if(!(entity instanceof GeneratorBlockEntity))
            return;

        GlStateManager.pushMatrix();
        Vec3d playerPos = RenderUtils.getCameraPosition();
        // Shapes are drawn relative to the generator: Core Lib scales outlines slightly about the origin of the given coordinates, which moves them when they're far from it
        GlStateManager.translate(generatorPos.getX() - playerPos.x, generatorPos.getY() - playerPos.y, generatorPos.getZ() - playerPos.z);

        // Slightly bigger, so the sides don't overlap with those of blocks
        BlockShape area = BlockShape.create(new AxisAlignedBB(BlockPos.ORIGIN).grow(((GeneratorBlockEntity)entity).getEnergyRange() + 0.05));
        // Give each generator its own color, so areas next to each other can be told apart
        Random random = new Random(generatorPos.hashCode());
        float red = random.nextFloat();
        float green = random.nextFloat();
        float blue = random.nextFloat();
        float alpha = 0.3f;
        // The area comes first so the outlines of the blocks are drawn over it
        RenderUtils.renderShape(area, red, green, blue, alpha, true);
        RenderUtils.renderShapeSides(area, red, green, blue, alpha, true);

        for(BlockPos pos : ((GeneratorBlockEntity)entity).getChargingPortalBlocks()){
            BlockShape shape = getCollisionShape(level, pos);
            if(!shape.isEmpty())
                RenderUtils.renderShape(shape.offset(-generatorPos.getX(), -generatorPos.getY(), -generatorPos.getZ()), 66 / 255f, 108 / 255f, 245 / 255f, true);
        }
        for(BlockPos pos : ((GeneratorBlockEntity)entity).getChargingEnergyBlocks()){
            BlockShape shape = getCollisionShape(level, pos);
            if(!shape.isEmpty())
                RenderUtils.renderShape(shape.offset(-generatorPos.getX(), -generatorPos.getY(), -generatorPos.getZ()), 242 / 255f, 34 / 255f, 34 / 255f, false);
        }

        GlStateManager.popMatrix();
    }

    /**
     * @return the collision shape of the block, in world coordinates
     */
    private static BlockShape getCollisionShape(World level, BlockPos pos){
        IBlockState state = level.getBlockState(pos);
        List<AxisAlignedBB> boxes = new ArrayList<>();
        state.addCollisionBoxToList(level, pos, new AxisAlignedBB(pos).grow(2), boxes, null, false);
        return new BlockShape(boxes);
    }
}
