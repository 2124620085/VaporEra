package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.IFood;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Rules shared by the quote preview and server-side settlement. */
final class TradeSession
{
    private static final String CREDIT_KEY = "vaporeora:trade_credit_cents";
    private static final String PLANTING_DAY_KEY = "vaporeora:trade_planting_day";

    private TradeSession() {}

    static boolean boughtPlantingToday(ServerPlayer player, long day)
    {
        final var data = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        return data.contains(PLANTING_DAY_KEY) && data.getLong(PLANTING_DAY_KEY) == day;
    }

    static void recordPlantingPurchase(ServerPlayer player, long day)
    {
        final var persistent = player.getPersistentData();
        final var data = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        data.putLong(PLANTING_DAY_KEY, day);
        persistent.put(Player.PERSISTED_NBT_TAG, data);
    }

    static int freshnessPercent(ItemStack stack, boolean crop, TradePostView view, long ticks,
                                TradeValueTable.Values values)
    {
        final boolean acceptsSemiFresh = view.tier() == TradeTier.IRON || view.tier() == TradeTier.STEEL;
        if (stack.is(ModItems.COMMERCIAL_MILK.get()))
        {
            final var milk = stack.get(ModDataComponents.PERISHABLE_GOODS);
            if (milk == null || milk.producedDay() > view.day()) return 0;
            final long days = milk.remainingDays(view.day());
            if (days >= 2) return 100;
            return days == 1 && acceptsSemiFresh ? values.freshness().semiFreshPrice() : 0;
        }
        if (FoodCapability.isRotten(stack)) return 0;
        if (!crop) return 100;
        final IFood food = FoodCapability.get(stack);
        if (food == null) return 0;
        if (food.getCreationDate() == IFood.NEVER_DECAY_FLAG
            || food.getCreationDate() == IFood.INVISIBLE_NEVER_DECAY_FLAG
            || food.getCreationDate() == IFood.TRANSIENT_NEVER_DECAY_FLAG) return 0;
        final long lifetime = FoodCapability.getLifeTime(food.getDecayDateModifier());
        if (lifetime <= 0) return 0;
        final double remaining = ((double) food.getRottenDate() - ticks) / lifetime;
        if (remaining >= values.freshness().freshMin() / 100.0) return 100;
        return acceptsSemiFresh && remaining >= values.freshness().semiFreshMin() / 100.0
            ? values.freshness().semiFreshPrice() : 0;
    }

    static int saleMultiplier(TradeValueTable.Values values, TradeTier tier, TradeQuality quality)
    {
        if (quality == TradeQuality.NONE || tier == TradeTier.WILD) return 1;
        final int limit = tier == TradeTier.STEEL ? 16 : tier.exchangeCount(quality);
        return Math.min(values.qualityMultipliers().getOrDefault(quality, tier.exchangeCount(quality)), limit);
    }

    static int legacyCreditCents(ServerPlayer player)
    {
        return Math.clamp(player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getInt(CREDIT_KEY),
            0, TradeCurrency.CENTS_PER_COIN - 1);
    }

    static void clearLegacyCredit(ServerPlayer player)
    {
        player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).remove(CREDIT_KEY);
    }
}
