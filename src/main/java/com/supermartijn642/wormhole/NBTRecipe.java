package com.supermartijn642.wormhole;

import com.google.gson.JsonObject;
import com.supermartijn642.wormhole.targetdevice.PortalLink;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipeSerializer;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipe;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.NonNullList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.registries.ForgeRegistryEntry;

import javax.annotation.Nullable;
import java.util.HashSet;
import java.util.Set;

/**
 * Created 2/8/2020 by SuperMartijn642
 */
public class NBTRecipe extends ShapedRecipe {

    public static final IRecipeSerializer<NBTRecipe> SERIALIZER = new Serializer();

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

    public NBTRecipe(ResourceLocation id, String group, int recipeWidth, int recipeHeight, NonNullList<Ingredient> recipeItems, ItemStack recipeOutput){
        super(id, group, recipeWidth, recipeHeight, recipeItems, recipeOutput);
    }

    @Override
    public ItemStack assemble(CraftingInventory inventory){
        CompoundNBT compound = null;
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
                    if(stack.getItem() == Item.byBlock(Wormhole.coal_generator) && compound.contains("tileData", Constants.NBT.TAG_COMPOUND)){
                        CompoundNBT energy = new CompoundNBT();
                        energy.putInt("energy", compound.getCompound("tileData").getInt("energy"));
                        compound.put("tileData", energy);
                    }
                    break loop;
                }
            }
        }

        if(compound != null){
            ItemStack result = this.getResultItem().copy();
            result.getOrCreateTag().merge(compound);
            return result;
        }

        return this.getResultItem().copy();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInventory inventory){
        NonNullList<ItemStack> remainingItems = super.getRemainingItems(inventory);
        for(int i = 0; i < inventory.getContainerSize(); i++){
            ItemStack stack = inventory.getItem(i);
            // Generators broken in versions before 1.2.0 still have their fuel inside
            if(stack.getItem() == Item.byBlock(Wormhole.coal_generator) && stack.hasTag() && stack.getTag().contains("tileData", Constants.NBT.TAG_COMPOUND))
                remainingItems.set(i, ItemStack.of(stack.getTag().getCompound("tileData").getCompound("stack")));
        }
        return remainingItems;
    }

    @Override
    public IRecipeSerializer<?> getSerializer(){
        return super.getSerializer();
    }

    private static class Serializer extends ForgeRegistryEntry<IRecipeSerializer<?>> implements IRecipeSerializer<NBTRecipe> {

        @Override
        public NBTRecipe fromJson(ResourceLocation recipeId, JsonObject json){
            ShapedRecipe recipe = IRecipeSerializer.SHAPED_RECIPE.fromJson(recipeId, json);
            return new NBTRecipe(recipeId, recipe.getGroup(), recipe.getRecipeWidth(), recipe.getRecipeHeight(), recipe.getIngredients(), recipe.getResultItem());
        }

        @Nullable
        @Override
        public NBTRecipe fromNetwork(ResourceLocation recipeId, PacketBuffer buffer){
            ShapedRecipe recipe = IRecipeSerializer.SHAPED_RECIPE.fromNetwork(recipeId, buffer);
            return new NBTRecipe(recipeId, recipe.getGroup(), recipe.getRecipeWidth(), recipe.getRecipeHeight(), recipe.getIngredients(), recipe.getResultItem());
        }

        @Override
        public void toNetwork(PacketBuffer buffer, NBTRecipe recipe){
            IRecipeSerializer.SHAPED_RECIPE.toNetwork(buffer, recipe);
        }
    }
}
