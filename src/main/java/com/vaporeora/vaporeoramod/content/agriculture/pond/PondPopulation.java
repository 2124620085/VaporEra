package com.vaporeora.vaporeoramod.content.agriculture.pond;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

/**
 * Virtual algae population for a pond. One inoculation keeps producing for the
 * rest of the pond's life; the values here only describe how much biomass is
 * alive, never how many blocks are standing.
 */
final class PondPopulation
{
    enum Strain { NORMAL, RICH_P, RICH_K }

    static final int PERIOD = 24_000;
    static final int LIQUOR_PER_THINNING = 3_000;
    private static final int TINT_STEPS = 8;

    /** Population as a fraction of the carrying capacity K, 0..1. */
    double value;
    /** Effective growing ticks since the last inoculation. */
    int ageTicks;
    /** Remaining ticks before the pond accepts a new inoculation after ash. */
    int replacementTicks;
    /** A bloom collapsed the population; wood ash is required before reseeding. */
    boolean needsAsh;
    Strain strain = Strain.NORMAL;
    private int liquorCollected;

    boolean drawLiquor(int amount)
    {
        liquorCollected += amount;
        if (liquorCollected < LIQUOR_PER_THINNING) return false;
        liquorCollected -= LIQUOR_PER_THINNING;
        value *= 0.8;
        return true;
    }

    int liquorCollected()
    {
        return liquorCollected;
    }

    boolean active()
    {
        return value > 0 && !needsAsh;
    }

    void seed(double inoculum)
    {
        value = Mth.clamp(inoculum, 0.01, 0.5);
        ageTicks = 0;
        replacementTicks = 0;
        needsAsh = false;
        strain = Strain.NORMAL;
    }

    void stop()
    {
        clearGrowth();
        replacementTicks = 0;
        needsAsh = false;
    }

    void clearGrowth()
    {
        value = 0;
        ageTicks = 0;
        strain = Strain.NORMAL;
        liquorCollected = 0;
    }

    void clearByAsh(int ticks)
    {
        stop();
        replacementTicks = Math.max(0, ticks);
    }

    void collapse()
    {
        clearGrowth();
        needsAsh = true;
    }

    void advanceReplacement(int elapsed)
    {
        if (replacementTicks > 0) replacementTicks = Math.max(0, replacementTicks - elapsed);
    }

    /**
     * Exact logistic step: the population follows
     * {@code p(t) = 1 / (1 + ((1 - p0) / p0) * e^(-r t))}.
     */
    void grow(int elapsed, double ratePerDay)
    {
        if (!active() || elapsed <= 0) return;
        ageTicks += elapsed;
        if (value >= 1) return;
        final double days = elapsed / (double) PERIOD;
        final double ratio = (1.0 - value) / value;
        value = Mth.clamp(1.0 / (1.0 + ratio * Math.exp(-ratePerDay * days)), 0, 1);
    }

    /** Mat output peaks at K/2. */
    double matFactor()
    {
        return 4.0 * value * (1.0 - value);
    }

    /** Sediment output peaks at K. */
    double mudFactor()
    {
        return value;
    }

    /** Nutrient demand and bloom pressure peak at K. */
    double pressure()
    {
        return value;
    }

    /** 0..8 quantised tint strength, so the server rarely re-sends water colour. */
    int tintStep()
    {
        return Mth.clamp((int) Math.ceil(value * TINT_STEPS), 0, TINT_STEPS);
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putDouble("Value", value);
        tag.putInt("Age", ageTicks);
        tag.putInt("Replacement", replacementTicks);
        tag.putBoolean("NeedsAsh", needsAsh);
        tag.putString("Strain", strain.name());
        tag.putInt("LiquorCollected", liquorCollected);
        return tag;
    }

    void load(CompoundTag tag)
    {
        if (tag == null || tag.isEmpty())
        {
            return;
        }
        value = Mth.clamp(tag.getDouble("Value"), 0, 1);
        ageTicks = Math.max(0, tag.getInt("Age"));
        replacementTicks = Math.max(0, tag.getInt("Replacement"));
        needsAsh = tag.getBoolean("NeedsAsh");
        liquorCollected = 0;
        if (active())
        {
            liquorCollected = tag.contains("LiquorCollected")
                ? Mth.clamp(tag.getInt("LiquorCollected"), 0, LIQUOR_PER_THINNING - 1)
                : Mth.clamp(tag.getInt("LiquorDraws"), 0, 2) * 1_000;
            strain = switch (tag.getString("Strain"))
            {
                case "RICH_P" -> Strain.RICH_P;
                case "RICH_K" -> Strain.RICH_K;
                default -> Strain.NORMAL;
            };
        }
    }
}
