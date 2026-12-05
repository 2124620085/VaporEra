package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.server.level.ServerLevel;

public final class TradeLimitCalculator
{
    public enum Mode { DYNAMIC_PRICE, PLAYER_SCALED, NONE }
    public enum Scope { PLAYER, REGION }
    public enum PlayerScope { REGION, SERVER }
    public enum ScaleMode { LINEAR, EXPONENTIAL }
    public enum Rate { NORMAL, HALF, ONE_COIN }

    // Wire-compatible fixed point. Money is kept in half-cents so a half-price sale can retain an odd cent.
    public static final int FULL_SCALE = 1000;
    public static final int HALF_CENTS_PER_COIN = 2 * TradeCurrency.CENTS_PER_COIN;
    static final int BUY = 1;
    static final int COUNT = 2;
    static final int PAYOUT = 4;

    record Terms(Mode mode, Rate rate, int sales, int players, int scale, int flags, int remaining, boolean stopsAll)
    {
        int bundleSize(int base) { return scaleUp(base, (flags & COUNT) != 0 ? scale : FULL_SCALE); }
        int buyPrice(int base) { return scaleUp(base, (flags & BUY) != 0 ? scale : FULL_SCALE); }

        long payout(long hundredthsOfCent)
        {
            return TradeLimitCalculator.payout(rate, hundredthsOfCent, (flags & PAYOUT) != 0 ? scale : FULL_SCALE);
        }

        boolean blocksOtherTrades() { return remaining == 0 && stopsAll; }

        boolean accepts(long coins) { return remaining < 0 || (remaining > 0 && coins <= remaining); }
    }

    static Terms terms(ServerLevel level, TradeRegionData.Region region, TradeRegionData.Account account,
                       int personalSales)
    {
        final Mode mode = Config.TRADE_LIMIT_MODE.get();
        final int sales = Config.TRADE_SELL_SCOPE.get() == Scope.REGION ? account.sales() : personalSales;
        final int players = mode == Mode.PLAYER_SCALED ? countPlayers(level, region) : 0;
        final int scale = mode == Mode.PLAYER_SCALED ? playerScale(players) : FULL_SCALE;
        final Rate rate = mode == Mode.DYNAMIC_PRICE ? dynamicRate(sales) : Rate.NORMAL;
        int flags = 0;
        if (mode == Mode.PLAYER_SCALED)
        {
            if (Config.TRADE_SCALE_BUY.get()) flags |= BUY;
            if (Config.TRADE_SCALE_SELL_COUNT.get()) flags |= COUNT;
            if (Config.TRADE_SCALE_SELL_PAYOUT.get()) flags |= PAYOUT;
        }
        final long cap = scaleUp(Config.TRADE_REGION_COIN_CAP.get(), Config.TRADE_SCALE_CAP.get() ? scale : FULL_SCALE);
        final int remaining = Config.TRADE_REGION_CAP_ENABLED.get() ? (int) Math.max(0, cap - account.coinsPaid()) : -1;
        return new Terms(mode, rate, sales, players, scale, flags, remaining, Config.TRADE_REGION_CAP_STOPS_ALL.get());
    }

    private static Rate dynamicRate(int sales)
    {
        if (sales >= Config.TRADE_ONE_COIN_AFTER.get()) return Rate.ONE_COIN;
        return sales >= Config.TRADE_HALF_AFTER.get() ? Rate.HALF : Rate.NORMAL;
    }

    private static int countPlayers(ServerLevel level, TradeRegionData.Region region)
    {
        if (Config.TRADE_PLAYER_SCOPE.get() == PlayerScope.SERVER)
            return level.getServer().getPlayerList().getPlayerCount();
        int count = 0;
        for (var player : level.players())
        {
            if (region.equals(TradeRegionData.Region.at(level, player.blockPosition(), region.size()))) count++;
        }
        return count;
    }

    private static int playerScale(int players)
    {
        final int extra = Math.max(0, players - 1);
        final double multiplier = Config.TRADE_SCALE_MODE.get() == ScaleMode.EXPONENTIAL
            ? Math.scalb(1.0, extra) : 1 + extra * Config.TRADE_SCALE_STEP.get();
        return (int) Math.round(Math.min(multiplier, Config.TRADE_SCALE_MAX.get()) * FULL_SCALE);
    }

    static int scaleUp(int base, int scale)
    {
        return (int) Math.ceilDiv((long) base * scale, FULL_SCALE);
    }

    /** Round the whole sale once to the ledger's half-cent unit. */
    static long payout(Rate rate, long hundredthsOfCent, int scale)
    {
        return switch (rate)
        {
            case HALF -> hundredthsOfCent / 100;
            case ONE_COIN -> HALF_CENTS_PER_COIN;
            case NORMAL -> 2 * hundredthsOfCent * scale / (100L * FULL_SCALE);
        };
    }

    record Settlement(long coins, int remainder) {}

    static Settlement settle(long halfCents, int previousRemainder)
    {
        final long total = halfCents + previousRemainder;
        return new Settlement(total / HALF_CENTS_PER_COIN, (int) (total % HALF_CENTS_PER_COIN));
    }

    private TradeLimitCalculator() {}
}
