package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;

/**
 * Read and write helpers for {@link KnifeTrait}. Keeping the storage behind
 * these methods makes it possible to change the component layout later without
 * touching the butchering code.
 */
public final class KnifeTraits
{
    public static KnifeTrait get(ItemStack stack)
    {
        return stack.getOrDefault(ModDataComponents.KNIFE_TRAIT.get(), KnifeTrait.NONE);
    }

    public static boolean has(ItemStack stack, KnifeTrait trait)
    {
        return get(stack) == trait;
    }

    public static void set(ItemStack stack, KnifeTrait trait)
    {
        if (trait == KnifeTrait.NONE)
        {
            stack.remove(ModDataComponents.KNIFE_TRAIT.get());
        }
        else
        {
            stack.set(ModDataComponents.KNIFE_TRAIT.get(), trait);
        }
    }

    private KnifeTraits() {}
}
