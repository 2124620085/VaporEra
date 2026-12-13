package com.vaporeora.vaporeoramod.registry;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.content.food.drying.CandiedFruitModifier;
import com.vaporeora.vaporeoramod.content.trade.RandomMilkGoodsModifier;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifierType;
import net.dries007.tfc.common.recipes.outputs.ItemStackModifiers;
import net.minecraft.network.codec.StreamCodec;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItemStackModifiers
{
    public static final DeferredRegister<ItemStackModifierType<?>> TYPES =
        DeferredRegister.create(ItemStackModifiers.KEY, vaporeora.MODID);

    public static final DeferredHolder<ItemStackModifierType<?>, ItemStackModifierType<CandiedFruitModifier>> CANDIED_FRUIT =
        TYPES.register("candied_fruit", () -> new ItemStackModifierType<>(
            MapCodec.unit(CandiedFruitModifier.INSTANCE),
            StreamCodec.unit(CandiedFruitModifier.INSTANCE)));

    public static final DeferredHolder<ItemStackModifierType<?>, ItemStackModifierType<RandomMilkGoodsModifier>> RANDOM_MILK_GOODS =
        TYPES.register("random_milk_goods", () -> new ItemStackModifierType<>(
            MapCodec.unit(RandomMilkGoodsModifier.INSTANCE),
            StreamCodec.unit(RandomMilkGoodsModifier.INSTANCE)));

    private ModItemStackModifiers() {}
}
