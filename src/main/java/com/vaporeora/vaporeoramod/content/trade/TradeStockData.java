package com.vaporeora.vaporeoramod.content.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Daily stock belongs to the address and remains spent when a block is replaced or upgraded. */
final class TradeStockData extends SavedData
{
    private static final Factory<TradeStockData> FACTORY =
        new Factory<>(TradeStockData::new, (tag, registries) -> new TradeStockData(tag.getCompound("shops")));
    private final CompoundTag shops;

    private TradeStockData() { this(new CompoundTag()); }
    private TradeStockData(CompoundTag shops) { this.shops = shops; }

    static TradeStockData get(ServerLevel level)
    {
        return level.getDataStorage().computeIfAbsent(FACTORY, "vaporeora_trade_stock");
    }

    int remaining(BlockPos pos, long day, TradeCatalog.Offer offer)
    {
        final var shop = shops.getCompound(Long.toString(pos.asLong()));
        if (!shop.contains("day") || shop.getLong("day") != day) return offer.stock();
        return Math.max(0, offer.stock() - shop.getCompound("sold").getInt(offer.item().toString()));
    }

    void recordPurchase(BlockPos pos, long day, TradeCatalog.Offer offer)
    {
        final String key = Long.toString(pos.asLong());
        var shop = shops.getCompound(key);
        if (!shop.contains("day") || shop.getLong("day") != day) shop = new CompoundTag();
        final var sold = shop.getCompound("sold");
        final String item = offer.item().toString();
        sold.putInt(item, sold.getInt(item) + 1);
        shop.putLong("day", day);
        shop.put("sold", sold);
        shops.put(key, shop);
        setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
    {
        tag.put("shops", shops.copy());
        return tag;
    }
}
