package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.food.FoodTraits;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * VaporEra food traits. Trait decay modifiers are multipliers: values below 1
 * extend shelf life. Preservation traits are mutually exclusive with their
 * Firmalife counterparts: the machine removes the normal trait before applying
 * the VaporEra one, so they never stack.
 */
public final class ModFoodTraits
{
    public static final DeferredRegister<FoodTrait> TRAITS =
        DeferredRegister.create(FoodTraits.KEY, vaporeora.MODID);

    public static final DeferredHolder<FoodTrait, FoodTrait> PREMIUM_SMOKED = TRAITS.register(
        "premium_smoked",
        () -> new FoodTrait(() -> 0.6, "vaporeora.tooltip.food_trait.premium_smoked")
    );

    /** Hot-air kiln drying: stronger than Firmalife's 0.5 dried trait. */
    public static final DeferredHolder<FoodTrait, FoodTrait> DRIED = TRAITS.register(
        "dried",
        () -> new FoodTrait(() -> 0.4, "vaporeora.tooltip.food_trait.dried")
    );

    /** Negative trait applied when food dries without a protective textile. */
    public static final DeferredHolder<FoodTrait, FoodTrait> SMOKE_TAINTED = TRAITS.register(
        "smoke_tainted",
        () -> new FoodTrait(() -> 2.0, "vaporeora.tooltip.food_trait.smoke_tainted")
    );

    /**
     * Hidden trait applied to food while it sits inside a carcass. It speeds up
     * TFC's normal food decay so a corpse spoils in days rather than weeks.
     * Extraction removes it again, preserving the current decay fraction.
     */
    public static final DeferredHolder<FoodTrait, FoodTrait> CARCASS_AGING = TRAITS.register(
        "carcass_aging",
        () -> new FoodTrait(() -> Config.CARCASS_AGING_DECAY_MODIFIER.get(), null)
    );

    /**
     * Dried first, then pickled. Replaces the separate dried (0.4) and pickled
     * (0.5) traits with their combined effect, so it never stacks with them.
     */
    public static final DeferredHolder<FoodTrait, FoodTrait> DEHYDRATED_PICKLED = TRAITS.register(
        "dehydrated_pickled",
        () -> new FoodTrait(() -> 0.2, "vaporeora.tooltip.food_trait.dehydrated_pickled")
    );

    // ---- Canning traits (2026-11-13 design) ----

    /** Required classification traits. They do not change decay on their own. */
    public static final DeferredHolder<FoodTrait, FoodTrait> LOW_ACID = TRAITS.register(
        "low_acid",
        () -> new FoodTrait(() -> 1.0, "vaporeora.tooltip.food_trait.low_acid")
    );

    public static final DeferredHolder<FoodTrait, FoodTrait> NEUTRAL_ACID = TRAITS.register(
        "neutral_acid",
        () -> new FoodTrait(() -> 1.0, "vaporeora.tooltip.food_trait.neutral_acid")
    );

    public static final DeferredHolder<FoodTrait, FoodTrait> HIGH_ACID = TRAITS.register(
        "high_acid",
        () -> new FoodTrait(() -> 1.0, "vaporeora.tooltip.food_trait.high_acid")
    );

    /** Fruit-only bonus; not required for a permanent can. */
    public static final DeferredHolder<FoodTrait, FoodTrait> SUGARED = TRAITS.register(
        "sugared",
        () -> new FoodTrait(() -> 0.6, "vaporeora.tooltip.food_trait.sugared")
    );

    /** Core process traits. HIGH needs only STERILIZED; NEUTRAL/LOW need both. */
    public static final DeferredHolder<FoodTrait, FoodTrait> STERILIZED = TRAITS.register(
        "sterilized",
        () -> new FoodTrait(() -> 0.5, "vaporeora.tooltip.food_trait.sterilized")
    );

    public static final DeferredHolder<FoodTrait, FoodTrait> VACUUM_SEALED = TRAITS.register(
        "vacuum_sealed",
        () -> new FoodTrait(() -> 0.5, "vaporeora.tooltip.food_trait.vacuum_sealed")
    );

    /** Negative can traits; the FoodTrait tooltip turns red (modifier > 1). */
    public static final DeferredHolder<FoodTrait, FoodTrait> BOTULISM = TRAITS.register(
        "botulism",
        () -> new FoodTrait(() -> 2.0, "vaporeora.tooltip.food_trait.botulism")
    );

    public static final DeferredHolder<FoodTrait, FoodTrait> BULGING = TRAITS.register(
        "bulging",
        () -> new FoodTrait(() -> 2.0, "vaporeora.tooltip.food_trait.bulging")
    );

    /** 果脯: an independent fruit preserve trait, stronger than sun drying. */
    public static final DeferredHolder<FoodTrait, FoodTrait> CANDIED = TRAITS.register(
        "candied",
        () -> new FoodTrait(() -> 0.3, "vaporeora.tooltip.food_trait.candied")
    );

