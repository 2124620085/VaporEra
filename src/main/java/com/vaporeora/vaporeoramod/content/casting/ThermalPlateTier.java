package com.vaporeora.vaporeoramod.content.casting;

/**
 * Thermal plate tiers for the metal condenser.
 *
 * <p>The multiplier is applied to the TFC mold cooling rate. Silver cools
 * fastest but melts at 961°C, copper is balanced, and the graphite composite
 * is slow but never melts.</p>
 */
public enum ThermalPlateTier
{
    SILVER("silver", 4.0f, 961.0f, false),
    COPPER("copper", 3.0f, 1085.0f, false),
    GRAPHITE("graphite", 2.0f, Float.MAX_VALUE, true);

    private final String id;
    private final float multiplier;
    private final float meltTemperature;
    private final boolean indestructible;

    ThermalPlateTier(String id, float multiplier, float meltTemperature, boolean indestructible)
    {
        this.id = id;
        this.multiplier = multiplier;
        this.meltTemperature = meltTemperature;
        this.indestructible = indestructible;
    }

    public String id()
    {
        return id;
    }

    public float multiplier()
    {
        return multiplier;
    }

    public float meltTemperature()
    {
        return meltTemperature;
    }

    public boolean indestructible()
    {
        return indestructible;
    }
}
