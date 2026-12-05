package com.vaporeora.vaporeoramod.content.trade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public final class TradeCatalog
{
    static final ResourceLocation COMPOST = id("tfc:compost");
    private TradeCatalog() {}

    public record Offer(ResourceLocation item, int count, int coins, int stock, boolean special, boolean planting)
    {
        Offer(ResourceLocation item, int count, int coins, int stock, boolean special)
        {
            this(item, count, coins, stock, special, false);
        }
    }

    static List<Offer> create(ServerLevel level, BlockPos pos, long day, TradeTier tier, TradeValueTable.Values values)
    {
        final long seed = TradeViewBuilder.dailySeed(level.getSeed(), pos.asLong(), level.dimension().location(), 0, tier);
        final var random = new Random(TradeViewBuilder.dailySeed(level.getSeed(), pos.asLong(),
            level.dimension().location(), day, tier) ^ 0x5FD83FE855027233L);
        final var offers = new ArrayList<Offer>();
        final int markup = values.markupPercent(tier);
        if (tier == TradeTier.WILD)
        {
            final int fruitPrice = Math.max(1, (markup + 99) / 100);
            add(offers, "wild_warm_fruit", 4, fruitPrice, 1, 3, random);
            add(offers, "wild_cold_fruit", 4, fruitPrice, 1, 3, random);
            return List.copyOf(offers);
        }
        rotateSeeds(offers, "warm_seeds", 2, seed, day, markup, random);
        rotateSeeds(offers, "cold_seeds", 2, ~seed, day, markup, random);
        rotateSeeds(offers, "temperate_seeds", 1, seed ^ 0x7E348F871CEF2259L, day, markup, random);
        for (String climate : List.of("warm", "temperate", "cold"))
            pickPlant(offers, climate + "_bushes", markup, random);
        if (tier != TradeTier.COPPER)
        {
            for (String climate : List.of("warm", "temperate", "cold"))
                pickPlant(offers, climate + "_saplings", markup, random);
        }
        final int fruitPrice = tier == TradeTier.STEEL ? 2 : 3;
        add(offers, "fresh_crops", 8, fruitPrice, 2, 5, random);
        add(offers, "bush_fruit", 8, fruitPrice, 2, 5, random);
        if (tier != TradeTier.COPPER) add(offers, "tree_fruit", 4, fruitPrice, 2, 5, random);
        if (tier == TradeTier.STEEL)
        {
            final var steel = values.steelTrades();
            final var fertilizer = steel.naturalFertilizer();
            offers.add(new Offer(id("vaporeora:cured_compost"), fertilizer.count(), fertilizer.value(),
                2 + random.nextInt(4), false));
            offers.add(new Offer(id("vaporeora:wootz_city_map"), 1, steel.cityMapPrice(), 1, true));
            for (String nutrient : List.of("nitrogen", "phosphorus", "potassium"))
            {
                if (random.nextDouble() < steel.singleFertilizerChance())
                    offers.add(new Offer(id("vaporeora:bucket/" + nutrient + "_solution"), 1,
                        steel.singleFertilizerPrice(), 1, true));
            }
            if (random.nextDouble() < steel.blueprintChance())
                offers.add(new Offer(ModItems.MASTER_ALLOY_BLUEPRINT.getId(), 1, steel.blueprintPrice(), 1, true));
            rotateTowerCompost(offers, steel.towerCompost(), seed, day, random);
        }
        return List.copyOf(offers);
    }

    private static void rotateTowerCompost(List<Offer> offers, TradeValueTable.Bundle bundle, long seed, long day,
                                           Random random)
    {
        // Cured compost already has a standing offer. Keep failed batches in the exchange trade.
        final var varieties = new ArrayList<>(List.of(ModItems.FISH_COMPOST.getId(), ModItems.FEATHER_COMPOST.getId(),
            ModItems.MANURE_COMPOST.getId(), ModItems.MIXED_COMPOST.getId()));
        Collections.shuffle(varieties, new Random(seed ^ 0xA6BC09D3C819F703L));
        final int start = Math.floorMod(day, varieties.size());
        for (int offset = 0; offset < 2; offset++)
        {
            final var item = varieties.get((start + offset) % varieties.size());
            offers.add(new Offer(item, bundle.count(), bundle.value(), 1 + random.nextInt(2), false));
        }
    }

    private static void rotateSeeds(List<Offer> offers, String tag, int count, long seed, long day, int markup,
                                    Random random)
    {
        final var items = items(tag);
        items.removeIf(item -> offers.stream().anyMatch(offer -> offer.item().equals(item)));
        if (items.isEmpty()) return;
        Collections.shuffle(items, new Random(seed));
        final int start = Math.floorMod(day, items.size()) * count % items.size();
        for (int i = 0; i < Math.min(count, items.size()); i++)
        {
            final var item = items.get((start + i) % items.size());
            offers.add(new Offer(item, 1, price(markup), 2 + random.nextInt(4), false, true));
        }
    }

    private static void pickPlant(List<Offer> offers, String tag, int markup, Random random)
    {
        final var candidates = items(tag);
        candidates.removeIf(item -> offers.stream().anyMatch(offer -> offer.item().equals(item)));
        if (!candidates.isEmpty())
            offers.add(new Offer(candidates.get(random.nextInt(candidates.size())),
                1, price(markup), 1 + random.nextInt(3), false, true));
    }

    private static void add(List<Offer> offers, String tag, int count, int coins, int min, int max, Random random)
    {
        for (var item : items(tag))
        {
            final int stackSize = new net.minecraft.world.item.ItemStack(BuiltInRegistries.ITEM.get(item)).getMaxStackSize();
            offers.add(new Offer(item, Math.min(count, stackSize), coins, min + random.nextInt(max - min + 1), false));
        }
    }

    private static List<ResourceLocation> items(String name)
    {
        final List<ResourceLocation> items = new ArrayList<>();
        final var tag = TagKey.create(Registries.ITEM, id("vaporeora:trade/" + name));
        BuiltInRegistries.ITEM.getTag(tag).ifPresent(set -> set.stream().map(Holder::value)
            .map(BuiltInRegistries.ITEM::getKey).forEach(items::add));
        items.sort(Comparator.naturalOrder());
        return items;
    }

    private static int price(int markup) { return (2 * markup + 99) / 100; }
    private static ResourceLocation id(String name) { return ResourceLocation.parse(name); }
}
