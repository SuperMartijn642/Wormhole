package com.supermartijn642.wormhole.data;

import com.supermartijn642.core.generator.RecipeGenerator;
import com.supermartijn642.core.generator.ResourceCache;
import com.supermartijn642.wormhole.NBTRecipe;
import com.supermartijn642.wormhole.Wormhole;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Created 06/10/2022 by SuperMartijn642
 */
public class WormholeRecipeGenerator extends RecipeGenerator {

    // Newer Forge versions have 'c' tags in Tags.Items, which older versions the mod runs on don't have
    private static final TagKey<Item> COBBLESTONE = forgeTag("cobblestone");
    private static final TagKey<Item> DUSTS_GLOWSTONE = forgeTag("dusts/glowstone");
    private static final TagKey<Item> DUSTS_REDSTONE = forgeTag("dusts/redstone");
    private static final TagKey<Item> ENDER_PEARLS = forgeTag("ender_pearls");
    private static final TagKey<Item> GEMS_LAPIS = forgeTag("gems/lapis");
    private static final TagKey<Item> GEMS_QUARTZ = forgeTag("gems/quartz");
    private static final TagKey<Item> GLASS_PANES = forgeTag("glass_panes");
    private static final TagKey<Item> INGOTS_GOLD = forgeTag("ingots/gold");
    private static final TagKey<Item> INGOTS_IRON = forgeTag("ingots/iron");
    private static final TagKey<Item> OBSIDIAN = forgeTag("obsidian");
    private static final TagKey<Item> STORAGE_BLOCKS_LAPIS = forgeTag("storage_blocks/lapis");
    private static final TagKey<Item> STORAGE_BLOCKS_REDSTONE = forgeTag("storage_blocks/redstone");

    private static TagKey<Item> forgeTag(String name){
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath("forge", name));
    }

    public WormholeRecipeGenerator(ResourceCache cache){
        super("wormhole", cache);
    }

    @Override
    public void generate(){
        // Portal frame
        this.shaped(Wormhole.portal_frame, 2)
            .pattern("ABA")
            .pattern("BCB")
            .pattern("ABA")
            .input('A', INGOTS_IRON)
            .input('B', COBBLESTONE)
            .input('C', OBSIDIAN)
            .unlockedBy(INGOTS_IRON);

        // Portal stabilizer
        this.shaped(Wormhole.portal_stabilizer)
            .pattern("ABA")
            .pattern("CDC")
            .pattern("AEA")
            .input('A', INGOTS_IRON)
            .input('B', STORAGE_BLOCKS_LAPIS)
            .input('C', DUSTS_GLOWSTONE)
            .input('D', ENDER_PEARLS)
            .input('E', STORAGE_BLOCKS_REDSTONE)
            .unlockedBy(ENDER_PEARLS);

        // Dimensional core
        this.shaped(Wormhole.dimensional_core)
            .pattern("ABA")
            .pattern("BCB")
            .pattern("ABA")
            .input('A', INGOTS_IRON)
            .input('B', OBSIDIAN)
            .input('C', Items.ENDER_EYE)
            .unlockedBy(Items.ENDER_EYE);

        // Redstone port
        this.shaped(Wormhole.redstone_port)
            .pattern(" C ")
            .pattern("BAB")
            .pattern(" B ")
            .input('A', Wormhole.portal_frame)
            .input('B', DUSTS_REDSTONE)
            .input('C', Items.COMPARATOR)
            .unlockedBy(Wormhole.portal_frame);

        // Portal display
        this.shaped(Wormhole.portal_display, 4)
            .pattern("BBB")
            .pattern("CAC")
            .pattern("BBB")
            .input('A', Wormhole.portal_frame)
            .input('B', GLASS_PANES)
            .input('C', DUSTS_GLOWSTONE)
            .unlockedBy(Wormhole.portal_frame);

        // Basic energy cell
        this.shaped(Wormhole.basic_energy_cell)
            .pattern("ABA")
            .pattern("BCB")
            .pattern("ABA")
            .input('A', INGOTS_IRON)
            .input('B', DUSTS_REDSTONE)
            .input('C', STORAGE_BLOCKS_REDSTONE)
            .unlockedBy(INGOTS_IRON);

        // Advanced energy cell
        this.shaped(Wormhole.advanced_energy_cell)
            .customSerializer(NBTRecipe.SERIALIZER)
            .pattern("ABA")
            .pattern("CDC")
            .pattern("ABA")
            .input('A', INGOTS_IRON)
            .input('B', GEMS_QUARTZ)
            .input('C', Items.REPEATER)
            .input('D', Wormhole.basic_energy_cell)
            .unlockedBy(Wormhole.basic_energy_cell);

        // Basic target cell
        this.shaped(Wormhole.basic_target_cell)
            .pattern("ABA")
            .pattern("BCB")
            .pattern("ABA")
            .input('A', INGOTS_IRON)
            .input('B', GEMS_LAPIS)
            .input('C', Items.COMPASS)
            .unlockedBy(INGOTS_IRON);

        // Advanced target cell
        this.shaped(Wormhole.advanced_target_cell)
            .customSerializer(NBTRecipe.SERIALIZER)
            .pattern("ABA")
            .pattern("CDC")
            .pattern("ABA")
            .input('A', INGOTS_IRON)
            .input('B', GEMS_LAPIS)
            .input('C', DUSTS_GLOWSTONE)
            .input('D', Wormhole.basic_target_cell)
            .unlockedBy(Wormhole.basic_target_cell);

        // Coal generator
        this.shaped(Wormhole.coal_generator)
            .pattern("ABA")
            .pattern("ACA")
            .pattern("ADA")
            .input('A', INGOTS_IRON)
            .input('B', ENDER_PEARLS)
            .input('C', Items.FURNACE)
            .input('D', DUSTS_REDSTONE)
            .unlockedBy(INGOTS_IRON);

        // Ender generator
        this.shaped(Wormhole.ender_generator)
            .customSerializer(NBTRecipe.SERIALIZER)
            .pattern("ABA")
            .pattern("BCB")
            .pattern("DDD")
            .input('A', INGOTS_IRON)
            .input('B', ENDER_PEARLS)
            .input('C', Wormhole.coal_generator)
            .input('D', OBSIDIAN)
            .unlockedBy(Wormhole.coal_generator);

        // Target definition device
        this.shaped(Wormhole.target_device)
            .pattern("  A")
            .pattern("BCB")
            .pattern("BDB")
            .input('A', DUSTS_REDSTONE)
            .input('B', INGOTS_IRON)
            .input('C', ENDER_PEARLS)
            .input('D', Items.COMPASS)
            .unlockedBy(INGOTS_IRON);

        // Advanced target definition device
        this.shaped(Wormhole.advanced_target_device)
            .customSerializer(NBTRecipe.SERIALIZER)
            .pattern("  A")
            .pattern("BCD")
            .pattern("BBB")
            .input('A', DUSTS_GLOWSTONE)
            .input('B', INGOTS_IRON)
            .input('C', Wormhole.target_device)
            .input('D', INGOTS_GOLD)
            .unlockedBy(Wormhole.target_device);
    }
}
