package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.function.Supplier;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

enum CompostRaw
{
    FISH(ModTags.Items.COMPOST_ADDITIVE_FISH, ModItems.FISH_COMPOST),
    FEATHER(ModTags.Items.COMPOST_ADDITIVE_FEATHER, ModItems.FEATHER_COMPOST),
    MANURE(ModTags.Items.COMPOST_ADDITIVE_MANURE, ModItems.MANURE_COMPOST),
    ALGAE(ModTags.Items.COMPOST_ADDITIVE_ALGAE, ModItems.ALGAE_FERTILIZER),
    PHOSPHORUS_ALGAE(ModTags.Items.COMPOST_ADDITIVE_PHOSPHORUS_ALGAE, ModItems.PHOSPHORUS_ALGAE_FERTILIZER),
    POTASSIUM_ALGAE(ModTags.Items.COMPOST_ADDITIVE_POTASSIUM_ALGAE, ModItems.POTASSIUM_ALGAE_FERTILIZER),
    PHOSPHORUS_MAT(ModTags.Items.COMPOST_ADDITIVE_PHOSPHORUS_ALGAE_MAT, ModItems.PHOSPHORUS_ALGAE_MAT_FERTILIZER),
    POTASSIUM_MAT(ModTags.Items.COMPOST_ADDITIVE_POTASSIUM_ALGAE_MAT, ModItems.POTASSIUM_ALGAE_MAT_FERTILIZER),
    HARMFUL_ALGAE(ModTags.Items.COMPOST_ADDITIVE_HARMFUL_ALGAE, ModItems.ROTTEN_COMPOST);

    private final TagKey<Item> tag;
    private final Supplier<Item> output;

    CompostRaw(TagKey<Item> tag, Supplier<Item> output)
    {
        this.tag = tag;
        this.output = output;
    }

    Item output()
    {
        return output.get();
    }

    int bit()
    {
        return 1 << ordinal();
    }

    static boolean accepts(ItemStack stack)
    {
        return fromStack(stack) != null;
    }

    @Nullable
    static CompostRaw fromStack(ItemStack stack)
    {
        if (stack.is(HARMFUL_ALGAE.tag)) return HARMFUL_ALGAE;
        for (CompostRaw type : values())
        {
            if (stack.is(type.tag))
            {
                return type;
            }
        }
        return null;
    }
}
