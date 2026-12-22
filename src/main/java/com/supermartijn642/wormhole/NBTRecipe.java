package com.supermartijn642.wormhole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.wormhole.targetdevice.PortalLink;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

import java.util.HashSet;
import java.util.Set;

/**
 * Created 2/8/2020 by SuperMartijn642
 */
public class NBTRecipe extends ShapedRecipe {

    public static final RecipeSerializer<NBTRecipe> SERIALIZER = new Serializer();

    private static Set<Item> validItems;

    private static Set<Item> getValidItems(){
        if(validItems == null){
            Set<Item> items = new HashSet<>();
            items.add(Wormhole.target_device);
            items.add(Wormhole.advanced_target_device);

            items.add(Item.byBlock(Wormhole.portal_stabilizer));
            items.add(Item.byBlock(Wormhole.basic_energy_cell));
            items.add(Item.byBlock(Wormhole.advanced_energy_cell));
            items.add(Item.byBlock(Wormhole.basic_target_cell));
            items.add(Item.byBlock(Wormhole.advanced_target_cell));
            items.add(Item.byBlock(Wormhole.coal_generator));
            validItems = items;
        }
        return validItems;
    }

    private final String group;
    private final CraftingBookCategory category;
    private final ShapedRecipePattern pattern;
    private final ItemStack result;
    private final boolean showNotification;

    public NBTRecipe(String group, CraftingBookCategory category, ShapedRecipePattern pattern, ItemStack recipeOutput, boolean showNotification){
        super(group, category, pattern, recipeOutput, showNotification);
        this.group = group;
        this.category = category;
        this.pattern = pattern;
        this.result = recipeOutput;
        this.showNotification = showNotification;
    }

    @Override
    public ItemStack assemble(CraftingContainer inventory, RegistryAccess registryAccess){
        CompoundTag compound = null;
        Set<Item> items = getValidItems();
        loop:
        for(int i = 0; i < inventory.getHeight(); i++){
            for(int j = 0; j < inventory.getWidth(); j++){
                ItemStack stack = inventory.getItem(i * inventory.getWidth() + j);
                if(stack.hasTag() && items.contains(stack.getItem())){
                    compound = stack.getTag().copy();
                    // A portal selected on a target device isn't kept
                    compound.remove(PortalLink.TAG);
                    // The generators use different fuels, so only the energy can be kept
                    if(stack.is(Item.byBlock(Wormhole.coal_generator)) && compound.contains("tileData", Tag.TAG_COMPOUND)){
                        CompoundTag energy = new CompoundTag();
                        energy.putInt("energy", compound.getCompound("tileData").getInt("energy"));
                        compound.put("tileData", energy);
                    }
                    break loop;
                }
            }
        }

        if(compound != null){
            ItemStack result = this.getResultItem(registryAccess).copy();
            result.getOrCreateTag().merge(compound);
            return result;
        }

        return this.getResultItem(registryAccess).copy();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer inventory){
        NonNullList<ItemStack> remainingItems = super.getRemainingItems(inventory);
        for(int i = 0; i < inventory.getContainerSize(); i++){
            ItemStack stack = inventory.getItem(i);
            // Generators broken in versions before 1.2.0 still have their fuel inside
            if(stack.is(Item.byBlock(Wormhole.coal_generator)) && stack.hasTag() && stack.getTag().contains("tileData", Tag.TAG_COMPOUND))
                remainingItems.set(i, ItemStack.of(stack.getTag().getCompound("tileData").getCompound("stack")));
        }
        return remainingItems;
    }

    @Override
    public RecipeSerializer<?> getSerializer(){
        return super.getSerializer();
    }

    private static class Serializer implements RecipeSerializer<NBTRecipe> {

        private static final Codec<NBTRecipe> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                ExtraCodecs.strictOptionalField(Codec.STRING, "group", "").forGetter(recipe -> recipe.group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(recipe -> recipe.category),
                ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
                ItemStack.ITEM_WITH_COUNT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
                ExtraCodecs.strictOptionalField(Codec.BOOL, "show_notification", true).forGetter(recipe -> recipe.showNotification)
            ).apply(instance, NBTRecipe::new));

        @Override
        public Codec<NBTRecipe> codec(){
            return CODEC;
        }

        @Override
        public NBTRecipe fromNetwork(FriendlyByteBuf buffer){
            //noinspection DataFlowIssue
            return fromShapedRecipe(RecipeSerializer.SHAPED_RECIPE.fromNetwork(buffer));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, NBTRecipe recipe){
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }

        private static NBTRecipe fromShapedRecipe(ShapedRecipe recipe){
            return new NBTRecipe(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(null), recipe.showNotification());
        }
    }
}
