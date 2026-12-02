package com.vaporeora.vaporeoramod.content.steelmaking;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.items.Powder;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.world.item.ItemStack;

/**
 * Lookup helpers for sulfur, silicon, manganese and carburizer slots.
 *
 * <p>Common TFC powders (soda ash, wood ash, charcoal powder, charcoal) work out
 * of the box alongside dedicated VaporEra additives so players are never gated
 * behind rare intermediates.</p>
 */
public final class ConverterAdditives
{
    public record DesulfurizerProfile(float maxRemoval, float ratePerTick, float minTemperature, boolean consumed)
    {
    }

    private static final DesulfurizerProfile INDUSTRIAL_DESULFURIZER =
        new DesulfurizerProfile(0.95f, 0.0014f, 1350f, true);
    private static final DesulfurizerProfile SODA_ASH =
        new DesulfurizerProfile(0.80f, 0.0010f, 1350f, true);
    private static final DesulfurizerProfile WOOD_ASH =
        new DesulfurizerProfile(0.55f, 0.0007f, 1350f, true);
    private static final DesulfurizerProfile CREATIVE_DESULFURIZER =
        new DesulfurizerProfile(1.00f, 0.0015f, 1300f, false);

    private ConverterAdditives()
    {
    }

    public static boolean isSulfurSlotItem(ItemStack stack)
    {
        return desulfurizerFor(stack) != null || DephosphorizerTier.fromStack(stack) == DephosphorizerTier.CREATIVE;
    }

    @Nullable
    public static DesulfurizerProfile desulfurizerFor(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return null;
        }
        if (DephosphorizerTier.fromStack(stack) == DephosphorizerTier.CREATIVE)
        {
            return CREATIVE_DESULFURIZER;
        }
        if (stack.is(ModItems.CONVERTER_DESULFURIZER.get()))
        {
            return INDUSTRIAL_DESULFURIZER;
        }
        if (stack.is(TFCItems.POWDERS.get(Powder.SODA_ASH).get()))
        {
            return SODA_ASH;
        }
        if (stack.is(TFCItems.POWDERS.get(Powder.WOOD_ASH).get()))
        {
            return WOOD_ASH;
        }
        return null;
    }

    public static boolean isSiliconSlotItem(ItemStack stack)
    {
        return !stack.isEmpty() && (stack.is(ModItems.FERROSILICON.get())
            || DephosphorizerTier.fromStack(stack) == DephosphorizerTier.CREATIVE);
    }

    public static boolean isFerrosilicon(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(ModItems.FERROSILICON.get());
    }

    public static boolean isManganeseSlotItem(ItemStack stack)
    {
        return !stack.isEmpty() && (stack.is(ModItems.FERROMANGANESE.get())
            || DephosphorizerTier.fromStack(stack) == DephosphorizerTier.CREATIVE);
    }

    public static boolean isFerromanganese(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(ModItems.FERROMANGANESE.get());
    }

    public static boolean isCarburizer(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(ModTags.Items.CARBURIZING_MATERIALS);
    }

    public static float carbonGainFor(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return 0f;
        }
        if (stack.is(TFCItems.POWDERS.get(Powder.CHARCOAL).get()))
        {
            return 0.15f;
        }
        if (stack.is(net.minecraft.world.item.Items.CHARCOAL))
        {
            return 0.35f;
        }
        return 0.25f;
    }
}
