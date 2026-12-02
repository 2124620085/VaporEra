package com.vaporeora.vaporeoramod.content.food.canning;

import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.component.TFCComponents;
import net.dries007.tfc.common.component.fluid.FluidComponent;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.FoodComponent;
import net.dries007.tfc.common.component.food.FoodData;
import net.dries007.tfc.common.component.food.FoodDefinition;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.dries007.tfc.common.component.food.FoodTraits;
import net.dries007.tfc.common.component.food.IFood;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Shared canning logic. P0 only needs filling and opening; the retort in P2
 * reuses {@link CanContents#withProcess} and the trait helpers here.
 */
public final class CanningHelper
{
    /** Sealed but unsterilized cans keep the food's remaining life × this. */
    public static final double SEALED_MULTIPLIER = 1.5d;

    public static boolean isCannable(ItemStack stack)
    {
        if (stack.isEmpty() || !FoodCapability.has(stack) || FoodCapability.isRotten(stack))
        {
            return false;
        }
        final CanCategory category = categoryOf(stack);
        if (category == null)
        {
            return false;
        }
        // Fruit cans start from the vinegar + sugar pot preserve. Packing
        // liquid is a medium, not a substitute for the prerequisite.
        if (category == CanCategory.FRUIT && !FoodCapability.hasTrait(stack, ModFoodTraits.SUGARED))
        {
            return false;
        }
        // Meat and vegetables must be salted first. Brine does not bypass this.
        if ((category == CanCategory.MEAT || category == CanCategory.VEGETABLE)
            && !FoodCapability.hasTrait(stack, FoodTraits.SALTED))
        {
            return false;
        }
        if (stack.is(ModTags.Items.TFC_FOODS_JARS)
            || stack.is(ModTags.Items.TFC_FOODS_PRESERVES)
            || stack.is(ModTags.Items.TFC_FOODS_SEALED_PRESERVES)
            || stack.is(ModTags.Items.FOODS_SOUP)
            || stack.is(ModTags.Items.FOODS_SALAD)
            || stack.is(ModTags.Items.FOODS_SANDWICHES)
            || stack.is(ModTags.Items.FOODS_DOUGH))
        {
            return false;
        }
        // Already processed or failed cans cannot be re-canned.
        return !FoodCapability.hasTrait(stack, FoodTraits.CANNED)
            && !FoodCapability.hasTrait(stack, ModFoodTraits.STERILIZED)
            && !FoodCapability.hasTrait(stack, ModFoodTraits.VACUUM_SEALED)
            && !FoodCapability.hasTrait(stack, ModFoodTraits.BOTULISM)
            && !FoodCapability.hasTrait(stack, ModFoodTraits.BULGING);
    }

    @Nullable
    public static CanCategory categoryOf(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return null;
        }
        if (stack.is(ModTags.Items.FOODS_FRUIT))
        {
            return CanCategory.FRUIT;
        }
        if (stack.is(ModTags.Items.FOODS_DAIRY))
        {
            return CanCategory.DAIRY;
        }
        if (stack.is(ModTags.Items.FOODS_COOKED_MEAT)
            || stack.is(ModTags.Items.FOODS_COOKED_FISH)
            || stack.is(ModTags.Items.FOODS_MEAT)
            || stack.is(ModTags.Items.FOODS_FISH))
        {
            return CanCategory.MEAT;
        }
        if (stack.is(ModTags.Items.FOODS_VEGETABLE))
        {
            return CanCategory.VEGETABLE;
        }
        if (stack.is(ModTags.Items.FOODS_BREAD))
        {
            return CanCategory.BREAD;
        }
        return null;
    }

    public static AcidClass acidOf(ItemStack stack, CanCategory category)
    {
        if (stack.is(ModTags.Items.CAN_HIGH_ACID)
            || FoodCapability.hasTrait(stack, FoodTraits.PICKLED)
            || FoodCapability.hasTrait(stack, FoodTraits.PRESERVED_IN_VINEGAR))
        {
            return AcidClass.HIGH;
        }
        if (stack.is(ModTags.Items.CAN_LOW_ACID))
        {
            return AcidClass.LOW;
        }
        if (stack.is(ModTags.Items.CAN_NEUTRAL))
        {
            return AcidClass.NEUTRAL;
        }
        return switch (category)
        {
            case FRUIT -> AcidClass.HIGH;
            case VEGETABLE, BREAD -> AcidClass.NEUTRAL;
            case MEAT, DAIRY -> AcidClass.LOW;
        };
    }

    public static boolean isPreDried(ItemStack stack)
    {
        // The flag means "prepared for the boiling water bath": sun/kiln dried,
        // or the new vinegar + sugar fruit preserve / candied fruit.
        return FoodCapability.hasTrait(stack, FLFoodTraits.DRIED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.DRIED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.SUGARED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.CANDIED);
    }

    public static boolean isSugared(ItemStack stack)
    {
        return FoodCapability.hasTrait(stack, ModFoodTraits.SUGARED);
    }

    /** Meat / vegetable / fruit cans must be wet-packed; bread and dairy may be dry. */
    public static boolean hasRequiredPackingLiquid(ItemStack stack, PackingLiquid liquid)
    {
        final CanCategory category = categoryOf(stack);
        return category == null || !category.requiresPackingLiquid() || liquid != PackingLiquid.NONE;
    }

    /**
     * Reads the pre-filled liquid from an empty can. Returns {@link PackingLiquid#NONE}
     * for an empty can, and null for an unsupported fluid (the recipe must reject it).
     */
    @Nullable
    public static PackingLiquid packingLiquidOf(ItemStack canStack)
    {
        if (canStack.isEmpty() || !canStack.is(ModItems.EMPTY_CAN.get()))
        {
            return PackingLiquid.NONE;
        }
        final FluidComponent component = canStack.get(TFCComponents.FLUID);
        if (component == null || component.content().isEmpty())
        {
            return PackingLiquid.NONE;
        }
        return PackingLiquid.fromFluidId(BuiltInRegistries.FLUID.getKey(component.content().getFluid()));
    }

    public static Item itemFor(CanCategory category)
    {
        return switch (category)
        {
            case DAIRY -> ModItems.DAIRY_CAN.get();
            case MEAT -> ModItems.MEAT_CAN.get();
            case VEGETABLE -> ModItems.VEGETABLE_CAN.get();
            case BREAD -> ModItems.BREAD_CAN.get();
            case FRUIT -> ModItems.FRUIT_CAN.get();
        };
    }

    public static ItemStack emptyCanFor(CanMetal metal)
    {
        // P3 adds galvanized empty cans. Until then every can returns tin.
        return new ItemStack(ModItems.EMPTY_CAN.get());
    }

    /**
     * Builds a freshly filled, sealed but unsterilized can. The mirrored
     * TFCComponents.FOOD on the can exists only for tooltips; the can has no
     * food definition and therefore cannot be eaten.
     */
    public static ItemStack createFilledCan(ItemStack foodStack, int count, CanCategory category,
                                            PackingLiquid liquid, AcidClass acid,
                                            boolean preDried, boolean sugared)
    {
        if (!isCannable(foodStack) || !hasRequiredPackingLiquid(foodStack, liquid))
        {
            return ItemStack.EMPTY;
        }
        count = Math.max(1, Math.min(7, count));

        final IFood sourceFood = FoodCapability.get(foodStack);
        if (sourceFood == null)
        {
            return ItemStack.EMPTY;
        }

        // A can holds 1-7 identical foods. The rounded cannedAt and the
        // deterministic stored-food date keep otherwise identical cans
        // stackable.
        final long now = FoodCapability.getRoundedCreationDate();
        final long sourceLifetime = FoodCapability.getLifeTime(sourceFood.getDecayDateModifier());
        final long sourceRemaining = sourceFood.getRottenDate() - now;
        if (sourceLifetime <= 0L || sourceRemaining <= 0L)
        {
            return ItemStack.EMPTY;
        }
        final float freshness = Math.min(1f, (float) sourceRemaining / (float) sourceLifetime);

        // Vinegar overrides the food's acid class; brine / sugar water add
        // their own trait at the packing step, but do not replace the
        // salt / sugar prerequisite.
        final AcidClass effectiveAcid = liquid.acidOverride() != null ? liquid.acidOverride() : acid;
        final boolean effectiveSugared = sugared;
        final boolean effectivePreDried = preDried;

        final ItemStack stored = foodStack.copy();
        stored.setCount(count);
        stripPreservationTraits(stored, category);
        FoodCapability.applyTrait(stored, acidTrait(effectiveAcid));
        applyPackingLiquidTrait(stored, liquid);

        final IFood cleanedFood = FoodCapability.get(stored);
        if (cleanedFood == null)
        {
            return ItemStack.EMPTY;
        }
        // Preserve the source's remaining freshness under the cleaned traits,
        // using only the rounded window so repeat crafts are identical.
        final long cleanedLifetime = FoodCapability.getLifeTime(cleanedFood.getDecayDateModifier());
        final long cleanedCreation = now - (long) ((1f - freshness) * cleanedLifetime);
        FoodCapability.setCreationDate(stored, cleanedCreation);

        final ItemStack can = new ItemStack(itemFor(category));
        // Use the shared FoodDefinition FoodData instance when possible.
        // FoodData contains a float[] array, so two separately created but
        // numerically equal FoodData objects are NOT equal; sharing the
        // definition instance is what lets identical cans stack.
        final FoodDefinition definition = FoodCapability.getDefinition(foodStack);
        final FoodData canFoodData = definition != null ? definition.food() : sourceFood.getData();
        can.set(TFCComponents.FOOD, new FoodComponent(FoodDefinition.DEFAULT));
        FoodCapability.setFoodForDynamicItemOnCreate(can, canFoodData);
        FoodCapability.updateFoodFromPrevious(foodStack, can);
        stripPreservationTraits(can, category);
        FoodCapability.applyTrait(can, acidTrait(effectiveAcid));
        applyPackingLiquidTrait(can, liquid);
        if (effectiveSugared)
        {
            FoodCapability.applyTrait(can, ModFoodTraits.SUGARED);
        }
        // Hide TFC's own expiry; CanContents owns the safe window.
        FoodCapability.setInvisibleNonDecaying(can);

        final CanContents data = new CanContents(stored, effectiveAcid, liquid, effectivePreDried,
            false, false, effectiveSugared, false, now, Spoilage.NONE, CanMetal.TIN);
        can.set(ModDataComponents.CAN_CONTENTS.get(), data);
        return can;
    }

    /** Server-side opening. Gives back the food (or rotten food) plus an empty can. */
    public static void openCan(Level level, Player player, ItemStack canStack, CanContents data)
    {
        final long now = Calendars.get().getTicks();
        final Spoilage spoilage = data.spoilageAt(now);

        final ItemStack contents = data.food().copy();
        // Keep the 1-7 contents count; it was frozen inside the can.
        // The stored stack may look rotten by its old creation date.
        // by its old creation date. Reset it before applying traits.
        FoodCapability.setCreatedNow(contents);
        applyProcessTraits(contents, data);

        if (spoilage != Spoilage.NONE)
        {
            final Holder<FoodTrait> trait = spoilageTrait(spoilage);
            if (trait != null)
            {
                FoodCapability.applyTrait(contents, trait);
            }
            FoodCapability.setRotten(contents);
        }
        // A full-score can is permanent only while sealed. Once opened, the
        // contents are fresh normal food and decay again; the sterilized /
        // sugared traits still apply, but the never-decay flag does not.
        else if (!data.permanent())
        {
            final long total = Math.max(1L, data.safeUntil() - data.cannedAt());
            final long left = Math.max(0L, data.safeUntil() - now);
            final float fraction = Math.min(1f, (float) left / (float) total);
            final IFood openedFood = FoodCapability.get(contents);
            if (openedFood != null)
            {
                final long lifetime = FoodCapability.getLifeTime(openedFood.getDecayDateModifier());
                final long creation = now - (long) ((1f - fraction) * lifetime);
                FoodCapability.setCreationDate(contents, creation);
            }
            if (fraction <= 0f)
            {
                FoodCapability.setRotten(contents);
            }
        }

        give(player, contents);
        give(player, emptyCanFor(data.metal()));

        if (!player.getAbilities().instabuild)
        {
            canStack.shrink(1);
        }
        level.playSound(null, player.blockPosition(), SoundEvents.ARMOR_EQUIP_IRON.value(),
            SoundSource.PLAYERS, 0.8f, 1.15f);
    }

    /**
     * Applies the food-level traits that survive opening. Acid classification,
     * sterilization and vacuum are sealed-can state, not food properties, so
     * they are removed from the opened contents.
     */
    public static void applyProcessTraits(ItemStack stack, CanContents data)
    {
        FoodCapability.removeTrait(stack, ModFoodTraits.LOW_ACID);
        FoodCapability.removeTrait(stack, ModFoodTraits.NEUTRAL_ACID);
        FoodCapability.removeTrait(stack, ModFoodTraits.HIGH_ACID);
        FoodCapability.removeTrait(stack, ModFoodTraits.STERILIZED);
        FoodCapability.removeTrait(stack, ModFoodTraits.VACUUM_SEALED);
        applyPackingLiquidTrait(stack, data.liquid());
        if (data.sugared())
        {
            FoodCapability.applyTrait(stack, ModFoodTraits.SUGARED);
        }
    }

    public static void applyPackingLiquidTrait(ItemStack stack, PackingLiquid liquid)
    {
        final Holder<FoodTrait> trait = liquid.trait();
        if (trait != null)
        {
            FoodCapability.applyTrait(stack, trait);
        }
    }

    @Nullable
    public static Holder<FoodTrait> spoilageTrait(Spoilage spoilage)
    {
        return switch (spoilage)
        {
            case NONE -> null;
            case BOTULISM -> ModFoodTraits.BOTULISM;
            case BULGING -> ModFoodTraits.BULGING;
        };
    }

    public static Holder<FoodTrait> acidTrait(AcidClass acid)
    {
        return switch (acid)
        {
            case LOW -> ModFoodTraits.LOW_ACID;
            case NEUTRAL -> ModFoodTraits.NEUTRAL_ACID;
            case HIGH -> ModFoodTraits.HIGH_ACID;
        };
    }

    /**
     * Removes preservation traits that would stack with the can process.
     * The fruit's drying trait is the one exception: it is the boiling-water
     * prerequisite and stays on the fruit.
     */
    public static void stripPreservationTraits(ItemStack stack, CanCategory category)
    {
        stripCommonPreservationTraits(stack);
        if (!category.isFruit())
        {
            FoodCapability.removeTrait(stack, FLFoodTraits.DRIED);
            FoodCapability.removeTrait(stack, ModFoodTraits.DRIED);
        }
    }

    /** Removes every preservation trait, including fruit drying; used by the 果脯 chain. */
    public static void stripAllPreservationTraits(ItemStack stack)
    {
        stripCommonPreservationTraits(stack);
        FoodCapability.removeTrait(stack, FLFoodTraits.DRIED);
        FoodCapability.removeTrait(stack, ModFoodTraits.DRIED);
    }

    /** Turns a vinegar + sugar preserved fruit into a 果脯. */
    public static ItemStack createCandiedFruit(ItemStack input)
    {
        final ItemStack output = input.copy();
        stripAllPreservationTraits(output);
        // 果脯 is an independent trait: the preserve's sugar and acid
        // classification are consumed by the drying step.
        FoodCapability.removeTrait(output, ModFoodTraits.SUGARED);
        FoodCapability.removeTrait(output, ModFoodTraits.LOW_ACID);
        FoodCapability.removeTrait(output, ModFoodTraits.NEUTRAL_ACID);
        FoodCapability.removeTrait(output, ModFoodTraits.HIGH_ACID);
        FoodCapability.applyTrait(output, ModFoodTraits.CANDIED);
        return output;
    }

    /** True for the vinegar + sugar fruit preserve that can become 果脯. */
    public static boolean isPreservedFruitForCandying(ItemStack stack)
    {
        return categoryOf(stack) == CanCategory.FRUIT && FoodCapability.hasTrait(stack, ModFoodTraits.SUGARED);
    }

    private static void stripCommonPreservationTraits(ItemStack stack)
    {
        // TFC preservation / sealing
        FoodCapability.removeTrait(stack, FoodTraits.SALTED);
        FoodCapability.removeTrait(stack, FoodTraits.BRINED);
        FoodCapability.removeTrait(stack, FoodTraits.PICKLED);
        FoodCapability.removeTrait(stack, FoodTraits.PRESERVED);
        FoodCapability.removeTrait(stack, FoodTraits.PRESERVED_IN_VINEGAR);
        FoodCapability.removeTrait(stack, FoodTraits.CANNED);
        FoodCapability.removeTrait(stack, FoodTraits.WILD);

        // Firmalife smoking / cellaring / fermentation
        FoodCapability.removeTrait(stack, FLFoodTraits.SMOKED);
        FoodCapability.removeTrait(stack, FLFoodTraits.RANCID_SMOKED);
        FoodCapability.removeTrait(stack, FLFoodTraits.FERMENTED);
        FoodCapability.removeTrait(stack, FLFoodTraits.SHELVED);
        FoodCapability.removeTrait(stack, FLFoodTraits.SHELVED_2);
        FoodCapability.removeTrait(stack, FLFoodTraits.SHELVED_3);
        FoodCapability.removeTrait(stack, FLFoodTraits.HUNG);
        FoodCapability.removeTrait(stack, FLFoodTraits.HUNG_2);
        FoodCapability.removeTrait(stack, FLFoodTraits.HUNG_3);

        // VaporEra preservation
        FoodCapability.removeTrait(stack, ModFoodTraits.PREMIUM_SMOKED);
        FoodCapability.removeTrait(stack, ModFoodTraits.SMOKE_TAINTED);
        FoodCapability.removeTrait(stack, ModFoodTraits.DEHYDRATED_PICKLED);
        for (Holder<FoodTrait> trait : ModFoodTraits.ICE_CELLAR_TRAIT_SET)
        {
            FoodCapability.removeTrait(stack, trait);
        }
        for (Holder<FoodTrait> trait : ModFoodTraits.ICE_CELLAR_CONTAINER_TRAIT_SET)
        {
            FoodCapability.removeTrait(stack, trait);
        }
    }

    private static void give(Player player, ItemStack stack)
    {
        if (!stack.isEmpty() && !player.getInventory().add(stack))
        {
            player.drop(stack, false);
        }
    }

    private CanningHelper() {}
}
