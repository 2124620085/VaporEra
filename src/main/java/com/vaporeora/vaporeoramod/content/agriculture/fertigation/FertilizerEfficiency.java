package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseArea;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Resolves how much liquid fertilizer is actually drained for a given nutrient
 * dose. A multiplier below 1.0 means the same nutrient effect costs less
 * liquid.
 *
 * <p>The emitter only asks this class, so the future powered greenhouse can
 * return its own multiplier from here without changing the drip logic.</p>
 */
public final class FertilizerEfficiency
{
    public static double consumptionMultiplier(Level level, BlockPos farmlandPos)
    {
        final GreenhouseArea area = GreenhouseManager.get(level).areaAtNearby(farmlandPos);
        if (area == null)
        {
            return 1.0;
        }
        if (area.effects().hasElectricBoost())
        {
            return Config.ELECTRIC_GREENHOUSE_FERTILIZER_CONSUMPTION.get();
        }
        return Config.GREENHOUSE_FERTILIZER_CONSUMPTION.get();
    }

    private FertilizerEfficiency() {}
}
