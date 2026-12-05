package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModRecipeSerializers;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public final class StripQualityRecipe extends CustomRecipe
{
    public static final StripQualityRecipe INSTANCE = new StripQualityRecipe();

    private StripQualityRecipe()
    {
        super(CraftingBookCategory.MISC);
    }

    @Override
    public boolean matches(CraftingInput input, Level level)
    {
        return !findProduct(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries)
    {
        final ItemStack product = findProduct(input);
        if (product.isEmpty())
        {
            return ItemStack.EMPTY;
        }
        final ItemStack result = product.copyWithCount(1);
        result.remove(ModDataComponents.QUALITY);
        return result;
    }

    private static ItemStack findProduct(CraftingInput input)
    {
        if (input.ingredientCount() != 2)
        {
            return ItemStack.EMPTY;
        }
        ItemStack product = ItemStack.EMPTY;
        boolean hasHammer = false;
        for (ItemStack stack : input.items())
        {
            if (stack.isEmpty())
            {
                continue;
            }
            if (stack.is(ModTags.Items.HAMMERS) && stack.getCount() == 1)
            {
                hasHammer = true;
            }
            else if (!stack.is(ModTags.Items.HAMMERS)
                && stack.getOrDefault(ModDataComponents.QUALITY, TradeQuality.NONE) != TradeQuality.NONE)
            {
                product = stack;
            }
        }
        return hasHammer ? product : ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input)
    {
        final NonNullList<ItemStack> remaining = NonNullList.withSize(input.size(), ItemStack.EMPTY);
        for (int i = 0; i < input.size(); i++)
        {
            final ItemStack stack = input.getItem(i);
            if (stack.is(ModTags.Items.HAMMERS))
            {
                remaining.set(i, stack.copyWithCount(1));
            }
        }
        return remaining;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height)
    {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return ModRecipeSerializers.STRIP_QUALITY.get();
    }
}
