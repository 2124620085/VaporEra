package com.vaporeora.vaporeoramod.content.trade;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vaporeora.vaporeoramod.vaporeora;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

@EventBusSubscriber(modid = vaporeora.MODID)
public final class TradeValueTable extends SimpleJsonResourceReloadListener
{
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation VALUES = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "values");
    private static final Codec<Integer> MULTIPLIER = Codec.intRange(1, 16);

    public record Bundle(int count, int value)
    {
        private static final Codec<Bundle> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 64).fieldOf("count").forGetter(Bundle::count),
            Codec.intRange(1, 1000).fieldOf("value").forGetter(Bundle::value)
        ).apply(i, Bundle::new));
    }

    public record Values(Bundle testMaizeSeeds, int testQualityCap, int milkMinDays,
                         Map<TradeQuality, Integer> qualityMultipliers, Map<TradeTier, Integer> tierMarkup,
                         Map<ResourceLocation, Bundle> items,
                         List<TagBundle> tags, Freshness freshness, SteelTrades steelTrades)
    {
        @Nullable
        public Bundle bundle(ItemStack stack)
        {
            if (stack.isEmpty()) return null;
            final Bundle item = items.get(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            if (item != null) return item;
            for (TagBundle candidate : tags)
            {
                if (stack.is(candidate.tag())) return candidate.bundle();
            }
            return null;
        }

        public int testSellValue(Bundle bundle, TradeQuality quality)
        {
            return bundle.value() * Math.min(testQualityCap, qualityMultipliers.getOrDefault(quality, 1));
        }

        public int markupPercent(TradeTier tier)
        {
            return tierMarkup.getOrDefault(tier, tier.defaultMarkup());
        }

        List<TradePostView.PriceRow> priceRows()
        {
            final var rows = new java.util.ArrayList<TradePostView.PriceRow>();
            tags.forEach(entry -> BuiltInRegistries.ITEM.getTag(entry.tag()).flatMap(set -> set.stream()
                .min(java.util.Comparator.comparing(holder -> BuiltInRegistries.ITEM.getKey(holder.value()))))
                .ifPresent(icon -> {
                    final ResourceLocation id = entry.tag().location();
                    final int group = id.getNamespace().equals(vaporeora.MODID) && id.getPath().startsWith("trade/")
                        ? TradePostView.GROUPS.indexOf(id.getPath().substring("trade/".length())) : -1;
                    rows.add(new TradePostView.PriceRow(icon.value(), group, entry.bundle().count(), entry.bundle().value()));
                }));
            items.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                rows.add(new TradePostView.PriceRow(BuiltInRegistries.ITEM.get(entry.getKey()), -1,
                    entry.getValue().count(), entry.getValue().value())));
            // Opening data has a packet size limit. Input quotes still use the full value table.
            return List.copyOf(rows.subList(0, Math.min(rows.size(), 256)));
        }
    }

    public record SteelTrades(int rottenFoodPerCompost, int rottenCompostPerCompost, Bundle naturalFertilizer,
                              Bundle towerCompost,
                              int cityMapPrice, double singleFertilizerChance, int singleFertilizerPrice,
                              double blueprintChance, int blueprintPrice)
    {
        private static final SteelTrades DEFAULT = new SteelTrades(4, 1, new Bundle(4, 2), new Bundle(5, 2),
            100, 0.08, 20, 0.02, 300);
        private static final Codec<SteelTrades> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, 64).optionalFieldOf("rotten_food_per_compost", 4).forGetter(SteelTrades::rottenFoodPerCompost),
            Codec.intRange(1, 64).optionalFieldOf("rotten_compost_per_compost", 1).forGetter(SteelTrades::rottenCompostPerCompost),
            Bundle.CODEC.optionalFieldOf("natural_fertilizer", DEFAULT.naturalFertilizer()).forGetter(SteelTrades::naturalFertilizer),
            Bundle.CODEC.optionalFieldOf("tower_compost", DEFAULT.towerCompost()).forGetter(SteelTrades::towerCompost),
            Codec.intRange(1, 1000).optionalFieldOf("city_map_price", 100).forGetter(SteelTrades::cityMapPrice),
            Codec.doubleRange(0, 1).optionalFieldOf("single_fertilizer_chance", 0.08).forGetter(SteelTrades::singleFertilizerChance),
            Codec.intRange(1, 1000).optionalFieldOf("single_fertilizer_price", 20).forGetter(SteelTrades::singleFertilizerPrice),
            Codec.doubleRange(0, 1).optionalFieldOf("blueprint_chance", 0.02).forGetter(SteelTrades::blueprintChance),
            Codec.intRange(1, 1000).optionalFieldOf("blueprint_price", 300).forGetter(SteelTrades::blueprintPrice)
        ).apply(i, SteelTrades::new));
    }

    public record Freshness(int freshMin, int semiFreshMin, int semiFreshPrice)
    {
        private static final Freshness DEFAULT = new Freshness(70, 40, 75);
        private static final Codec<Freshness> CODEC = RecordCodecBuilder.<Freshness>create(i -> i.group(
            Codec.intRange(2, 100).fieldOf("fresh_min_percent").forGetter(Freshness::freshMin),
            Codec.intRange(1, 99).fieldOf("semi_fresh_min_percent").forGetter(Freshness::semiFreshMin),
            Codec.intRange(1, 99).fieldOf("semi_fresh_price_percent").forGetter(Freshness::semiFreshPrice)
        ).apply(i, Freshness::new)).validate(value -> value.semiFreshMin < value.freshMin
            ? com.mojang.serialization.DataResult.success(value)
            : com.mojang.serialization.DataResult.error(() -> "Semi-fresh threshold must be below fresh threshold"));
    }

    private record TagBundle(TagKey<Item> tag, Bundle bundle) {}

    private record FileValues(Bundle testMaizeSeeds, int testQualityCap, int milkMinDays,
                              Map<TradeQuality, Integer> qualityMultipliers, Map<TradeTier, Integer> tierMarkup,
                              Map<String, Bundle> bundles, Freshness freshness, SteelTrades steelTrades)
    {
        private static final Codec<FileValues> CODEC = RecordCodecBuilder.create(i -> i.group(
            Bundle.CODEC.fieldOf("test_maize_seeds").forGetter(FileValues::testMaizeSeeds),
            MULTIPLIER.fieldOf("test_quality_cap").forGetter(FileValues::testQualityCap),
            Codec.intRange(1, 365).fieldOf("test_milk_min_days").forGetter(FileValues::milkMinDays),
            Codec.unboundedMap(TradeQuality.CODEC, MULTIPLIER).fieldOf("quality_multipliers").forGetter(FileValues::qualityMultipliers),
            Codec.unboundedMap(TradeTier.CODEC, Codec.intRange(100, 400))
                .optionalFieldOf("tier_markup_percent", Map.of()).forGetter(FileValues::tierMarkup),
            Codec.unboundedMap(Codec.STRING, Bundle.CODEC).fieldOf("bundles").forGetter(FileValues::bundles),
            Freshness.CODEC.optionalFieldOf("freshness", Freshness.DEFAULT).forGetter(FileValues::freshness),
            SteelTrades.CODEC.optionalFieldOf("steel_trades", SteelTrades.DEFAULT).forGetter(FileValues::steelTrades)
        ).apply(i, FileValues::new));

        private Values resolve()
        {
            final var items = new java.util.HashMap<ResourceLocation, Bundle>();
            final var tags = new java.util.ArrayList<TagBundle>();
            bundles.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry -> {
                final String selector = entry.getKey();
                final boolean tag = selector.startsWith("#");
                final ResourceLocation id = ResourceLocation.parse(tag ? selector.substring(1) : selector);
                if (tag)
                {
                    tags.add(new TagBundle(TagKey.create(Registries.ITEM, id), entry.getValue()));
                }
                else
                {
                    if (!BuiltInRegistries.ITEM.containsKey(id))
                    {
                        LOGGER.warn("Unknown item {} in trade values", id);
                    }
                    else
                    {
                        items.put(id, entry.getValue());
                    }
                }
            });
            return new Values(testMaizeSeeds, testQualityCap, milkMinDays, Map.copyOf(qualityMultipliers),
                Map.copyOf(tierMarkup), Map.copyOf(items), List.copyOf(tags), freshness, steelTrades);
        }
    }

    private static volatile Values current = new Values(new Bundle(8, 4), 2, 2, Map.of(), Map.of(), Map.of(),
        List.of(), Freshness.DEFAULT, SteelTrades.DEFAULT);

    private TradeValueTable()
    {
        super(new Gson(), "trade");
    }

    public static Values current()
    {
        return current;
    }

    @SubscribeEvent
    public static void register(AddReloadListenerEvent event)
    {
        event.addListener(new TradeValueTable());
    }

    @SubscribeEvent
    public static void validateTags(TagsUpdatedEvent event)
    {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD)
        {
            for (TagBundle entry : current.tags())
            {
                if (BuiltInRegistries.ITEM.getTag(entry.tag()).isEmpty())
                {
                    LOGGER.warn("Missing item tag #{} in trade values", entry.tag().location());
                }
            }
        }
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> resources, ResourceManager manager, ProfilerFiller profiler)
    {
        final JsonElement json = resources.get(VALUES);
        if (json == null)
        {
            LOGGER.error("Missing trade values file {}", VALUES);
            return;
        }
        try
        {
            final Values loaded = FileValues.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().resolve();
            current = loaded;
            LOGGER.info("Loaded trade values: {} item entries, {} tag entries, test maize base offer {} for {} coins",
                loaded.items().size(), loaded.tags().size(), loaded.testMaizeSeeds().count(), loaded.testMaizeSeeds().value());
        }
        catch (IllegalArgumentException | IllegalStateException | com.google.gson.JsonParseException exception)
        {
            LOGGER.error("Invalid trade values {}: {}", VALUES, exception.getMessage());
        }
        catch (net.minecraft.ResourceLocationException exception)
        {
            LOGGER.error("Invalid item or tag ID in trade values {}: {}", VALUES, exception.getMessage());
        }
    }
}
