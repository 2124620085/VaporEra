package com.vaporeora.vaporeoramod.content.qol.bag;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The two filtered bag types. Their contents are controlled by item tags so a
 * modpack can extend them without touching code.
 */
public enum BagType
{
    ORE("ore", ModTags.Items.ORE_BAG_CONTENTS),
    SEED("seed", ModTags.Items.SEED_BAG_CONTENTS);

    private final String id;
    private final TagKey<Item> contentsTag;

    BagType(String id, TagKey<Item> contentsTag)
    {
        this.id = id;
        this.contentsTag = contentsTag;
    }

    public String id()
    {
        return id;
    }

    public boolean matches(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(contentsTag);
    }
}
