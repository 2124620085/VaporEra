package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModItemStackModifiers;
import java.util.concurrent.ThreadLocalRandom;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifier;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifierType;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.world.item.ItemStack;

/** TFC invokes this once for the entire barrel batch. */
public enum RandomMilkGoodsModifier implements ItemStackModifier
{
    INSTANCE;

    @Override
    public ItemStack apply(ItemStack stack, ItemStack input, Context context)
    {
        if (context != Context.DEFAULT || stack.isEmpty())
        {
            return stack;
        }

        stack.set(ModDataComponents.PERISHABLE_GOODS, new PerishableGoods(
            Calendars.SERVER.getTotalCalendarDays(), Config.COMMERCIAL_MILK_LIFETIME_DAYS.get()));
        if (Config.TRADE_QUALITY_ENABLED.get())
        {
            TradeQualityHelper.apply(stack, rollQuality());
        }
        return stack;
    }

    private static TradeQuality rollQuality()
    {
        final int copper = Config.COMMERCIAL_MILK_QUALITY_COPPER.get();
        final int iron = Config.COMMERCIAL_MILK_QUALITY_IRON.get();
        final int steel = Config.COMMERCIAL_MILK_QUALITY_STEEL.get();
        final long total = (long) Config.COMMERCIAL_MILK_QUALITY_NONE.get() + copper + iron + steel;
        if (total == 0)
        {
            return TradeQuality.NONE;
        }

        final long roll = ThreadLocalRandom.current().nextLong(total);
        if (roll < steel) return TradeQuality.STEEL;
        if (roll < (long) steel + iron) return TradeQuality.IRON;
        if (roll < (long) steel + iron + copper) return TradeQuality.COPPER;
        return TradeQuality.NONE;
    }

    @Override
    public ItemStackModifierType<?> type()
    {
        return ModItemStackModifiers.RANDOM_MILK_GOODS.get();
    }
}
