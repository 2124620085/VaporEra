package com.vaporeora.vaporeoramod.content.steelmaking;

/**
 * Helpers for the converter's alloy-steel modes.
 *
 * <p>All additions are ordinary TFC ingots, 100 mB each. Black steel checks
 * TFC's {@code weak_steel} bands (nickel / black bronze each 15-25%, steel
 * implied 50-70%). Blue and red steel check TFC's four-component
 * {@code weak_blue_steel} / {@code weak_red_steel} bands (black steel 50-55%,
 * steel 20-25%, secondary and tertiary 10-15% each).</p>
 */
public final class ConverterAlloys
{
    /** A TFC metal ingot is 100 mB. */
    public static final int MB_PER_INGOT = 100;

    private ConverterAlloys()
    {
    }

    public static int amountMb(int primaryIngots, int secondaryIngots, int tertiaryIngots)
    {
        return Math.max(0, primaryIngots + secondaryIngots + tertiaryIngots) * MB_PER_INGOT;
    }

    /**
     * A candidate alloy bath, split into steel plus up to three additions.
     * Fractions are volume fractions of the whole bath.
     */
    public record Ratios(int steelMb, int primaryMb, int secondaryMb, int tertiaryMb)
    {
        public int totalMb()
        {
            return steelMb + primaryMb + secondaryMb + tertiaryMb;
        }

        public float fraction(int partMb)
        {
            final int total = totalMb();
            return total <= 0 ? 0f : partMb / (float) total;
        }

        public float steelFraction()
        {
            return fraction(steelMb);
        }

        public float primaryFraction()
        {
            return fraction(primaryMb);
        }

        public float secondaryFraction()
        {
            return fraction(secondaryMb);
        }

        public float tertiaryFraction()
        {
            return fraction(tertiaryMb);
        }

        public boolean matchesSimple(double primaryMin, double primaryMax,
                                     double secondaryMin, double secondaryMax)
        {
            if (totalMb() <= 0 || primaryMb <= 0 || secondaryMb <= 0)
            {
                return false;
            }
            final float primary = primaryFraction();
            final float secondary = secondaryFraction();
            return primary >= primaryMin - 1.0E-6 && primary <= primaryMax + 1.0E-6
                && secondary >= secondaryMin - 1.0E-6 && secondary <= secondaryMax + 1.0E-6;
        }

        public boolean matchesAdvanced(double steelMin, double steelMax,
                                       double primaryMin, double primaryMax,
                                       double secondaryMin, double secondaryMax,
                                       double tertiaryMin, double tertiaryMax)
        {
            if (totalMb() <= 0 || primaryMb <= 0 || secondaryMb <= 0 || tertiaryMb <= 0)
            {
                return false;
            }
            final float steel = steelFraction();
            final float primary = primaryFraction();
            final float secondary = secondaryFraction();
            final float tertiary = tertiaryFraction();
            return steel >= steelMin - 1.0E-6 && steel <= steelMax + 1.0E-6
                && primary >= primaryMin - 1.0E-6 && primary <= primaryMax + 1.0E-6
                && secondary >= secondaryMin - 1.0E-6 && secondary <= secondaryMax + 1.0E-6
                && tertiary >= tertiaryMin - 1.0E-6 && tertiary <= tertiaryMax + 1.0E-6;
        }
    }
}
