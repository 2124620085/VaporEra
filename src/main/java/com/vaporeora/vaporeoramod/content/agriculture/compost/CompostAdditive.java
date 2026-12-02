package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.List;

import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Organic additives accepted by the compost tower. Each type has its own item
 * tag, so a datapack can add bone meal, food waste, or future animal products
 * without touching the machine code.
 */
public enum CompostAdditive
{
    FISH(ModTags.Items.COMPOST_ADDITIVE_FISH, ModItems.FISH_COMPOST),
    FEATHER(ModTags.Items.COMPOST_ADDITIVE_FEATHER, ModItems.FEATHER_COMPOST),
    MANURE(ModTags.Items.COMPOST_ADDITIVE_MANURE, ModItems.MANURE_COMPOST);

    private final TagKey<Item> tag;
    private final DeferredItem<Item> compost;

    CompostAdditive(TagKey<Item> tag, DeferredItem<Item> compost)
    {
        this.tag = tag;
        this.compost = compost;
    }

    public TagKey<Item> tag()
    {
        return tag;
    }

    public Item compost()
    {
        return compost.get();
    }

    public static CompostAdditive of(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return null;
        }
        for (CompostAdditive value : values())
        {
            if (stack.is(value.tag))
            {
                return value;
            }
        }
        return null;
    }

    /**
     * Picks the output from however many additives are present. A strict
     * majority (including a single additive) makes that specialty; a tie or a
     * 1:1:1:1 mix becomes mixed compost. No additive gives plain cured compost.
     */
    public static Item chooseOutput(List<ItemStack> additives)
    {
        if (additives.isEmpty())
        {
            return ModItems.CURED_COMPOST.get();
        }

        int fish = 0;
        int feather = 0;
        int manure = 0;
        for (ItemStack stack : additives)
        {
            final CompostAdditive type = of(stack);
            if (type == FISH)
            {
                fish++;
            }
            else if (type == FEATHER)
            {
                feather++;
            }
            else if (type == MANURE)
            {
                manure++;
            }
        }

        final int max = Math.max(fish, Math.max(feather, manure));
        if (max <= 0)
        {
            return ModItems.CURED_COMPOST.get();
        }

        int winners = 0;
        if (fish == max)
        {
            winners++;
        }
        if (feather == max)
        {
            winners++;
        }
        if (manure == max)
        {
            winners++;
        }

        if (winners != 1 || max * 2 <= additives.size())
        {
            return ModItems.MIXED_COMPOST.get();
        }
        if (fish == max)
        {
            return FISH.compost();
        }
        if (feather == max)
        {
            return FEATHER.compost();
        }
        return MANURE.compost();
    }
}
