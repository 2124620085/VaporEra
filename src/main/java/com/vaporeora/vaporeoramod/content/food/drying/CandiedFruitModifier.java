package com.vaporeora.vaporeoramod.content.food.drying;

import com.vaporeora.vaporeoramod.content.food.canning.CanningHelper;
import com.vaporeora.vaporeoramod.registry.ModItemStackModifiers;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifier;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifierType;
import net.minecraft.world.item.ItemStack;

/** Keep the input fruit and replace its preservation traits, including in recipe previews. */
public enum CandiedFruitModifier implements ItemStackModifier
{
    INSTANCE;

    @Override
    public boolean dependsOnInput()
    {
        return true;
    }

    @Override
    public ItemStack apply(ItemStack stack, ItemStack input, Context context)
    {
        return input.isEmpty() ? ItemStack.EMPTY : CanningHelper.createCandiedFruit(input);
    }

    @Override
    public ItemStackModifierType<?> type()
    {
        return ModItemStackModifiers.CANDIED_FRUIT.get();
    }
}
