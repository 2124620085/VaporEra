package com.vaporeora.vaporeoramod.content.trade;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import net.minecraft.core.Holder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/** Server-generated price sheet sent once with the menu opening data. */
public record TradePostView(TradeTier tier, long day, List<TradeCatalog.Offer> offers, List<PriceRow> purchases,
                            int copperExchange, int ironExchange, int steelExchange, List<TradeDailyDemand> demand)
{
    static final ResourceLocation MAIZE = ResourceLocation.fromNamespaceAndPath("tfc", "seeds/maize");
    private static final TagKey<Item> FRESH_CROPS = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("vaporeora", "trade/fresh_crops"));
    private static final TagKey<Item> ANIMAL_PRODUCTS = TagKey.create(Registries.ITEM,
        ResourceLocation.fromNamespaceAndPath("vaporeora", "trade/animal_products"));
    static final List<String> GROUPS = List.of("raw_meat", "animal_fat", "animal_offal", "hides_small",
        "hides_medium_large", "wool", "eggs", "feathers", "commercial_milk");

    public record PriceRow(Item icon, int group, int count, int coins, boolean crop)
    {
        public PriceRow(Item icon, int group, int count, int coins)
        {
            this(icon, group, count, coins, false);
        }
    }

    static TradePostView create(ServerLevel level, BlockPos pos, long day, TradeTier tier, TradeValueTable.Values values)
    {
        return create(level, pos, day, tier, values, false);
    }

    static TradePostView create(ServerLevel level, BlockPos pos, long day, TradeTier tier, TradeValueTable.Values values,
                                ServerPlayer player)
    {
        return create(level, pos, day, tier, values, WootzCityMapItem.hasUsed(player));
    }

    private static TradePostView create(ServerLevel level, BlockPos pos, long day, TradeTier tier,
                                        TradeValueTable.Values values, boolean blueprintUnlocked)
    {
        final var offers = TradeCatalog.create(level, pos, day, tier, values).stream()
            .filter(offer -> blueprintUnlocked || !offer.item().equals(ModItems.MASTER_ALLOY_BLUEPRINT.getId()))
            .toList();
        final List<PriceRow> rows = new ArrayList<>();
        if (tier != TradeTier.WILD)
        {
            final var crops = new ArrayList<Item>();
            BuiltInRegistries.ITEM.getTag(FRESH_CROPS).ifPresent(tag -> tag.stream().map(Holder::value)
                .forEach(crops::add));
            crops.sort(Comparator.comparing(BuiltInRegistries.ITEM::getKey));
            final Random random = new Random(TradeViewBuilder.dailySeed(level.getSeed(), pos.asLong(),
                level.dimension().location(), day, tier));
            Collections.shuffle(crops, random);
            final int target = Math.min(crops.size(), 3 + random.nextInt(3));
            for (int i = 0; i < target; i++)
            {
                final int count = tier == TradeTier.COPPER ? 8 + random.nextInt(17) : 5 + random.nextInt(11);
                rows.add(new PriceRow(crops.get(i), -1, count, (count + 7) / 8, true));
            }
        }
        values.priceRows().stream().filter(row -> row.icon() != BuiltInRegistries.ITEM.get(MAIZE)
            && (tier != TradeTier.WILD || isAnimalProduct(row.icon()))).forEach(rows::add);
        return new TradePostView(tier, day, offers, List.copyOf(rows),
            exchangeRate(values, tier, TradeQuality.COPPER), exchangeRate(values, tier, TradeQuality.IRON),
            exchangeRate(values, tier, TradeQuality.STEEL), TradeDailyDemand.create(level, pos, day, tier, rows));
    }

    public int demandBonus(Item item)
    {
        if (demand.isEmpty()) return 0;
        final int category = TradeDailyDemand.category(item);
        for (var entry : demand)
        {
            if (entry.category() == category) return entry.bonus();
        }
        return 0;
    }

    TradePostView withOffer(TradeCatalog.Offer offer)
    {
        final var updated = new ArrayList<>(offers);
        updated.add(0, offer);
        return new TradePostView(tier, day, List.copyOf(updated), purchases, copperExchange, ironExchange, steelExchange, demand);
    }

    static boolean isAnimalProduct(Item item)
    {
        return item.builtInRegistryHolder().is(ANIMAL_PRODUCTS);
    }

    private static int exchangeRate(TradeValueTable.Values values, TradeTier tier, TradeQuality quality)
    {
        // Keep ordinary output worth at most the original star item's sale price.
        final int count = Math.min(tier.exchangeCount(quality), TradeSession.saleMultiplier(values, tier, quality));
        return count >= 2 ? count : 0;
    }

    public int exchangeCount(TradeQuality quality)
    {
        return switch (quality)
        {
            case NONE -> 0;
            case COPPER -> copperExchange;
            case IRON -> ironExchange;
            case STEEL -> steelExchange;
        };
    }

    void write(RegistryFriendlyByteBuf buffer)
    {
        buffer.writeEnum(tier);
        buffer.writeLong(day);
        buffer.writeCollection(offers, (out, offer) -> {
            out.writeResourceLocation(offer.item());
            out.writeVarInt(offer.count());
            out.writeVarInt(offer.coins());
            out.writeVarInt(offer.stock());
            out.writeBoolean(offer.special());
            out.writeBoolean(offer.planting());
        });
        buffer.writeByte(copperExchange);
        buffer.writeByte(ironExchange);
        buffer.writeByte(steelExchange);
        buffer.writeCollection(purchases, (out, row) -> {
            out.writeVarInt(BuiltInRegistries.ITEM.getId(row.icon()));
            out.writeByte(row.group());
            out.writeVarInt(row.count());
            out.writeVarInt(row.coins());
            out.writeBoolean(row.crop());
        });
        buffer.writeCollection(demand, (out, entry) -> {
            out.writeByte(entry.category());
            out.writeByte(entry.bonus());
        });
    }

    static boolean isCrop(Item item)
    {
        return item.builtInRegistryHolder().is(FRESH_CROPS);
    }

    PriceRow cropDemand(Item item)
    {
        for (PriceRow row : purchases)
        {
            if (row.crop() && row.icon() == item) return row;
        }
        return null;
    }

    public static TradePostView read(RegistryFriendlyByteBuf buffer)
    {
        final TradeTier tier = buffer.readEnum(TradeTier.class);
        final long day = buffer.readLong();
        final var offers = List.copyOf(buffer.readList(in -> new TradeCatalog.Offer(in.readResourceLocation(),
            in.readVarInt(), in.readVarInt(), in.readVarInt(), in.readBoolean(), in.readBoolean())));
        final int copperExchange = buffer.readByte();
        final int ironExchange = buffer.readByte();
        final int steelExchange = buffer.readByte();
        final var purchases = List.copyOf(buffer.readList(in -> new PriceRow(
            BuiltInRegistries.ITEM.byId(in.readVarInt()), in.readByte(), in.readVarInt(), in.readVarInt(),
            in.readBoolean())));
        final var demand = List.copyOf(buffer.readList(in -> new TradeDailyDemand(in.readUnsignedByte(), in.readUnsignedByte())));
        return new TradePostView(tier, day, offers, purchases, copperExchange, ironExchange, steelExchange, demand);
    }

    public static String groupKey(int group)
    {
        return "trade.vaporeora.post.group." + GROUPS.get(group);
    }
}
