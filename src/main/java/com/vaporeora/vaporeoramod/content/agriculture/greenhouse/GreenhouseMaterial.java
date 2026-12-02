package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import java.util.Locale;
import javax.annotation.Nullable;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The four Firmalife greenhouse shell materials and their tier.
 * These tags are provided by Firmalife's datapack, so this class does not
 * reference any Firmalife class directly. If Firmalife is absent the tags are
 * simply empty and no greenhouse can form.
 */
public enum GreenhouseMaterial
{
    TREATED_WOOD(5, "all_treated_wood_greenhouse"),
    COPPER(10, "all_copper_greenhouse"),
    IRON(15, "all_iron_greenhouse"),
    STAINLESS_STEEL(20, "stainless_steel_greenhouse");

    private final int tier;
    private final TagKey<Block> tag;
    private final String translationKey;

    GreenhouseMaterial(int tier, String tagPath)
    {
        this.tier = tier;
        this.tag = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("firmalife", tagPath));
        this.translationKey = "greenhouse.vaporeora.material." + name().toLowerCase(Locale.ROOT);
    }

    public int tier()
    {
        return tier;
    }

    public TagKey<Block> tag()
    {
        return tag;
    }

    public Component getDisplayName()
    {
        return Component.translatable(translationKey);
    }

    @Nullable
    public static GreenhouseMaterial from(BlockState state)
    {
        for (GreenhouseMaterial material : values())
        {
            if (state.is(material.tag))
            {
                return material;
            }
        }
        return null;
    }

    @Nullable
    public static GreenhouseMaterial byName(String name)
    {
        for (GreenhouseMaterial material : values())
        {
            if (material.name().equals(name))
            {
                return material;
            }
        }
        return null;
    }
}