    /**
     * Ice cellar preservation tiers, ordered from weakest to strongest.
     * Multipliers are lifetime multipliers; the stored trait value is the
     * reciprocal decay modifier.
     */
    public static final java.util.List<DeferredHolder<FoodTrait, FoodTrait>> ICE_CELLAR_TRAITS =
        java.util.List.of(
            registerIceCellar("ice_cellar_2_5x", 2.5),
            registerIceCellar("ice_cellar_3x", 3.0),
            registerIceCellar("ice_cellar_3_5x", 3.5),
            registerIceCellar("ice_cellar_4x", 4.0),
            registerIceCellar("ice_cellar_4_5x", 4.5),
            registerIceCellar("ice_cellar_5x", 5.0),
            registerIceCellar("ice_cellar_5_5x", 5.5),
            registerIceCellar("ice_cellar_6x", 6.0),
            registerIceCellar("ice_cellar_6_5x", 6.5),
            registerIceCellar("ice_cellar_7x", 7.0),
            registerIceCellar("ice_cellar_7_5x", 7.5),
            registerIceCellar("ice_cellar_8x", 8.0)
        );

    public static final java.util.Set<DeferredHolder<FoodTrait, FoodTrait>> ICE_CELLAR_TRAIT_SET =
        java.util.Set.copyOf(ICE_CELLAR_TRAITS);

    /**
     * Ordinary containers (chests, barrels, vessels, ...) only receive 75% of
     * the ice cellar multiplier. The list is fixed at 75% of each full tier:
     * 8x -> 6x, 7.5x -> 5.625x, 2.5x -> 1.875x, etc.
     */
    public static final java.util.List<DeferredHolder<FoodTrait, FoodTrait>> ICE_CELLAR_CONTAINER_TRAITS =
        java.util.List.of(
            registerIceCellarContainer("ice_cellar_container_1_875x", 1.875),
            registerIceCellarContainer("ice_cellar_container_2_25x", 2.25),
            registerIceCellarContainer("ice_cellar_container_2_625x", 2.625),
            registerIceCellarContainer("ice_cellar_container_3x", 3.0),
            registerIceCellarContainer("ice_cellar_container_3_375x", 3.375),
            registerIceCellarContainer("ice_cellar_container_3_75x", 3.75),
            registerIceCellarContainer("ice_cellar_container_4_125x", 4.125),
            registerIceCellarContainer("ice_cellar_container_4_5x", 4.5),
            registerIceCellarContainer("ice_cellar_container_4_875x", 4.875),
            registerIceCellarContainer("ice_cellar_container_5_25x", 5.25),
            registerIceCellarContainer("ice_cellar_container_5_625x", 5.625),
            registerIceCellarContainer("ice_cellar_container_6x", 6.0)
        );

    public static final java.util.Set<DeferredHolder<FoodTrait, FoodTrait>> ICE_CELLAR_CONTAINER_TRAIT_SET =
        java.util.Set.copyOf(ICE_CELLAR_CONTAINER_TRAITS);

    private static DeferredHolder<FoodTrait, FoodTrait> registerIceCellar(String name, double lifetimeMultiplier)
    {
        return TRAITS.register(
            name,
            () -> new FoodTrait(() -> 1.0 / lifetimeMultiplier, "vaporeora.tooltip.food_trait." + name)
        );
    }

    private static DeferredHolder<FoodTrait, FoodTrait> registerIceCellarContainer(String name, double lifetimeMultiplier)
    {
        return TRAITS.register(
            name,
            () -> new FoodTrait(() -> 1.0 / lifetimeMultiplier, "vaporeora.tooltip.food_trait." + name)
        );
    }

    /**
     * @param fullTierMultiplier the multiplier of the full ice cellar tier
     *                           (2.5x ... 8x)
     * @return the strongest container tier whose multiplier does not exceed
     *         75% of the full tier.
     */
    public static DeferredHolder<FoodTrait, FoodTrait> iceCellarContainerTraitFor(double fullTierMultiplier)
    {
        final double target = fullTierMultiplier * 0.75;
        DeferredHolder<FoodTrait, FoodTrait> best = ICE_CELLAR_CONTAINER_TRAITS.get(0);
        for (DeferredHolder<FoodTrait, FoodTrait> trait : ICE_CELLAR_CONTAINER_TRAITS)
        {
            if (iceCellarMultiplier(trait) <= target + 1.0e-6)
            {
                best = trait;
            }
        }
        return best;
    }

    /**
     * @return the strongest tier whose multiplier does not exceed {@code multiplier}.
     *         Falls back to the weakest tier.
     */
    public static DeferredHolder<FoodTrait, FoodTrait> iceCellarTraitFor(double multiplier)
    {
        DeferredHolder<FoodTrait, FoodTrait> best = ICE_CELLAR_TRAITS.get(0);
        for (DeferredHolder<FoodTrait, FoodTrait> trait : ICE_CELLAR_TRAITS)
        {
            if (iceCellarMultiplier(trait) <= multiplier + 1.0e-6)
            {
                best = trait;
            }
        }
        return best;
    }

    public static double iceCellarMultiplier(DeferredHolder<FoodTrait, FoodTrait> trait)
    {
        final double decay = trait.value().getDecayModifier();
        return decay <= 0.0 ? Double.POSITIVE_INFINITY : 1.0 / decay;
    }

    private ModFoodTraits() {}
}
