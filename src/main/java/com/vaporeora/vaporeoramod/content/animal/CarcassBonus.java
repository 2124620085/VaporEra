package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import com.vaporeora.vaporeoramod.content.trade.TradeQualityHelper;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.items.HideItemType;
import net.dries007.tfc.common.items.HideItemType.Size;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/**
 * Trait-driven bonus drops when a cut pops an item out of a carcass.
 *
 * <p>Skinning knives can improve hides at a butcher's block and yield extra fat.
 * Cutting knives roll for an extra piece of the carcass's own raw meat.</p>
 */
public final class CarcassBonus
{
    public static boolean isHide(ItemStack stack)
    {
        return stack.is(ModTags.Items.CARCASS_HIDES);
    }

    public static void popButcherBlockItem(ServerLevel level, BlockPos pos, ItemStack knife, ItemStack extracted)
    {
        if (KnifeTraits.get(knife) == KnifeTrait.SKINNING && isHide(extracted))
        {
            for (HideItemType type : new HideItemType[] {HideItemType.RAW, HideItemType.SHEEPSKIN})
            {
                final var hides = TFCItems.HIDES.get(type);
                final boolean small = extracted.is(hides.get(Size.SMALL).get());
                final boolean medium = extracted.is(hides.get(Size.MEDIUM).get());
                final boolean large = extracted.is(hides.get(Size.LARGE).get());
                if (!small && !medium && !large) continue;
                if (level.random.nextFloat() < 0.4f)
                {
                    if (large)
                    {
                        final ItemStack extraHide = new ItemStack(hides.get(Size.SMALL).get());
                        Block.popResource(level, pos, TradeQualityHelper.inherit(extracted, extraHide));
                    }
                    else
                    {
                        final Size upgrade = small && level.random.nextInt(4) != 0 ? Size.MEDIUM : Size.LARGE;
                        extracted = TradeQualityHelper.inherit(extracted, new ItemStack(hides.get(upgrade).get()));
                    }
                }
                break;
            }
        }
        Block.popResource(level, pos, extracted);
    }

    public static boolean isMeat(ItemStack stack)
    {
        // TFC's raw_meat tag also includes raw fish; a carcass bonus should not
        // invent fish from a land animal.
        return stack.is(ModTags.Items.FOODS_RAW_MEAT) && !stack.is(ModTags.Items.FOODS_RAW_FISH);
    }

    @Nullable
    public static ItemStack findMeat(ItemContainerContents contents)
    {
        for (ItemStack stack : contents.nonEmptyItems())
        {
            if (isMeat(stack))
            {
                return stack.copyWithCount(1);
            }
        }
        return null;
    }

    @Nullable
    public static ItemStack findMeat(NonNullList<ItemStack> items)
    {
        for (ItemStack stack : items)
        {
            if (!stack.isEmpty() && isMeat(stack))
            {
                return stack.copyWithCount(1);
            }
        }
        return null;
    }

    /**
     * The meat used by a cutting bonus. Prefer the item that was just cut; if it
     * was not meat, fall back to whatever meat is left in the carcass.
     */
    @Nullable
    public static ItemStack meatCandidate(ItemStack extracted, ItemContainerContents remaining)
    {
        return isMeat(extracted) ? extracted.copyWithCount(1) : findMeat(remaining);
    }

    @Nullable
    public static ItemStack meatCandidate(ItemStack extracted, NonNullList<ItemStack> remaining)
    {
        return isMeat(extracted) ? extracted.copyWithCount(1) : findMeat(remaining);
    }

    /**
     * Roll the knife trait bonus after a successful cut. Call only when an item
     * actually popped out.
     */
    public static void popTraitBonus(ServerLevel level, BlockPos pos, ItemStack knife, ItemStack extracted,
        @Nullable ItemStack meat, RandomSource random)
    {
        final KnifeTrait trait = KnifeTraits.get(knife);
        if (trait == KnifeTrait.SKINNING)
        {
            if (random.nextDouble() < Config.CARCASS_SKINNING_FAT_BONUS_CHANCE.get())
            {
                final ItemStack fat = new ItemStack(ModItems.ANIMAL_FAT.get());
                Block.popResource(level, pos, TradeQualityHelper.inherit(extracted, fat));
            }
        }
        else if (trait == KnifeTrait.CUTTING)
        {
            if (meat != null && random.nextDouble() < Config.CARCASS_CUTTING_MEAT_BONUS_CHANCE.get())
            {
                final ItemStack bonus = meat.copyWithCount(1);
                CarcassFreshness.stripAgingTrait(bonus);
                IceCellarPreservation.sanitizeTakenStack(bonus);
                Block.popResource(level, pos, bonus);
            }
        }
    }

    private CarcassBonus() {}
}
