package com.vaporeora.vaporeoramod.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/**
 * Two-slot input for the hammer anvil: the item being smashed and the hammer.
 */
public record HammerAnvilInput(ItemStack input, ItemStack tool) implements RecipeInput
{
    @Override
    public ItemStack getItem(int index)
    {
        return switch (index)
        {
            case 0 -> input;
            case 1 -> tool;
            default -> ItemStack.EMPTY;
        };
    }

    @Override
    public int size()
    {
        return 2;
    }
}
