package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

final class PondWaterQuality
{
    enum Deficiency { NONE, PHOSPHORUS, POTASSIUM }

    double nitrogen = 30;
    double phosphorus = 10;
    double potassium = 10;
    double organic = 10;
    double turbidity;

    Deficiency deficiency(PondScan.Water water)
    {
        if (water != PondScan.Water.FRESH || nitrogen < 20) return Deficiency.NONE;
        final boolean lowP = isLow(Deficiency.PHOSPHORUS);
        final boolean lowK = isLow(Deficiency.POTASSIUM);
        if (lowP && lowK) return phosphorus <= potassium ? Deficiency.PHOSPHORUS : Deficiency.POTASSIUM;
        if (lowP) return Deficiency.PHOSPHORUS;
        return lowK ? Deficiency.POTASSIUM : Deficiency.NONE;
    }

    boolean canGrow(Deficiency deficiency)
    {
        return turbidity <= 50 && hasNutrients(deficiency);
    }

    private boolean hasNutrients(Deficiency deficiency)
    {
        return nitrogen >= Config.ALGAE_POND_CONSUME_N.get()
            && (deficiency != Deficiency.NONE || phosphorus >= Config.ALGAE_POND_CONSUME_P.get()
                && potassium >= Config.ALGAE_POND_CONSUME_K.get());
    }

    boolean hasBloomRisk()
    {
        return organic > 70 || turbidity > 50 || nitrogen > 50
            && (phosphorus < Config.ALGAE_POND_LOW_P.get() || potassium < Config.ALGAE_POND_LOW_K.get());
    }

    /** Daily bloom chance: population pressure peaks at K, bad water raises the floor. */
    double bloomChance(double population)
    {
        final double base = Config.ALGAE_POND_HARMFUL_CHANCE.get();
        final double pressure = base * population * population;
        return hasBloomRisk() ? Math.max(pressure, base) : pressure;
    }

    void settle(boolean crowded)
    {
        organic = limit(organic + (crowded ? 15 : -5));
        turbidity = limit(turbidity - 5);
    }

    void consume(Deficiency enrichedNutrient, double scale)
    {
        final double demand = limit(scale);
        nitrogen = limit(nitrogen - Config.ALGAE_POND_CONSUME_N.get() * demand);
        if (enrichedNutrient != Deficiency.PHOSPHORUS)
        {
            phosphorus = limit(phosphorus - Config.ALGAE_POND_CONSUME_P.get() * demand);
        }
        if (enrichedNutrient != Deficiency.POTASSIUM)
        {
            potassium = limit(potassium - Config.ALGAE_POND_CONSUME_K.get() * demand);
        }
    }

    boolean add(double n, double p, double k, boolean solid)
    {
        if (n <= 0 && p <= 0 && k <= 0) return false;
        final double totalN = nitrogen + n;
        final double totalP = phosphorus + p;
        final double totalK = potassium + k;
        final double overflow = Math.max(0, totalN - 100) + Math.max(0, totalP - 100) + Math.max(0, totalK - 100);
        nitrogen = limit(totalN);
        phosphorus = limit(totalP);
        potassium = limit(totalK);
        if (solid) organic = limit(organic + 2 + (n + p + k) * 0.1);
        turbidity = limit(turbidity + overflow);
        return true;
    }

    boolean isLow(Deficiency nutrient)
    {
        return switch (nutrient)
        {
            case PHOSPHORUS -> phosphorus < Config.ALGAE_POND_LOW_P.get();
            case POTASSIUM -> potassium < Config.ALGAE_POND_LOW_K.get();
            case NONE -> false;
        };
    }

    void absorb(Deficiency deficiency, double amount)
    {
        if (deficiency == Deficiency.PHOSPHORUS) phosphorus = limit(phosphorus - amount);
        if (deficiency == Deficiency.POTASSIUM) potassium = limit(potassium - amount);
    }

    static double limit(double value)
    {
        return Double.isFinite(value) ? Mth.clamp(value, 0, 100) : 0;
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putDouble("N", nitrogen);
        tag.putDouble("P", phosphorus);
        tag.putDouble("K", potassium);
        tag.putDouble("Organic", organic);
        tag.putDouble("Turbidity", turbidity);
        return tag;
    }

    static PondWaterQuality load(CompoundTag tag)
    {
        final PondWaterQuality water = new PondWaterQuality();
        if (tag.contains("N")) water.nitrogen = limit(tag.getDouble("N"));
        if (tag.contains("P")) water.phosphorus = limit(tag.getDouble("P"));
        if (tag.contains("K")) water.potassium = limit(tag.getDouble("K"));
        if (tag.contains("Organic")) water.organic = limit(tag.getDouble("Organic"));
        if (tag.contains("Turbidity")) water.turbidity = limit(tag.getDouble("Turbidity"));
        return water;
    }
}
