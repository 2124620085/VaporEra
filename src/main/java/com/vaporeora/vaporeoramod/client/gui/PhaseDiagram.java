package com.vaporeora.vaporeoramod.client.gui;

import net.minecraft.util.Mth;
import com.vaporeora.vaporeoramod.content.steelmaking.FragmentRegrowth;

/**
 * A small, game-friendly approximation of the metastable Fe-Fe3C diagram.
 *
 * <p>Real boundaries are curved and include the delta-ferrite and peritectic
 * corners near pure iron. The converter never spends time below 0.02% carbon
 * or above about 4.5%, so those corners can be omitted without misleading the
 * player. The quantities that matter in play are:</p>
 *
 * <ul>
 *   <li>liquidus: 1538 C at 0% C down to 1147 C at 4.3% C, then back up toward
 *       cementite;</li>
 *   <li>solidus: 1538 C down to 1147 C at 2.14% C;</li>
 *   <li>A3: 912 C down to 727 C at the 0.76% eutectoid;</li>
 *   <li>Acm: 727 C up to 1147 C at 2.14% C.</li>
 * </ul>
 */
public final class PhaseDiagram
{
    public static final double MELTING_POINT = 1538.0;
    public static final double EUTECTIC_CARBON = 4.3;
    public static final double EUTECTIC_TEMPERATURE = 1147.0;
    public static final double EUTECTOID_CARBON = 0.76;
    public static final double EUTECTOID_TEMPERATURE = 727.0;
    public static final double MAX_AUSTENITE_CARBON = 2.14;
    public static final double CEMENTITE_CARBON = 6.67;

    private PhaseDiagram()
    {
    }

    public static double liquidusTemperature(double carbon)
    {
        if (carbon <= EUTECTIC_CARBON)
        {
            return FragmentRegrowth.ironRichLiquidus(carbon);
        }
        return EUTECTIC_TEMPERATURE + (MELTING_POINT - EUTECTIC_TEMPERATURE)
            / (CEMENTITE_CARBON - EUTECTIC_CARBON) * (carbon - EUTECTIC_CARBON);
    }

    public static double solidusTemperature(double carbon)
    {
        return FragmentRegrowth.solidus(carbon);
    }

    public static double a3Temperature(double carbon)
    {
        return Math.max(EUTECTOID_TEMPERATURE, 912.0 - 243.42 * carbon);
    }

    public static double acmTemperature(double carbon)
    {
        return Math.min(EUTECTIC_TEMPERATURE,
            EUTECTOID_TEMPERATURE + 304.35 * (carbon - EUTECTOID_CARBON));
    }

    /**
     * Which simplified phase field contains this carbon/temperature pair.
     * Carbon is in percent, temperature in degrees Celsius.
     */
    public static PhaseRegion regionAt(double carbon, double temperature)
    {
        final double c = Mth.clamp(carbon, 0.0, CEMENTITE_CARBON);

        if (temperature >= MELTING_POINT)
        {
            return PhaseRegion.LIQUID;
        }

        if (temperature >= EUTECTIC_TEMPERATURE)
        {
            if (temperature >= liquidusTemperature(c))
            {
                return PhaseRegion.LIQUID;
            }
            if (c <= MAX_AUSTENITE_CARBON)
            {
                return temperature >= solidusTemperature(c)
                    ? PhaseRegion.LIQUID_AUSTENITE
                    : PhaseRegion.AUSTENITE;
            }
            return PhaseRegion.LIQUID_CEMENTITE;
        }

        if (temperature >= EUTECTOID_TEMPERATURE)
        {
            if (c <= EUTECTOID_CARBON)
            {
                return temperature >= a3Temperature(c)
                    ? PhaseRegion.AUSTENITE
                    : PhaseRegion.FERRITE_AUSTENITE;
            }
            if (c <= MAX_AUSTENITE_CARBON)
            {
                return temperature >= acmTemperature(c)
                    ? PhaseRegion.AUSTENITE
                    : PhaseRegion.AUSTENITE_CEMENTITE;
            }
            return PhaseRegion.AUSTENITE_CEMENTITE;
        }

        return PhaseRegion.FERRITE_CEMENTITE;
    }
}
