package com.vaporeora.vaporeoramod.content.steelmaking;

public final class FragmentRegrowth
{
    public static final int IRON_PER_BATCH = 500;
    public static final int OUTPUT_PER_BATCH = 2;
    public static final int SLAG_METAL_MB_PER_BATCH = 250;
    public static final float MIN_CARBON = 1.60f;
    public static final float MAX_CARBON = 2.00f;
    public static final double MELTING_POINT = 1538.0;
    public static final double EUTECTIC_TEMPERATURE = 1147.0;

    private FragmentRegrowth() {}

    public static double ironRichLiquidus(double carbon)
    {
        return MELTING_POINT - 90.93 * carbon;
    }

    public static double solidus(double carbon)
    {
        return Math.max(EUTECTIC_TEMPERATURE, MELTING_POINT - 182.7 * carbon);
    }

    public static double minimumTemperature(double carbon) { return solidus(carbon) + 15; }
    public static double maximumTemperature(double carbon) { return ironRichLiquidus(carbon) - 15; }

    public static int batches(int ironMb, int seeds, int outputStackLimit)
    {
        return Math.min(ironMb / IRON_PER_BATCH, Math.min(seeds, outputStackLimit / OUTPUT_PER_BATCH));
    }

    public enum Status { IRON, SEED, OUTPUT, BUSY, LINING, CARBON, COLD, HOT, READY, CRUCIBLE }
}
