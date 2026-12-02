package com.vaporeora.vaporeoramod.content.agriculture.niter;

import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.items.Powder;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.Helpers;
import net.minecraft.world.item.ItemStack;

/**
 * Shared item checks for the niter pile and field. The tags are the primary
 * source, but direct item checks keep the feature working even if a datapack
 * overrides or omits the tags.
 */
public final class NiterItems
{
    public static boolean isNitrogen(ItemStack stack)
    {
        return Helpers.isItem(stack, ModTags.Items.NITER_NITROGEN)
            || Helpers.isItem(stack, TFCTags.Items.COMPOST_GREENS)
            || stack.is(TFCItems.COMPOST.get())
            || stack.is(ModItems.MANURE.get());
    }

    public static boolean isAsh(ItemStack stack)
    {
        return Helpers.isItem(stack, ModTags.Items.NITER_ASH)
            || stack.is(TFCItems.POWDERS.get(Powder.WOOD_ASH).get());
    }

    private NiterItems() {}
}
