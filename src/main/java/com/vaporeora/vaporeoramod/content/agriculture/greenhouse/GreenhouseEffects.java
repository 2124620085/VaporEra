package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.vaporeora.vaporeoramod.Config;

/**
 * Per-greenhouse gameplay modifiers.
 *
 * <p>A normal greenhouse uses the configured small growth bonus. An electric
 * greenhouse only applies its advanced effects (2x growth, 2x harvest, no
 * season/climate checks) while it has enough FE in its buffer. When the
 * controller loses power it unregisters its area entirely, so the crop and
 * fruit-tree mixins see an ordinary (outdoor) climate.</p>
 */
public final class GreenhouseEffects
{
    private final boolean electric;
    private volatile boolean powered;

    public GreenhouseEffects(boolean electric)
    {
        this.electric = electric;
        this.powered = !electric;
    }

    public boolean isElectric()
    {
        return electric;
    }

    public boolean isPowered()
    {
        return powered;
    }

    public void setPowered(boolean powered)
    {
        this.powered = powered;
    }

    /**
     * @return true only for a powered electric greenhouse. Normal greenhouses
     *         return false, so this is the single gate for all advanced effects.
     */
    public boolean hasElectricBoost()
    {
        return electric && powered;
    }

    public double growthMultiplier()
    {
        if (electric)
        {
            // An unpowered electric greenhouse must not silently fall back to
            // the normal greenhouse bonus: it is fully stopped.
            return powered
                ? Config.ELECTRIC_GREENHOUSE_GROWTH_MULTIPLIER.get().doubleValue()
                : 1.0;
        }
        return Config.GREENHOUSE_GROWTH_MULTIPLIER.get().doubleValue();
    }

    public double yieldMultiplier()
    {
        return hasElectricBoost()
            ? Config.ELECTRIC_GREENHOUSE_YIELD_MULTIPLIER.get().doubleValue()
            : 1.0;
    }

    public static boolean hasElectricBoost(GreenhouseArea area)
    {
        return area != null && area.effects().hasElectricBoost();
    }
}
