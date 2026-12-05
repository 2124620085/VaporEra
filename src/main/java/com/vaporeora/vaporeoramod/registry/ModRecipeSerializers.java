package com.vaporeora.vaporeoramod.registry;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.content.food.canning.CanningFillRecipe;
import com.vaporeora.vaporeoramod.content.food.canning.FruitPreservePotRecipe;
import com.vaporeora.vaporeoramod.content.trade.StripQualityRecipe;
import com.vaporeora.vaporeoramod.recipe.ConvertingRecipe;
import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.recipe.RoastingRecipe;
import com.vaporeora.vaporeoramod.recipe.SlagRecyclingRecipe;
import com.vaporeora.vaporeoramod.recipe.SmeltingRecipe;
import com.vaporeora.vaporeoramod.recipe.SawmillRecipe;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeSerializers
{
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, vaporeora.MODID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SawmillRecipe>> SAWMILL =
        RECIPE_SERIALIZERS.register("sawmill", () -> new SimpleRecipeSerializer<>(SawmillRecipe.CODEC, SawmillRecipe.STREAM_CODEC));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<RoastingRecipe>> ROASTING =
        RECIPE_SERIALIZERS.register("roasting", () -> new SimpleRecipeSerializer<>(
            RoastingRecipe.CODEC,
            RoastingRecipe.STREAM_CODEC
        ));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HammerAnvilRecipe>> HAMMER_ANVIL =
        RECIPE_SERIALIZERS.register("hammer_anvil", () -> new SimpleRecipeSerializer<>(
            HammerAnvilRecipe.CODEC,
            HammerAnvilRecipe.STREAM_CODEC
        ));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SmeltingRecipe>> SMELTING =
        RECIPE_SERIALIZERS.register("smelting", () -> new SimpleRecipeSerializer<>(
            SmeltingRecipe.CODEC,
            SmeltingRecipe.STREAM_CODEC
        ));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<ConvertingRecipe>> CONVERTING =
        RECIPE_SERIALIZERS.register("converting", () -> new SimpleRecipeSerializer<>(
            ConvertingRecipe.CODEC,
            ConvertingRecipe.STREAM_CODEC
        ));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<SlagRecyclingRecipe>> SLAG_RECYCLING =
        RECIPE_SERIALIZERS.register("slag_recycling", () -> new SimpleRecipeSerializer<>(
            SlagRecyclingRecipe.CODEC,
            SlagRecyclingRecipe.STREAM_CODEC
        ));

    /** Singleton crafting recipe: one empty can plus one cannable food. */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<CanningFillRecipe>> CANNING_FILL =
        RECIPE_SERIALIZERS.register("canning_fill", () -> new SimpleRecipeSerializer<>(
            MapCodec.unit(CanningFillRecipe.INSTANCE),
            StreamCodec.unit(CanningFillRecipe.INSTANCE)
        ));

    /** Pot recipe: 4 fruits + sweetener + vinegar -> sugared, high-acid fruit. */
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FruitPreservePotRecipe>> FRUIT_PRESERVE =
        RECIPE_SERIALIZERS.register("fruit_preserve", () -> new SimpleRecipeSerializer<>(
            FruitPreservePotRecipe.CODEC,
            FruitPreservePotRecipe.STREAM_CODEC
        ));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<StripQualityRecipe>> STRIP_QUALITY =
        RECIPE_SERIALIZERS.register("strip_quality", () -> new SimpleRecipeSerializer<>(
            MapCodec.unit(StripQualityRecipe.INSTANCE),
            StreamCodec.unit(StripQualityRecipe.INSTANCE)
        ));

    private ModRecipeSerializers() {}
}
