package com.vaporeora.vaporeoramod.content.hotair;

import net.minecraft.core.Direction;

/**
 * Provides a tier of hot air to adjacent blocks.
 * <p>
 * Tier 0 = plain air (not hot enough), 1 = hot air, 2 = high-temperature air.
 * The hot blast stove is the first implementation; future hot air pipes can
 * implement this interface as well.
 */
public interface HotAirSource
{
    int AIR_TIER_NONE = 0;
    int AIR_TIER_HOT = 1;
    int AIR_TIER_HIGH = 2;

    int getAirTier();

    default int getAirFlow()
    {
        return getAirTier();
    }

    /**
     * Real-time temperature of the air this source provides, in °C.
     * Machines that idle at the source's temperature use this instead of the
     * coarse tier value.
     */
    default float getAirTemperature()
    {
        return switch (getAirTier())
        {
            case AIR_TIER_HIGH -> 900f;
            case AIR_TIER_HOT -> 600f;
            default -> 0f;
        };
    }

    /**
     * Whether this source can push hot air through the given face.
     * Sources that do not care about direction can keep the default.
     */
    default boolean canOutputTo(Direction direction)
    {
        return direction != Direction.DOWN;
    }
}
