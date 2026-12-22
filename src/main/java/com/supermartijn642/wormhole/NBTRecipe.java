package com.supermartijn642.wormhole;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.supermartijn642.core.block.BaseBlock;
import com.supermartijn642.wormhole.targetdevice.TargetDeviceItem;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.*;

import java.util.HashSet;
import java.util.Set;

/**
 * Created 2/8/2020 by SuperMartijn642
 */
public class NBTRecipe extends ShapedRecipe {

    private static final MapCodec<NBTRecipe> CODEC = RecordCodecBuilder.mapCodec(instance ->
        instance.group(
            Recipe.CommonInfo.MAP_CODEC.forGetter(recipe -> recipe.commonInfo),
            CraftingRecipe.CraftingBookInfo.MAP_CODEC.forGetter(recipe -> recipe.bookInfo),
            ShapedRecipePattern.MAP_CODEC.forGetter(recipe -> recipe.pattern),
            ItemStackTemplate.CODEC.fieldOf("result").forGetter(recipe -> recipe.result)
        ).apply(instance, NBTRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf,NBTRecipe> STREAM_CODEC = StreamCodec.composite(
        Recipe.CommonInfo.STREAM_CODEC,
        recipe -> recipe.commonInfo,
        CraftingRecipe.CraftingBookInfo.STREAM_CODEC,
        recipe -> recipe.bookInfo,
        ShapedRecipePattern.STREAM_CODEC,
        recipe -> recipe.pattern,
        ItemStackTemplate.STREAM_CODEC,
        recipe -> recipe.result,
        NBTRecipe::new
    );
    public static final RecipeSerializer<NBTRecipe> SERIALIZER = new RecipeSerializer<>(CODEC, STREAM_CODEC);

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

    private final ShapedRecipePattern pattern;
    private final ItemStackTemplate result;

    public NBTRecipe(CommonInfo commonInfo, CraftingBookInfo craftingBookInfo, ShapedRecipePattern pattern, ItemStackTemplate result){
        super(commonInfo, craftingBookInfo, pattern, result);
        this.pattern = pattern;
        this.result = result;
    }

    @Override
    public ItemStack assemble(CraftingInput input){
        ItemStack result = this.result.create();
        Set<Item> items = getValidItems();
        loop:
        for(int i = 0; i < input.height(); i++){
            for(int j = 0; j < input.width(); j++){
                ItemStack stack = input.getItem(i * input.width() + j);
                if(!items.contains(stack.getItem()))
                    continue;
                if(stack.has(BaseBlock.TILE_DATA)){
                    CompoundTag data = stack.get(BaseBlock.TILE_DATA);
                    if(stack.is(Item.byBlock(Wormhole.coal_generator))){
                        // The generators use different fuels, so only the energy can be kept
                        CompoundTag energy = new CompoundTag();
                        energy.putInt("energy", data.getIntOr("energy", 0));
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
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input){
        NonNullList<ItemStack> remainingItems = super.getRemainingItems(input);
        for(int i = 0; i < input.size(); i++){
            ItemStack stack = input.getItem(i);
            // Generators broken in versions before 1.2.0 still have their fuel inside
            if(stack.is(Item.byBlock(Wormhole.coal_generator)) && stack.has(BaseBlock.TILE_DATA))
                remainingItems.set(i, stack.get(BaseBlock.TILE_DATA).read("stack", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        }
        return remainingItems;
    }

    @Override
    public RecipeSerializer<ShapedRecipe> getSerializer(){
        //noinspection unchecked,rawtypes
        return (RecipeSerializer)SERIALIZER;
    }
}
