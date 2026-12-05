package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.item.ItemStack;

final class TradeProduct
{
    private TradeProduct() {}

    static TradeQuality quality(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.QUALITY, TradeQuality.NONE);
    }

    static boolean isFresh(ItemStack stack, long day, int milkMinDays)
    {
        if (stack.is(ModItems.COMMERCIAL_MILK.get()))
        {
            final var freshness = stack.get(ModDataComponents.PERISHABLE_GOODS);
            return freshness != null && freshness.remainingDays(day) >= milkMinDays;
        }
        return !FoodCapability.isRotten(stack);
    }

    static ItemStack ordinary(ItemStack stack, int count)
    {
        final var result = stack.copyWithCount(count);
        result.remove(ModDataComponents.QUALITY);
        return result;
    }
}
