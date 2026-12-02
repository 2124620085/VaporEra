package com.vaporeora.vaporeoramod.content.tool;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.util.AxeLoggingHelper;
import net.dries007.tfc.util.events.LoggingEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jetbrains.annotations.Nullable;

/**
 * TFC fells a whole natural tree when the axe is in {@code minecraft:axes}.
 * That path calls {@code destroyBlock} directly, so {@code mineBlock} never
 * runs for the extra logs. Charge the chainsaw here, before TFC starts, and
 * cancel the felling when there is not enough fuel for the whole tree.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class ChainsawEvents
{
    @SubscribeEvent
    public static void onLogging(LoggingEvent event)
    {
        final ItemStack axe = event.getAxe();
        if (!(axe.getItem() instanceof ChainsawItem))
        {
            return;
        }
        if (!PoweredToolHelper.isActive(axe))
        {
            // The chainsaw is in minecraft:axes even when its work mode is off.
            // Cancel TFC felling so an idle chainsaw cannot fell a tree.
            event.setCanceled(true);
            return;
        }

        final int logs = AxeLoggingHelper.findLogs(event.getLevel(), event.getPos()).size();
        final int cost = logs * Config.POWERED_TOOL_FUEL_PER_LOG.get();
        if (PoweredToolHelper.getFuel(axe) < cost)
        {
            // Not enough fuel for the whole tree. Let TFC break the current
            // log normally; mineBlock will consume the remaining fuel.
            event.setCanceled(true);
            return;
        }
        PoweredToolHelper.consumeFuel(axe, cost, findPlayer(event));
    }

    /**
     * LoggingEvent does not carry the player. Find the holder of the exact axe
     * stack so creative-mode fuel rules still apply.
     */
    @Nullable
    private static Player findPlayer(LoggingEvent event)
    {
        if (!(event.getLevel() instanceof ServerLevel level))
        {
            return null;
        }
        for (ServerPlayer player : level.players())
        {
            if (player.getMainHandItem() == event.getAxe())
            {
                return player;
            }
        }
        return null;
    }

    private ChainsawEvents()
    {
    }
}
