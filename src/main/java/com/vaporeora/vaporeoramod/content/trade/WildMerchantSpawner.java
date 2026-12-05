package com.vaporeora.vaporeoramod.content.trade;

import java.util.function.Predicate;
import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "vaporeora")
public final class WildMerchantSpawner
{
    private static final String STATE = "VaporeoraWildTrade";

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()
            || player.tickCount % 20 != 0) return;
        final var calendar = Calendars.get(player.serverLevel());
        final long day = calendar.getTotalCalendarDays();
        TradePromotion.locateCamp(player, day, calendar.getHourOfDay());
        checkEncounter(player, day, calendar.getHourOfDay(), site -> {
            if (!WildCampSavedData.build(player, site, day)) return false;
            if (Config.TRADE_WILD_SITE_PREVIEW.get())
                player.sendSystemMessage(Component.translatable("trade.vaporeora.wild.site_preview",
                    site.getX(), site.getY(), site.getZ()));
            return true;
        });
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event)
    {
        if (event.getServer().getTickCount() % 20 != 0) return;
        for (var level : event.getServer().getAllLevels()) WildCampSavedData.get(level).clearExpired(level);
    }

    /** The callback accepts a validated site. A failed placement can retry without spending the daily allowance. */
    static void checkEncounter(ServerPlayer player, long day, int hour, Predicate<BlockPos> acceptSite)
    {
        final var level = player.serverLevel();
        final var root = player.getPersistentData();
        final var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        final var data = persisted.getCompound(STATE);
        final String region = TradeRegionData.Region.at(level, player.blockPosition(), Config.TRADE_REGION_SIZE.get()).key();
        final String previous = data.getString("region");
        final boolean entered = !previous.isEmpty() && !region.equals(previous);
        if (!region.equals(previous)) data.putString("region", region);
        if (!data.contains("day") || data.getLong("day") != day)
        {
            data.putLong("day", day);
            data.putBoolean("dailyRolled", false);
            data.putBoolean("pending", false);
            data.putInt("encounters", 0);
            data.remove("visited");
        }
        persisted.put(STATE, data);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
        if (!TradePostBlockEntity.isOpenHour(hour) || data.getInt("encounters") >= Config.TRADE_WILD_PER_DAY_LIMIT.get()) return;

        final var visited = data.getCompound("visited");
        final boolean daily = !data.getBoolean("dailyRolled");
        final boolean regional = entered && !visited.contains(region);
        final boolean pending = data.getBoolean("pending");
        // Retry successful rolls at most once every five seconds while searching for usable ground.
        final boolean retry = pending && player.tickCount % 100 == 0;
        if ((!daily && !regional && !retry) || TradePostLocations.get(level).hasNearbyShop(player)) return;

        boolean attempt = pending;
        if (daily)
        {
            data.putBoolean("dailyRolled", true);
            attempt |= player.getRandom().nextDouble() < Config.TRADE_WILD_DAILY_CHANCE.get();
        }
        if (regional && !attempt)
            attempt = player.getRandom().nextDouble() < Config.TRADE_WILD_REGION_CHANCE.get();
        visited.putBoolean(region, true);
        data.put("visited", visited);
        if (!attempt) return;

        final BlockPos site = WildCampSite.find(level, player.blockPosition(), player.getRandom());
        final boolean accepted = site != null && acceptSite.test(site);
        data.putBoolean("pending", !accepted);
        if (accepted) data.putInt("encounters", data.getInt("encounters") + 1);
    }
}
