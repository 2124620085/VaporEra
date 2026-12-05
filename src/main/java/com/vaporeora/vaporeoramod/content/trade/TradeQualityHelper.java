package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class TradeQualityHelper
{
    private static final TagKey<Item> QUALITY_PRODUCTS = TagKey.create(
        Registries.ITEM, ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "quality_products"));
    private static final AnimalQualityRule QUALITY_RULE = new FamiliarityQualityRule();

    public static TradeQuality evaluate(LivingEntity entity)
    {
        return Config.TRADE_QUALITY_ENABLED.get() && entity instanceof TFCAnimalProperties animal
            ? QUALITY_RULE.evaluate(animal, entity)
            : TradeQuality.NONE;
    }

    public static void apply(ItemStack product, TradeQuality quality)
    {
        if (quality != TradeQuality.NONE && product.is(QUALITY_PRODUCTS) && !product.is(ModTags.Items.FOODS_RAW_FISH))
        {
            product.set(ModDataComponents.QUALITY, quality);
        }
    }

    /** Copy the source's star quality to a newly produced stack. */
    public static ItemStack inherit(ItemStack source, ItemStack product)
    {
        final TradeQuality quality = source.getOrDefault(ModDataComponents.QUALITY, TradeQuality.NONE);
        if (quality != TradeQuality.NONE && Config.TRADE_QUALITY_ENABLED.get())
        {
            product.set(ModDataComponents.QUALITY, quality);
        }
        return product;
    }

    private TradeQualityHelper() {}
}
