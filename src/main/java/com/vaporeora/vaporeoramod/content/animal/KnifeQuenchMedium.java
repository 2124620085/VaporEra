package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * A quenching medium: the fluid tag, the trait it produces, and how fast it
 * pulls heat out of a knife held against a barrel.
 *
 * <p>The cooling value is degrees Celsius per right-click while holding the
 * knife on a barrel. The client repeats a held right-click every four ticks,
 * so 120 per click is roughly 600 C/s. Water is fast, plant oil slower, animal
 * fat slowest. Add a new medium here, then add its fluid tag and the trait
 * language keys.</p>
 */
public record KnifeQuenchMedium(TagKey<Fluid> fluid, KnifeTrait trait, float coolingPerClick,
    ParticleOptions particle)
{
    public static final List<KnifeQuenchMedium> MEDIA = List.of(
        new KnifeQuenchMedium(ModTags.Fluids.QUENCHING_WATER, KnifeTrait.CUTTING, 120.0f, ParticleTypes.CLOUD),
        new KnifeQuenchMedium(ModTags.Fluids.QUENCHING_BRINE, KnifeTrait.CUTTING, 90.0f, ParticleTypes.CLOUD),
        new KnifeQuenchMedium(ModTags.Fluids.QUENCHING_OIL, KnifeTrait.SKINNING, 45.0f, ParticleTypes.LARGE_SMOKE),
        new KnifeQuenchMedium(ModTags.Fluids.QUENCHING_TALLOW, KnifeTrait.SKINNING, 30.0f, ParticleTypes.LARGE_SMOKE)
    );

    @Nullable
    public static KnifeQuenchMedium fromFluid(FluidState state)
    {
        for (KnifeQuenchMedium medium : MEDIA)
        {
            if (state.is(medium.fluid))
            {
                return medium;
            }
        }
        return null;
    }

    @Nullable
    public static KnifeQuenchMedium fromFluid(FluidStack stack)
    {
        if (stack.isEmpty())
        {
            return null;
        }
        for (KnifeQuenchMedium medium : MEDIA)
        {
            if (stack.getFluid().is(medium.fluid))
            {
                return medium;
            }
        }
        return null;
    }
}
