package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** A temporary bonus for one of the categories in the shop's buyback list. */
public record TradeDailyDemand(int category, int bonus)
{
    private static final int CROPS = TradePostView.GROUPS.size();
    private static final List<TagKey<Item>> ANIMAL_CATEGORIES = TradePostView.GROUPS.stream()
        .map(name -> TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("vaporeora", "trade/" + name)))
        .toList();

    static List<TradeDailyDemand> create(ServerLevel level, BlockPos pos, long day, TradeTier tier,
                                          List<TradePostView.PriceRow> rows)
    {
        if (!Config.TRADE_DAILY_DEMAND_ENABLED.get() || tier == TradeTier.WILD) return List.of();
        final var candidates = new ArrayList<>(rows.stream().mapToInt(row -> category(row.icon()))
            .filter(category -> category >= 0).distinct().sorted().boxed().toList());
        if (candidates.isEmpty()) return List.of();
        final var region = TradeRegionData.Region.at(level, pos, Config.TRADE_REGION_SIZE.get());
        final long regionKey = ((long) region.x() << 32) | Integer.toUnsignedLong(region.z());
        final long seed = TradeViewBuilder.dailySeed(level.getSeed(), regionKey,
            level.dimension().location(), day, tier) ^ 0x1A32DB67283A9CC5L;
        final var random = new Random(seed);
        Collections.shuffle(candidates, random);
        final int count = Math.min(candidates.size(), 1 + random.nextInt(2));
        final var demand = new ArrayList<TradeDailyDemand>(count);
        for (int i = 0; i < count; i++)
            demand.add(new TradeDailyDemand(candidates.get(i), 10 + random.nextInt(6)));
        return List.copyOf(demand);
    }

    static int category(Item item)
    {
        if (TradePostView.isCrop(item)) return CROPS;
        final var holder = item.builtInRegistryHolder();
        for (int i = 0; i < ANIMAL_CATEGORIES.size(); i++)
        {
            if (holder.is(ANIMAL_CATEGORIES.get(i))) return i;
        }
        return -1;
    }

    public String labelKey()
    {
        return category == CROPS ? "trade.vaporeora.post.group.crops" : TradePostView.groupKey(category);
    }
}
