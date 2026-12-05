package com.vaporeora.vaporeoramod.content.trade;

import net.minecraft.resources.ResourceLocation;

/** Calculates a daily purchase quote from the shop's stable identity. */
public final class TradeViewBuilder
{
    private TradeViewBuilder() {}

    public static TradeOffer purchase(ResourceLocation item, TradeValueTable.Bundle base, int markupPercent,
                                      long worldSeed, long packedPos, ResourceLocation dimension, long day, TradeTier tier)
    {
        final long seed = mix(mix(worldSeed ^ packedPos) ^ dimension.toString().hashCode());
        final long offerSeed = mix(seed ^ mix(tier.getSerializedName().hashCode()) ^ mix(item.toString().hashCode()));
        final int phase = Math.floorMod(offerSeed, 3);
        final int direction = (offerSeed & 1) == 0 ? 1 : -1;
        // Each shop rotates through three prices, with a stable starting point and direction.
        final int offset = Math.floorMod(phase + direction * Math.floorMod(day, 3), 3);
        final int dailyBase = Math.max(1, base.value() - 1) + offset;
        final int coins = (dailyBase * markupPercent + 99) / 100;
        return new TradeOffer(item, base.count(), coins, day);
    }

    static long dailySeed(long worldSeed, long packedPos, ResourceLocation dimension, long day, TradeTier tier)
    {
        return mix(mix(worldSeed ^ packedPos) ^ mix(dimension.toString().hashCode())
            ^ mix(day) ^ mix(tier.getSerializedName().hashCode()));
    }

    private static long mix(long value)
    {
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }
}
