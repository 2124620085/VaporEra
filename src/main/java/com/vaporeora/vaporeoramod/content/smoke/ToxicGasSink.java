package com.vaporeora.vaporeoramod.content.smoke;

import com.vaporeora.vaporeoramod.recipe.RoastingHazard;

/**
 * Interface for future fume treatment blocks (scrubbers, condensers, filters).
 *
 * A smoke vent checks its six neighbours before releasing gas. Any block entity
 * implementing this interface can take the gas instead of the vent, which keeps
 * the exhaust network open for later harmless-treatment content without
 * changing the furnace or pipe code.
 */
public interface ToxicGasSink
{
    /**
     * Offers toxic gas to this sink.
     *
     * @return how many units were (or, when {@code simulate}, would be) accepted
     */
    int insertToxicGas(RoastingHazard hazard, int amount, boolean simulate);
}
