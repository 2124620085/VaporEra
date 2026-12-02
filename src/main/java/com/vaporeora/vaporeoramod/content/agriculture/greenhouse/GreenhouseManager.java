package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Per-level cache of formed greenhouses. A weak map keyed by the actual Level
 * instance keeps the integrated server and client caches separate.
 *
 * <p>The client cache is populated by the controller block entity sync tag, so
 * TFC crop/fruit-tree tooltips can show the greenhouse temperature too.</p>
 */
public final class GreenhouseManager
{
    private static final Map<Level, GreenhouseManager> MANAGERS =
        Collections.synchronizedMap(new WeakHashMap<>());

    private final Map<Long, GreenhouseArea> areas = new ConcurrentHashMap<>();

    public static GreenhouseManager get(Level level)
    {
        synchronized (MANAGERS)
        {
            return MANAGERS.computeIfAbsent(level, ignored -> new GreenhouseManager());
        }
    }

    public static void clear(Level level)
    {
        MANAGERS.remove(level);
    }

    public static void clearAll()
    {
        MANAGERS.clear();
    }

    public void register(GreenhouseArea area)
    {
        areas.put(area.controller().asLong(), area);
    }

    public void unregister(BlockPos controller)
    {
        areas.remove(controller.asLong());
    }

    public boolean isEmpty()
    {
        return areas.isEmpty();
    }

    @Nullable
    public GreenhouseArea areaAt(BlockPos pos)
    {
        for (GreenhouseArea area : areas.values())
        {
            if (area.contains(pos))
            {
                return area;
            }
        }
        return null;
    }

    @Nullable
    public GreenhouseArea areaAtNearby(BlockPos pos)
    {
        for (GreenhouseArea area : areas.values())
        {
            if (area.containsNearby(pos))
            {
                return area;
            }
        }
        return null;
    }

    public float applyTemperature(BlockPos pos, float baseTemperature)
    {
        final GreenhouseArea area = areaAtNearby(pos);
        return area == null ? baseTemperature : area.climate().getCurrentTemperature();
    }

    /**
     * @return true only when the position is inside a powered electric greenhouse.
     *         Unpowered electric greenhouses unregister their area, so this is
     *         also false while the controller is stopped.
     */
    public boolean isElectricPoweredAt(BlockPos pos)
    {
        final GreenhouseArea area = areaAtNearby(pos);
        return area != null && area.effects().hasElectricBoost();
    }
}
