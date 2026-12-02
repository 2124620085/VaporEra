package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import java.util.Locale;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

/**
 * The four liquid fertilizer types, plus the nutrient profile of their solid
 * source item. The emitter stores this in a block state so the client can
 * spawn droplets in the matching liquid color.
 */
public enum LiquidFertilizerKind implements StringRepresentable
{
    COMPOST(0.25f, 0.15f, 0.25f),   // cured_compost
    FISH(0.25f, 0.30f, 0.10f),      // fish_compost
    FEATHER(0.35f, 0.10f, 0.15f),   // feather_compost
    MANURE(0.30f, 0.15f, 0.20f),    // manure_compost
    MIXED(0.25f, 0.20f, 0.20f),     // mixed_compost
    POTASSIUM(0.00f, 0.05f, 0.60f), // potash
    NITROGEN_SOLUTION(0.45f, 0.00f, 0.00f),
    PHOSPHORUS_SOLUTION(0.00f, 0.45f, 0.00f),
    POTASSIUM_SOLUTION(0.00f, 0.00f, 0.60f);

    private final float nitrogen;
    private final float phosphorus;
    private final float potassium;

    LiquidFertilizerKind(float nitrogen, float phosphorus, float potassium)
    {
        this.nitrogen = nitrogen;
        this.phosphorus = phosphorus;
        this.potassium = potassium;
    }

    public float nitrogen()
    {
        return nitrogen;
    }

    public float phosphorus()
    {
        return phosphorus;
    }

    public float potassium()
    {
        return potassium;
    }

    @Override
    public String getSerializedName()
    {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The source fluid, used by the client to pick the matching particle tint. */
    public Fluid particleFluid()
    {
        return switch (this)
        {
            case COMPOST -> ModFluids.LIQUID_FERTILIZER_SOURCE.get();
            case FISH -> ModFluids.FISH_FERTILIZER_SOURCE.get();
            case FEATHER -> ModFluids.FEATHER_FERTILIZER_SOURCE.get();
            case MANURE -> ModFluids.MANURE_FERTILIZER_SOURCE.get();
            case MIXED -> ModFluids.MIXED_FERTILIZER_SOURCE.get();
            case POTASSIUM -> ModFluids.POTASSIUM_FERTILIZER_SOURCE.get();
            case NITROGEN_SOLUTION -> ModFluids.NITROGEN_SOLUTION_SOURCE.get();
            case PHOSPHORUS_SOLUTION -> ModFluids.PHOSPHORUS_SOLUTION_SOURCE.get();
            case POTASSIUM_SOLUTION -> ModFluids.POTASSIUM_SOLUTION_SOURCE.get();
        };
    }

    @Nullable
    public static LiquidFertilizerKind forFluid(@Nullable Fluid fluid)
    {
        if (fluid == null)
        {
            return null;
        }
        final FluidType type = fluid.getFluidType();
        if (type == ModFluids.LIQUID_FERTILIZER_TYPE.get())
        {
            return COMPOST;
        }
        if (type == ModFluids.FISH_FERTILIZER_TYPE.get())
        {
            return FISH;
        }
        if (type == ModFluids.FEATHER_FERTILIZER_TYPE.get())
        {
            return FEATHER;
        }
        if (type == ModFluids.MANURE_FERTILIZER_TYPE.get())
        {
            return MANURE;
        }
        if (type == ModFluids.MIXED_FERTILIZER_TYPE.get())
        {
            return MIXED;
        }
        if (type == ModFluids.POTASSIUM_FERTILIZER_TYPE.get())
        {
            return POTASSIUM;
        }
        if (type == ModFluids.NITROGEN_SOLUTION_TYPE.get())
        {
            return NITROGEN_SOLUTION;
        }
        if (type == ModFluids.PHOSPHORUS_SOLUTION_TYPE.get())
        {
            return PHOSPHORUS_SOLUTION;
        }
        if (type == ModFluids.POTASSIUM_SOLUTION_TYPE.get())
        {
            return POTASSIUM_SOLUTION;
        }
        return null;
    }
}
