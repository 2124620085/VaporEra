package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.food.IFood;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.ChatFormatting;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

/**
 * Freshness of a carcass, derived from the TFC food inside it, mirroring how
 * TFC's pumpkin and melon blocks use the placed food's own decay.
 *
 * <p>The least fresh food item in the carcass represents the whole corpse. A
 * hidden {@code carcass_aging} food trait is applied to the contents so they
 * spoil in a few days instead of TFC's normal week-plus. Removing the trait
 * when the food is taken out preserves its current decay fraction, so butchered
 * meat continues at normal TFC speed.</p>
 *
 * <p>There is no separate freshness component and no temperature scaling. Only
 * an ice cellar (through the existing container preservation trait) slows decay.</p>
 */
public final class CarcassFreshness
{
    /** Remaining lifetime fraction below which a carcass is stale. */
    public static final float STALE_BELOW_REMAINING = 0.5f;

    public enum Stage
    {
        FRESH,
        STALE,
        ROTTEN
    }

    public static boolean enabled()
    {
        return Config.CARCASS_FRESHNESS_ENABLED.get();
    }

    public static Stage stage(float decay)
    {
        if (decay >= 1f)
        {
            return Stage.ROTTEN;
        }
        return decay >= 1f - STALE_BELOW_REMAINING ? Stage.STALE : Stage.FRESH;
    }

    public static boolean isRotten(float decay)
    {
        return stage(decay) == Stage.ROTTEN;
    }

    public static String stageKey(Stage stage)
    {
        return switch (stage)
        {
            case FRESH -> "tooltip.vaporeora.carcass.stage.fresh";
            case STALE -> "tooltip.vaporeora.carcass.stage.stale";
            case ROTTEN -> "tooltip.vaporeora.carcass.stage.rotten";
        };
    }

    public static ChatFormatting stageColor(Stage stage)
    {
        return switch (stage)
        {
            case FRESH -> ChatFormatting.GREEN;
            case STALE -> ChatFormatting.YELLOW;
            case ROTTEN -> ChatFormatting.RED;
        };
    }

    /**
     * 0 = fully fresh, 1 = all food inside is fully rotten. The least fresh food
     * item decides the whole carcass.
     */
    public static float decayOf(ItemContainerContents contents)
    {
        if (!enabled() || contents.getSlots() == 0)
        {
            return 0f;
        }
        return decayOf(contents.nonEmptyItems());
    }

    public static float decayOf(NonNullList<ItemStack> items)
    {
        if (!enabled())
        {
            return 0f;
        }
        return decayOf((Iterable<ItemStack>) items);
    }

    private static float decayOf(Iterable<ItemStack> items)
    {
        final long now = Calendars.get().getTicks();
        float worst = 0f;

        for (ItemStack stack : items)
        {
            final IFood food = FoodCapability.get(stack);
            if (food == null)
            {
                continue;
            }
            if (food.isRotten())
            {
                return 1f;
            }

            final long creation = food.getCreationDate();
            if (creation < 0)
            {
                // Never-decay flags are treated as fresh.
                continue;
            }

            final long rottenDate = food.getRottenDate();
            final long life = rottenDate - creation;
            if (life <= 0)
            {
                return 1f;
            }

            final float remaining = (rottenDate - now) / (float) life;
            worst = Math.max(worst, 1f - Mth.clamp(remaining, 0f, 1f));
        }
        return worst;
    }

    /**
     * @return ticks until the least fresh food rots, or -1 if the carcass has no
     *         decaying food at all.
     */
    public static long remainingTicks(ItemContainerContents contents)
    {
        if (contents.getSlots() == 0)
        {
            return -1L;
        }
        return remainingTicks(contents.nonEmptyItems());
    }

    public static long remainingTicks(NonNullList<ItemStack> items)
    {
        return remainingTicks((Iterable<ItemStack>) items);
    }

    private static long remainingTicks(Iterable<ItemStack> items)
    {
        final long now = Calendars.get().getTicks();
        long worst = Long.MAX_VALUE;
        boolean found = false;

        for (ItemStack stack : items)
        {
            final IFood food = FoodCapability.get(stack);
            if (food == null)
            {
                continue;
            }
            if (food.isRotten())
            {
                return 0L;
            }

            final long creation = food.getCreationDate();
            if (creation < 0)
            {
                continue;
            }

            final long remaining = food.getRottenDate() - now;
            if (remaining < worst)
            {
                worst = remaining;
                found = true;
            }
        }
        return found ? Math.max(0L, worst) : -1L;
    }

    public static Component formatRemaining(long ticks)
    {
        if (ticks < 0L)
        {
            return Component.translatable("tooltip.vaporeora.carcass.time_never");
        }
        if (ticks >= 24000L)
        {
            final long days = Math.max(1L, Math.round(ticks / 24000.0));
            return Component.translatable("tooltip.vaporeora.carcass.time_days", days);
        }
        final long hours = Math.max(1L, ticks / 1000L);
        return Component.translatable("tooltip.vaporeora.carcass.time_hours", hours);
    }

    /**
     * Apply or remove the hidden aging trait. Safe to call repeatedly; TFC's
     * apply/remove trait methods preserve the current decay fraction.
     */
    public static boolean applyAgingTrait(NonNullList<ItemStack> items)
    {
        boolean changed = false;
        for (ItemStack stack : items)
        {
            if (!stack.isEmpty() && FoodCapability.get(stack) != null)
            {
                changed |= applyAgingTrait(stack);
            }
        }
        return changed;
    }

    public static boolean applyAgingTrait(ItemStack stack)
    {
        if (FoodCapability.get(stack) == null)
        {
            return false;
        }

        if (!enabled())
        {
            return FoodCapability.hasTrait(stack, ModFoodTraits.CARCASS_AGING)
                && removeAgingTrait(stack);
        }

        if (!FoodCapability.hasTrait(stack, ModFoodTraits.CARCASS_AGING))
        {
            FoodCapability.applyTrait(stack, ModFoodTraits.CARCASS_AGING);
            return true;
        }
        return false;
    }

    /** Remove the aging trait when food leaves the carcass. */
    public static void stripAgingTrait(ItemStack stack)
    {
        if (FoodCapability.get(stack) != null)
        {
            removeAgingTrait(stack);
        }
    }

    private static boolean removeAgingTrait(ItemStack stack)
    {
        if (FoodCapability.hasTrait(stack, ModFoodTraits.CARCASS_AGING))
        {
            FoodCapability.removeTrait(stack, ModFoodTraits.CARCASS_AGING);
            return true;
        }
        return false;
    }

    /** True for anything a rat would eat or a butcher would care about. */
    public static boolean isFood(ItemStack stack)
    {
        return !stack.isEmpty()
            && (FoodCapability.get(stack) != null || stack.has(DataComponents.FOOD));
    }

    /** Mark TFC food as rotten. Vanilla/modded food without a TFC component is left alone. */
    public static void makeRotten(ItemStack stack)
    {
        if (FoodCapability.get(stack) != null)
        {
            FoodCapability.setRotten(stack);
        }
    }

    private CarcassFreshness()
    {
    }
}
