package com.supermartijn642.wormhole;

import com.google.gson.JsonObject;
import com.supermartijn642.wormhole.targetdevice.PortalLink;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;

import javax.annotation.Nullable;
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

    public NBTRecipe(ResourceLocation id, String group, CraftingBookCategory category, int recipeWidth, int recipeHeight, NonNullList<Ingredient> recipeItems, ItemStack recipeOutput){
        super(id, group, category, recipeWidth, recipeHeight, recipeItems, recipeOutput);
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

        @Override
        public NBTRecipe fromJson(ResourceLocation recipeId, JsonObject json){
            ShapedRecipe recipe = RecipeSerializer.SHAPED_RECIPE.fromJson(recipeId, json);
            return new NBTRecipe(recipeId, recipe.getGroup(), recipe.category(), recipe.getRecipeWidth(), recipe.getRecipeHeight(), recipe.getIngredients(), recipe.getResultItem(null));
        }

        @Nullable
        @Override
        public NBTRecipe fromNetwork(ResourceLocation recipeId, FriendlyByteBuf buffer){
            ShapedRecipe recipe = RecipeSerializer.SHAPED_RECIPE.fromNetwork(recipeId, buffer);
            return new NBTRecipe(recipeId, recipe.getGroup(), recipe.category(), recipe.getRecipeWidth(), recipe.getRecipeHeight(), recipe.getIngredients(), recipe.getResultItem(null));
        }

        @Override
        public void toNetwork(FriendlyByteBuf buffer, NBTRecipe recipe){
            RecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }
    }
}
