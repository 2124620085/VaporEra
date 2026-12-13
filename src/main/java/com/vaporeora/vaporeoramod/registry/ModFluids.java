package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.agriculture.niter.SimpleFluid;
import com.vaporeora.vaporeoramod.content.charcoal.TarFluid;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class ModFluids
{
    public static final DeferredRegister<FluidType> FLUID_TYPES =
        DeferredRegister.create(NeoForgeRegistries.FLUID_TYPES, vaporeora.MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(Registries.FLUID, vaporeora.MODID);

    public static final DeferredHolder<FluidType, FluidType> TAR_TYPE = FLUID_TYPES.register(
        "tar",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.tar")
            .density(1500)
            .viscosity(4000)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(false)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, TarFluid.Source> TAR_SOURCE = FLUIDS.register(
        "tar",
        () -> new TarFluid.Source(properties())
    );

    public static final DeferredHolder<Fluid, TarFluid.Flowing> TAR_FLOWING = FLUIDS.register(
        "flowing_tar",
        () -> new TarFluid.Flowing(properties())
    );

    public static final DeferredHolder<FluidType, FluidType> URINE_TYPE = FLUID_TYPES.register(
        "urine",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.urine")
            .density(1000)
            .viscosity(1000)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(false)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> URINE_SOURCE = FLUIDS.register(
        "urine",
        () -> new SimpleFluid.Source(urineProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> URINE_FLOWING = FLUIDS.register(
        "flowing_urine",
        () -> new SimpleFluid.Flowing(urineProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> BLOOD_TYPE = FLUID_TYPES.register(
        "blood",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.blood")
            .density(1050)
            .viscosity(1500)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(false)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> BLOOD_SOURCE = FLUIDS.register(
        "blood",
        () -> new SimpleFluid.Source(bloodProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> BLOOD_FLOWING = FLUIDS.register(
        "flowing_blood",
        () -> new SimpleFluid.Flowing(bloodProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> REFINED_TALLOW_OIL_TYPE = FLUID_TYPES.register(
        "refined_tallow_oil",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.refined_tallow_oil")
            .density(900)
            .viscosity(1600)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(false)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> REFINED_TALLOW_OIL_SOURCE = FLUIDS.register(
        "refined_tallow_oil",
        () -> new SimpleFluid.Source(refinedTallowOilProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> REFINED_TALLOW_OIL_FLOWING = FLUIDS.register(
        "flowing_refined_tallow_oil",
        () -> new SimpleFluid.Flowing(refinedTallowOilProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> NITER_LIQUOR_TYPE = FLUID_TYPES.register(
        "niter_liquor",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.niter_liquor")
            .density(1100)
            .viscosity(1200)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(false)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> NITER_LIQUOR_SOURCE = FLUIDS.register(
        "niter_liquor",
        () -> new SimpleFluid.Source(niterLiquorProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> NITER_LIQUOR_FLOWING = FLUIDS.register(
        "flowing_niter_liquor",
        () -> new SimpleFluid.Flowing(niterLiquorProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> POTASSIUM_BRINE_TYPE = FLUID_TYPES.register(
        "potassium_brine",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.potassium_brine")
            .density(1120)
            .viscosity(1100)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(false)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> POTASSIUM_BRINE_SOURCE = FLUIDS.register(
        "potassium_brine",
        () -> new SimpleFluid.Source(potassiumBrineProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> POTASSIUM_BRINE_FLOWING = FLUIDS.register(
        "flowing_potassium_brine",
        () -> new SimpleFluid.Flowing(potassiumBrineProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> LIQUID_FERTILIZER_TYPE = FLUID_TYPES.register(
        "liquid_fertilizer",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.liquid_fertilizer")
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> LIQUID_FERTILIZER_SOURCE = FLUIDS.register(
        "liquid_fertilizer",
        () -> new SimpleFluid.Source(liquidFertilizerProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> LIQUID_FERTILIZER_FLOWING = FLUIDS.register(
        "flowing_liquid_fertilizer",
        () -> new SimpleFluid.Flowing(liquidFertilizerProperties())
    );

    // Specialized liquid fertilizers. Each one keeps the nutrient profile of
    // its solid source item, multiplied by the configured fertility multiplier.
    public static final DeferredHolder<FluidType, FluidType> FISH_FERTILIZER_TYPE = FLUID_TYPES.register(
        "fish_fertilizer",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.fish_fertilizer")
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> FISH_FERTILIZER_SOURCE = FLUIDS.register(
        "fish_fertilizer",
        () -> new SimpleFluid.Source(fishFertilizerProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> FISH_FERTILIZER_FLOWING = FLUIDS.register(
        "flowing_fish_fertilizer",
        () -> new SimpleFluid.Flowing(fishFertilizerProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> FEATHER_FERTILIZER_TYPE = FLUID_TYPES.register(
        "feather_fertilizer",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.feather_fertilizer")
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> FEATHER_FERTILIZER_SOURCE = FLUIDS.register(
        "feather_fertilizer",
        () -> new SimpleFluid.Source(featherFertilizerProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> FEATHER_FERTILIZER_FLOWING = FLUIDS.register(
        "flowing_feather_fertilizer",
        () -> new SimpleFluid.Flowing(featherFertilizerProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> POTASSIUM_FERTILIZER_TYPE = FLUID_TYPES.register(
        "potassium_fertilizer",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.potassium_fertilizer")
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> POTASSIUM_FERTILIZER_SOURCE = FLUIDS.register(
        "potassium_fertilizer",
        () -> new SimpleFluid.Source(potassiumFertilizerProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> POTASSIUM_FERTILIZER_FLOWING = FLUIDS.register(
        "flowing_potassium_fertilizer",
        () -> new SimpleFluid.Flowing(potassiumFertilizerProperties())
    );

    // Single-nutrient liquids. Creative-only for now; recipes come after the
    // chemistry line. The smart emitter picks them automatically by profile.
    public static final DeferredHolder<FluidType, FluidType> NITROGEN_SOLUTION_TYPE = FLUID_TYPES.register(
        "nitrogen_solution",
        () -> pureFertilizerType("nitrogen_solution")
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> NITROGEN_SOLUTION_SOURCE = FLUIDS.register(
        "nitrogen_solution",
        () -> new SimpleFluid.Source(nitrogenSolutionProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> NITROGEN_SOLUTION_FLOWING = FLUIDS.register(
        "flowing_nitrogen_solution",
        () -> new SimpleFluid.Flowing(nitrogenSolutionProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> PHOSPHORUS_SOLUTION_TYPE = FLUID_TYPES.register(
        "phosphorus_solution",
        () -> pureFertilizerType("phosphorus_solution")
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> PHOSPHORUS_SOLUTION_SOURCE = FLUIDS.register(
        "phosphorus_solution",
        () -> new SimpleFluid.Source(phosphorusSolutionProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> PHOSPHORUS_SOLUTION_FLOWING = FLUIDS.register(
        "flowing_phosphorus_solution",
        () -> new SimpleFluid.Flowing(phosphorusSolutionProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> POTASSIUM_SOLUTION_TYPE = FLUID_TYPES.register(
        "potassium_solution",
        () -> pureFertilizerType("potassium_solution")
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> POTASSIUM_SOLUTION_SOURCE = FLUIDS.register(
        "potassium_solution",
        () -> new SimpleFluid.Source(potassiumSolutionProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> POTASSIUM_SOLUTION_FLOWING = FLUIDS.register(
        "flowing_potassium_solution",
        () -> new SimpleFluid.Flowing(potassiumSolutionProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> IRON_ACETATE_SOLUTION_TYPE = FLUID_TYPES.register(
        "iron_acetate_solution",
        () -> pureFertilizerType("iron_acetate_solution")
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> IRON_ACETATE_SOLUTION_SOURCE = FLUIDS.register(
        "iron_acetate_solution",
        () -> new SimpleFluid.Source(ironAcetateSolutionProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> IRON_ACETATE_SOLUTION_FLOWING = FLUIDS.register(
        "flowing_iron_acetate_solution",
        () -> new SimpleFluid.Flowing(ironAcetateSolutionProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> ALGAE_LIQUOR_TYPE = FLUID_TYPES.register(
        "algae_liquor",
        () -> pureFertilizerType("algae_liquor")
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> ALGAE_LIQUOR_SOURCE = FLUIDS.register(
        "algae_liquor",
        () -> new SimpleFluid.Source(algaeLiquorProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> ALGAE_LIQUOR_FLOWING = FLUIDS.register(
        "flowing_algae_liquor",
        () -> new SimpleFluid.Flowing(algaeLiquorProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> MANURE_FERTILIZER_TYPE = FLUID_TYPES.register(
        "manure_fertilizer",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.manure_fertilizer")
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> MANURE_FERTILIZER_SOURCE = FLUIDS.register(
        "manure_fertilizer",
        () -> new SimpleFluid.Source(manureFertilizerProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> MANURE_FERTILIZER_FLOWING = FLUIDS.register(
        "flowing_manure_fertilizer",
        () -> new SimpleFluid.Flowing(manureFertilizerProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> MIXED_FERTILIZER_TYPE = FLUID_TYPES.register(
        "mixed_fertilizer",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.mixed_fertilizer")
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> MIXED_FERTILIZER_SOURCE = FLUIDS.register(
        "mixed_fertilizer",
        () -> new SimpleFluid.Source(mixedFertilizerProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> MIXED_FERTILIZER_FLOWING = FLUIDS.register(
        "flowing_mixed_fertilizer",
        () -> new SimpleFluid.Flowing(mixedFertilizerProperties())
    );

    // Cold water / ice water for the greenhouse cold tank.
    public static final DeferredHolder<FluidType, FluidType> COLD_WATER_TYPE = FLUID_TYPES.register(
        "cold_water",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.cold_water")
            .density(1000)
            .viscosity(1000)
            .temperature(280)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> COLD_WATER_SOURCE = FLUIDS.register(
        "cold_water",
        () -> new SimpleFluid.Source(coldWaterProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> COLD_WATER_FLOWING = FLUIDS.register(
        "flowing_cold_water",
        () -> new SimpleFluid.Flowing(coldWaterProperties())
    );

    public static final DeferredHolder<FluidType, FluidType> ICE_WATER_TYPE = FLUID_TYPES.register(
        "ice_water",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.ice_water")
            .density(1000)
            .viscosity(1000)
            .temperature(250)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f))
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Source> ICE_WATER_SOURCE = FLUIDS.register(
        "ice_water",
        () -> new SimpleFluid.Source(iceWaterProperties())
    );

    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> ICE_WATER_FLOWING = FLUIDS.register(
        "flowing_ice_water",
        () -> new SimpleFluid.Flowing(iceWaterProperties())
    );

    private static BaseFlowingFluid.Properties properties()
    {
        return new BaseFlowingFluid.Properties(TAR_TYPE, TAR_SOURCE, TAR_FLOWING)
            .block(ModBlocks.TAR)
            .bucket(ModItems.TAR_BUCKET);
    }

    private static BaseFlowingFluid.Properties urineProperties()
    {
        return new BaseFlowingFluid.Properties(URINE_TYPE, URINE_SOURCE, URINE_FLOWING)
            .block(ModBlocks.URINE)
            .bucket(ModItems.URINE_BUCKET);
    }

    private static BaseFlowingFluid.Properties bloodProperties()
    {
        return new BaseFlowingFluid.Properties(BLOOD_TYPE, BLOOD_SOURCE, BLOOD_FLOWING)
            .block(ModBlocks.BLOOD)
            .bucket(ModItems.BLOOD_BUCKET);
    }

    private static BaseFlowingFluid.Properties refinedTallowOilProperties()
    {
        return new BaseFlowingFluid.Properties(REFINED_TALLOW_OIL_TYPE, REFINED_TALLOW_OIL_SOURCE,
            REFINED_TALLOW_OIL_FLOWING)
            .block(ModBlocks.REFINED_TALLOW_OIL)
            .bucket(ModItems.REFINED_TALLOW_OIL_BUCKET);
    }

    private static BaseFlowingFluid.Properties niterLiquorProperties()
    {
        return new BaseFlowingFluid.Properties(NITER_LIQUOR_TYPE, NITER_LIQUOR_SOURCE, NITER_LIQUOR_FLOWING)
            .block(ModBlocks.NITER_LIQUOR)
            .bucket(ModItems.NITER_LIQUOR_BUCKET);
    }

    private static BaseFlowingFluid.Properties potassiumBrineProperties()
    {
        return new BaseFlowingFluid.Properties(POTASSIUM_BRINE_TYPE, POTASSIUM_BRINE_SOURCE, POTASSIUM_BRINE_FLOWING)
            .block(ModBlocks.POTASSIUM_BRINE)
            .bucket(ModItems.POTASSIUM_BRINE_BUCKET);
    }

    private static BaseFlowingFluid.Properties liquidFertilizerProperties()
    {
        return new BaseFlowingFluid.Properties(LIQUID_FERTILIZER_TYPE, LIQUID_FERTILIZER_SOURCE, LIQUID_FERTILIZER_FLOWING)
            .block(ModBlocks.LIQUID_FERTILIZER)
            .bucket(ModItems.LIQUID_FERTILIZER_BUCKET);
    }

    private static BaseFlowingFluid.Properties fishFertilizerProperties()
    {
        return new BaseFlowingFluid.Properties(FISH_FERTILIZER_TYPE, FISH_FERTILIZER_SOURCE, FISH_FERTILIZER_FLOWING)
            .block(ModBlocks.FISH_FERTILIZER)
            .bucket(ModItems.FISH_FERTILIZER_BUCKET);
    }

    private static BaseFlowingFluid.Properties featherFertilizerProperties()
    {
        return new BaseFlowingFluid.Properties(FEATHER_FERTILIZER_TYPE, FEATHER_FERTILIZER_SOURCE, FEATHER_FERTILIZER_FLOWING)
            .block(ModBlocks.FEATHER_FERTILIZER)
            .bucket(ModItems.FEATHER_FERTILIZER_BUCKET);
    }

    private static BaseFlowingFluid.Properties potassiumFertilizerProperties()
    {
        return new BaseFlowingFluid.Properties(POTASSIUM_FERTILIZER_TYPE, POTASSIUM_FERTILIZER_SOURCE, POTASSIUM_FERTILIZER_FLOWING)
            .block(ModBlocks.POTASSIUM_FERTILIZER)
            .bucket(ModItems.POTASSIUM_FERTILIZER_BUCKET);
    }

    private static BaseFlowingFluid.Properties manureFertilizerProperties()
    {
        return new BaseFlowingFluid.Properties(MANURE_FERTILIZER_TYPE, MANURE_FERTILIZER_SOURCE, MANURE_FERTILIZER_FLOWING)
            .block(ModBlocks.MANURE_FERTILIZER)
            .bucket(ModItems.MANURE_FERTILIZER_BUCKET);
    }

    private static BaseFlowingFluid.Properties mixedFertilizerProperties()
    {
        return new BaseFlowingFluid.Properties(MIXED_FERTILIZER_TYPE, MIXED_FERTILIZER_SOURCE, MIXED_FERTILIZER_FLOWING)
            .block(ModBlocks.MIXED_FERTILIZER)
            .bucket(ModItems.MIXED_FERTILIZER_BUCKET);
    }

    private static BaseFlowingFluid.Properties coldWaterProperties()
    {
        return new BaseFlowingFluid.Properties(COLD_WATER_TYPE, COLD_WATER_SOURCE, COLD_WATER_FLOWING)
            .block(ModBlocks.COLD_WATER)
            .bucket(ModItems.COLD_WATER_BUCKET);
    }

    private static BaseFlowingFluid.Properties iceWaterProperties()
    {
        return new BaseFlowingFluid.Properties(ICE_WATER_TYPE, ICE_WATER_SOURCE, ICE_WATER_FLOWING)
            .block(ModBlocks.ICE_WATER)
            .bucket(ModItems.ICE_WATER_BUCKET);
    }

    private static BaseFlowingFluid.Properties nitrogenSolutionProperties()
    {
        return new BaseFlowingFluid.Properties(NITROGEN_SOLUTION_TYPE, NITROGEN_SOLUTION_SOURCE, NITROGEN_SOLUTION_FLOWING)
            .block(ModBlocks.NITROGEN_SOLUTION)
            .bucket(ModItems.NITROGEN_SOLUTION_BUCKET);
    }

    private static BaseFlowingFluid.Properties phosphorusSolutionProperties()
    {
        return new BaseFlowingFluid.Properties(PHOSPHORUS_SOLUTION_TYPE, PHOSPHORUS_SOLUTION_SOURCE, PHOSPHORUS_SOLUTION_FLOWING)
            .block(ModBlocks.PHOSPHORUS_SOLUTION)
            .bucket(ModItems.PHOSPHORUS_SOLUTION_BUCKET);
    }

    private static BaseFlowingFluid.Properties potassiumSolutionProperties()
    {
        return new BaseFlowingFluid.Properties(POTASSIUM_SOLUTION_TYPE, POTASSIUM_SOLUTION_SOURCE, POTASSIUM_SOLUTION_FLOWING)
            .block(ModBlocks.POTASSIUM_SOLUTION)
            .bucket(ModItems.POTASSIUM_SOLUTION_BUCKET);
    }

    private static BaseFlowingFluid.Properties ironAcetateSolutionProperties()
    {
        return new BaseFlowingFluid.Properties(IRON_ACETATE_SOLUTION_TYPE, IRON_ACETATE_SOLUTION_SOURCE, IRON_ACETATE_SOLUTION_FLOWING)
            .block(ModBlocks.IRON_ACETATE_SOLUTION)
            .bucket(ModItems.IRON_ACETATE_SOLUTION_BUCKET);
    }

    private static BaseFlowingFluid.Properties algaeLiquorProperties()
    {
        return new BaseFlowingFluid.Properties(ALGAE_LIQUOR_TYPE, ALGAE_LIQUOR_SOURCE, ALGAE_LIQUOR_FLOWING)
            .block(ModBlocks.ALGAE_LIQUOR)
            .bucket(ModItems.ALGAE_LIQUOR_BUCKET);
    }

    private static FluidType pureFertilizerType(String id)
    {
        return new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora." + id)
            .density(1050)
            .viscosity(1400)
            .temperature(300)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
            .canConvertToSource(false)
            .canDrown(false)
            .canExtinguish(true)
            .canHydrate(false)
            .canPushEntity(false)
            .canSwim(false)
            .supportsBoating(false)
            .fallDistanceModifier(0f));
    }

    public static final DeferredHolder<FluidType, FluidType> MASTER_ALLOY_TYPE = FLUID_TYPES.register(
        "wootz_master_alloy", () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.vaporeora.wootz_master_alloy").density(7600).viscosity(6000).temperature(1813)));
    public static final DeferredHolder<Fluid, SimpleFluid.Source> MASTER_ALLOY_SOURCE = FLUIDS.register(
        "wootz_master_alloy", () -> new SimpleFluid.Source(masterAlloyProperties()));
    public static final DeferredHolder<Fluid, SimpleFluid.Flowing> MASTER_ALLOY_FLOWING = FLUIDS.register(
        "flowing_wootz_master_alloy", () -> new SimpleFluid.Flowing(masterAlloyProperties()));

    private static BaseFlowingFluid.Properties masterAlloyProperties() {
        return new BaseFlowingFluid.Properties(MASTER_ALLOY_TYPE, MASTER_ALLOY_SOURCE, MASTER_ALLOY_FLOWING);
    }

    private ModFluids() {}
}
