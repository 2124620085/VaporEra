package com.vaporeora.vaporeoramod.content.breath;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Short-lived block-position air supply markers from working vents and hand
 * fans. Safety lamps use this to tell whether their own position is ventilated
 * without scanning every vent in the area.
 */
public final class AirSupplyRegistry
{
    private static final Map<ResourceKey<Level>, Map<BlockPos, Entry>> ENTRIES = new HashMap<>();

    private AirSupplyRegistry()
    {
    }

    public record Entry(BlockPos pos, double radius, long until)
    {
    }

    public static void register(ServerLevel level, BlockPos pos, double radius, int ticks)
    {
        if (radius <= 0.0)
        {
            return;
        }
        final BlockPos key = pos.immutable();
        ENTRIES.computeIfAbsent(level.dimension(), ignored -> new HashMap<>())
            .put(key, new Entry(key, radius, level.getGameTime() + Math.max(20, ticks)));
    }

    public static boolean isSupplied(ServerLevel level, BlockPos pos)
    {
        final Map<BlockPos, Entry> entries = ENTRIES.get(level.dimension());
        if (entries == null || entries.isEmpty())
        {
            return false;
        }
        final long now = level.getGameTime();
        entries.entrySet().removeIf(entry -> entry.getValue().until() < now);
        for (Entry entry : entries.values())
        {
            if (pos.distSqr(entry.pos()) <= entry.radius() * entry.radius())
            {
                return true;
            }
        }
        return false;
    }

    public static void clearAll()
    {
        ENTRIES.clear();
    }
}
