package com.vaporeora.vaporeoramod.content.trade;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** Shared ledger for traders at the same location, independent of the shop block's lifetime. */
final class TradeRegionData extends SavedData
{
    private static final String ID = "vaporeora_trade_regions";
    private static final Factory<TradeRegionData> FACTORY =
        new Factory<>(TradeRegionData::new, (tag, registries) -> new TradeRegionData(tag));

    record Region(String dimension, int size, int x, int z)
    {
        static Region at(ServerLevel level, BlockPos pos, int size)
        {
            return new Region(level.dimension().location().toString(), size,
                Math.floorDiv(pos.getX(), size * 16), Math.floorDiv(pos.getZ(), size * 16));
        }

        String key()
        {
            return dimension + "/" + size + "/" + x + "/" + z;
        }
    }

    record Window(long index, int days)
    {
        static Window current(ServerLevel level)
        {
            final var calendar = Calendars.get(level);
            final int fixedDays = Config.TRADE_MONTH_DAYS.get();
            final int days = fixedDays == 0 ? calendar.getCalendarDaysInMonth() : fixedDays;
            return new Window(Math.floorDiv(calendar.getTotalCalendarDays(), days), days);
        }
    }

    static final class Account
    {
        private final Window window;
        private long coinsPaid;
        private int sales;
        private final CompoundTag players;
        private final CompoundTag rareSold;

        private Account(Window window, long coinsPaid, int sales, CompoundTag players, CompoundTag rareSold)
        {
            this.window = window;
            this.coinsPaid = coinsPaid;
            this.sales = sales;
            this.players = players;
            this.rareSold = rareSold;
        }

        long coinsPaid() { return coinsPaid; }
        int sales() { return sales; }
        int sales(UUID id) { return Math.max(0, player(id).getInt("sales")); }
        int remainder(UUID id) { return Math.clamp(player(id).getInt("remainder"), 0, 199); }

        private CompoundTag player(UUID id)
        {
            return players.getCompound(id.toString());
        }

        private CompoundTag save()
        {
            final var tag = new CompoundTag();
            tag.putLong("month", window.index());
            tag.putInt("month_days", window.days());
            tag.putLong("coins_paid", coinsPaid);
            tag.putInt("sales", sales);
            tag.put("players", players.copy());
            tag.put("rare_sold", rareSold.copy());
            return tag;
        }
    }

    private final Map<String, Account> accounts = new HashMap<>();

    private TradeRegionData() {}

    private TradeRegionData(CompoundTag tag)
    {
        final var regions = tag.getCompound("regions");
        for (String key : regions.getAllKeys())
        {
            final var entry = regions.getCompound(key);
            final var window = new Window(entry.getLong("month"), entry.getInt("month_days"));
            accounts.put(key, new Account(window, Math.max(0, entry.getLong("coins_paid")),
                Math.max(0, entry.getInt("sales")), entry.getCompound("players"), entry.getCompound("rare_sold")));
        }
    }

    static TradeRegionData get(ServerLevel level)
    {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, ID);
    }

    Account account(Region region, Window window)
    {
        final var known = accounts.get(region.key());
        return known != null && window.equals(known.window)
            ? known : new Account(window, 0, 0, new CompoundTag(), new CompoundTag());
    }

    void recordSale(Region region, Account account, UUID id, long coins, int remainder)
    {
        final var player = account.player(id);
        player.putInt("sales", increment(account.sales(id)));
        player.putInt("remainder", remainder);
        account.players.put(id.toString(), player);
        account.sales = increment(account.sales);
        account.coinsPaid = Math.min(Long.MAX_VALUE - coins, account.coinsPaid) + coins;
        accounts.put(region.key(), account);
        setDirty();
    }

    private static int increment(int value)
    {
        return value == Integer.MAX_VALUE ? value : value + 1;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries)
    {
        final var regions = new CompoundTag();
        accounts.forEach((key, account) -> regions.put(key, account.save()));
        tag.put("regions", regions);
        return tag;
    }
}
