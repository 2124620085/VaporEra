package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Per-level cache of active ice cellar controllers. The manager is server-side
 * only; the shelf mixins consult it when deciding which preservation trait to
 * apply. Client-side lookups return no controller and keep the original
 * Firmalife trait.
 */
public final class IceCellarManager
{
    private static final Map<Level, IceCellarManager> MANAGERS =
        Collections.synchronizedMap(new WeakHashMap<>());

    private final Map<Long, IceCellarControllerBlockEntity> controllers = new ConcurrentHashMap<>();

    public static IceCellarManager get(Level level)
    {
        synchronized (MANAGERS)
        {
            return MANAGERS.computeIfAbsent(level, ignored -> new IceCellarManager());
        }
    }

    public static void clear(Level level)
    {
        MANAGERS.remove(level);
    }

    public void register(IceCellarControllerBlockEntity controller)
    {
        controllers.put(controller.getBlockPos().asLong(), controller);
    }

    public void unregister(BlockPos pos)
    {
        controllers.remove(pos.asLong());
    }

    public boolean isEmpty()
    {
        return controllers.isEmpty();
    }

    @Nullable
    public IceCellarControllerBlockEntity controllerAt(BlockPos pos)
    {
        for (IceCellarControllerBlockEntity controller : controllers.values())
        {
            if (controller.isRemoved())
            {
                continue;
            }
            if (controller.isValid() && controller.containsInterior(pos))
            {
                return controller;
            }
        }
        return null;
    }

    private IceCellarManager()
    {
    }
}
