package com.supermartijn642.wormhole;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.core.CommonUtils;
import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Function;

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
    public ItemStack assemble(CraftingContainer inventory, HolderLookup.Provider provider){
        ItemStack result = this.getResultItem(provider).copy();
        Set<Item> items = getValidItems();
        loop:
        for(int i = 0; i < inventory.getHeight(); i++){
            for(int j = 0; j < inventory.getWidth(); j++){
                ItemStack stack = inventory.getItem(i * inventory.getWidth() + j);
                if(!items.contains(stack.getItem()))
                    continue;
                if(stack.has(BaseBlock.TILE_DATA)){
                    CompoundTag data = stack.get(BaseBlock.TILE_DATA);
                    if(stack.is(Item.byBlock(Wormhole.coal_generator))){
                        // The generators use different fuels, so only the energy can be kept
                        CompoundTag energy = new CompoundTag();
                        energy.putInt("energy", data.getInt("energy"));
                        data = energy;
                    }
                    result.set(BaseBlock.TILE_DATA, data);
                    break loop;
                }
                if(stack.has(TargetDeviceItem.TARGETS)){
                    result.set(TargetDeviceItem.TARGETS, stack.get(TargetDeviceItem.TARGETS));
                    break loop;
                }
            }
        }
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer inventory){
        NonNullList<ItemStack> remainingItems = super.getRemainingItems(inventory);
        for(int i = 0; i < inventory.getContainerSize(); i++){
            ItemStack stack = inventory.getItem(i);
            // Generators broken in versions before 1.2.0 still have their fuel inside
            if(stack.is(Item.byBlock(Wormhole.coal_generator)) && stack.has(BaseBlock.TILE_DATA))
                remainingItems.set(i, ItemStack.parseOptional(CommonUtils.getRegistryAccess(), stack.get(BaseBlock.TILE_DATA).getCompound("stack")));
        }
        return remainingItems;
    }

    @Override
    public RecipeSerializer<?> getSerializer(){
        return super.getSerializer();
    }

    private static class Serializer implements RecipeSerializer<NBTRecipe> {

        private static final MapCodec<NBTRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(recipe -> recipe.group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(recipe -> recipe.category),
                ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
                Codec.BOOL.optionalFieldOf("show_notification", true).forGetter(recipe -> recipe.showNotification)
            ).apply(instance, NBTRecipe::new));
        private static final StreamCodec<RegistryFriendlyByteBuf,NBTRecipe> STREAM_CODEC = ShapedRecipe.Serializer.STREAM_CODEC.map(
            Serializer::fromShapedRecipe,
            Function.identity()
        );

        @Override
        public MapCodec<NBTRecipe> codec(){
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf,NBTRecipe> streamCodec(){
            return STREAM_CODEC;
        }

        private static NBTRecipe fromShapedRecipe(ShapedRecipe recipe){
            return new NBTRecipe(recipe.getGroup(), recipe.category(), recipe.pattern, recipe.getResultItem(null), recipe.showNotification());
        }
    }
}
