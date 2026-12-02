package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.util.data.Fertilizer;

/**
 * N/P/K values carried by each liquid fertilizer, per 1000 mB.
 *
 * The base values are the nutrient values of the solid source item. They are
 * multiplied by {@code liquidFertilizerFertilityMultiplier} (default 100), so
 * one bucket contains the nutrients of 100 source items.
 */
public final class LiquidFertilizerProfile
{
    public record Profile(float nitrogen, float phosphorus, float potassium) {}

    @Nullable
    public static Profile forFluid(@Nullable Fluid fluid)
    {
        final LiquidFertilizerKind kind = LiquidFertilizerKind.forFluid(fluid);
        if (kind == null)
        {
            return null;
        }
        final float multiplier = Config.LIQUID_FERTILIZER_FERTILITY_MULTIPLIER.get().floatValue();
        return new Profile(
            kind.nitrogen() * multiplier,
            kind.phosphorus() * multiplier,
            kind.potassium() * multiplier
        );
    }

    @Nullable
    public static Profile forStack(FluidStack stack)
    {
        if (stack.isEmpty())
        {
            return null;
        }
        return forFluid(stack.getFluid());
    }

    public static Fertilizer asFertilizer(Profile profile)
    {
        return new Fertilizer(Ingredient.EMPTY, profile.nitrogen(), profile.phosphorus(), profile.potassium());
    }

    private LiquidFertilizerProfile() {}
}
