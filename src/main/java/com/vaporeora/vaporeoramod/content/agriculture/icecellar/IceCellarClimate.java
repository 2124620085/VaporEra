package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * Shared climate and preservation math for the ice cellar.
 *
 * <p>The cellar temperature and humidity are simulated by the controller. The
 * preservation multiplier is a smooth blend of the current cellar values: a
 * valid but warm/humid cellar still gives the base 2.5x, while a cellar at the
 * configured cold/dry targets gives the full 8x. The outside temperature and
 * humidity are not used directly in the multiplier; they drive how much work
 * the cold tank and dryer must do to hold the cellar at its target.</p>
 */
public final class IceCellarClimate
{
    private IceCellarClimate()
    {
    }

    public static float ambientTemperature(Level level, BlockPos pos)
    {
        return Climate.getAverageTemperature(level, pos);
    }

    /**
     * Ambient relative humidity in percent. TFC has no humidity value, so we
     * derive it from average rainfall: 0 mm/year -> 20%, 500 mm/year -> 100%.
     */
    public static float ambientHumidity(Level level, BlockPos pos)
    {
        final float rainfall = Climate.getAverageRainfall(level, pos);
        return Mth.clamp(20.0f + 80.0f * (rainfall / 500.0f), 5.0f, 100.0f);
    }

    public static float coldScore(float cellarTemperature)
    {
        final float warm = (float) (double) Config.ICE_CELLAR_COLD_SCORE_WARM_TEMPERATURE.get();
        final float cold = (float) (double) Config.ICE_CELLAR_COLD_SCORE_COLD_TEMPERATURE.get();
        if (warm <= cold)
        {
            return cellarTemperature <= cold ? 1.0f : 0.0f;
        }
        return Mth.clamp((warm - cellarTemperature) / (warm - cold), 0.0f, 1.0f);
    }

    public static float dryScore(float cellarHumidity)
    {
        final float wet = (float) (double) Config.ICE_CELLAR_DRY_SCORE_WET_HUMIDITY.get();
        final float dry = (float) (double) Config.ICE_CELLAR_DRY_SCORE_DRY_HUMIDITY.get();
        if (wet <= dry)
        {
            return cellarHumidity <= dry ? 1.0f : 0.0f;
        }
        return Mth.clamp((wet - cellarHumidity) / (wet - dry), 0.0f, 1.0f);
    }

    public static float preservationMultiplier(float cellarTemperature, float cellarHumidity)
    {
        final float base = (float) (double) Config.ICE_CELLAR_BASE_MULTIPLIER.get();
        final float max = (float) (double) Config.ICE_CELLAR_MAX_MULTIPLIER.get();
        if (max <= base)
        {
            return base;
        }
        final float quality = coldScore(cellarTemperature) * dryScore(cellarHumidity);
        return base + (max - base) * quality;
    }

    public static Holder<FoodTrait> traitFor(float cellarTemperature, float cellarHumidity)
    {
        return ModFoodTraits.iceCellarTraitFor(preservationMultiplier(cellarTemperature, cellarHumidity));
    }

    public static double tierMultiplier(float cellarTemperature, float cellarHumidity)
    {
        final DeferredHolder<FoodTrait, FoodTrait> trait =
            ModFoodTraits.iceCellarTraitFor(preservationMultiplier(cellarTemperature, cellarHumidity));
        return ModFoodTraits.iceCellarMultiplier(trait);
    }

    /**
     * Larger rooms exchange heat and moisture faster and are harder to hold at
     * the target with one cold tank/dryer.
     */
    public static float volumeLoad(int volume)
    {
        final double perBlock = Config.ICE_CELLAR_VOLUME_LOAD_PER_BLOCK.get();
        return Mth.clamp((float) (1.0 + Math.max(0, volume) * perBlock), 1.0f, 8.0f);
    }

    public static float temperatureExchangePerSecond()
    {
        return (float) (double) Config.ICE_CELLAR_TEMPERATURE_EXCHANGE_PER_SECOND.get();
    }

    public static float humidityExchangePerSecond()
    {
        return (float) (double) Config.ICE_CELLAR_HUMIDITY_EXCHANGE_PER_SECOND.get();
    }
}
