package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Clears the per-dimension greenhouse cache when the server stops.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class GreenhouseEvents
{
    @SubscribeEvent
    public static void onLevelUnload(LevelEvent.Unload event)
    {
        if (event.getLevel() instanceof Level level)
        {
            GreenhouseManager.clear(level);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event)
    {
        GreenhouseManager.clearAll();
    }

    private GreenhouseEvents()
    {
    }
}
