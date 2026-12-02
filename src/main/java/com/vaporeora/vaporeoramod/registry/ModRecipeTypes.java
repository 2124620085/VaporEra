package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.recipe.ConvertingRecipe;
import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.recipe.RoastingRecipe;
import com.vaporeora.vaporeoramod.recipe.SlagRecyclingRecipe;
import com.vaporeora.vaporeoramod.recipe.SmeltingRecipe;
import com.vaporeora.vaporeoramod.recipe.SawmillRecipe;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipeTypes
{
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
        DeferredRegister.create(Registries.RECIPE_TYPE, vaporeora.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<SawmillRecipe>> SAWMILL =
        RECIPE_TYPES.register("sawmill", () -> RecipeType.simple(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "sawmill")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<RoastingRecipe>> ROASTING =
        RECIPE_TYPES.register("roasting", () -> new RecipeType<>()
        {
            @Override
            public String toString()
            {
                return vaporeora.MODID + ":roasting";
            }
        });

    public static final DeferredHolder<RecipeType<?>, RecipeType<HammerAnvilRecipe>> HAMMER_ANVIL =
        RECIPE_TYPES.register("hammer_anvil", () -> new RecipeType<>()
        {
            @Override
            public String toString()
            {
                return vaporeora.MODID + ":hammer_anvil";
            }
        });

    public static final DeferredHolder<RecipeType<?>, RecipeType<SmeltingRecipe>> SMELTING =
        RECIPE_TYPES.register("smelting", () -> new RecipeType<>()
        {
            @Override
            public String toString()
            {
                return vaporeora.MODID + ":smelting";
            }
        });

    public static final DeferredHolder<RecipeType<?>, RecipeType<ConvertingRecipe>> CONVERTING =
        RECIPE_TYPES.register("converting", () -> new RecipeType<>()
        {
            @Override
            public String toString()
            {
                return vaporeora.MODID + ":converting";
            }
        });

    public static final DeferredHolder<RecipeType<?>, RecipeType<SlagRecyclingRecipe>> SLAG_RECYCLING =
        RECIPE_TYPES.register("slag_recycling", () -> new RecipeType<>()
        {
            @Override
            public String toString()
            {
                return vaporeora.MODID + ":slag_recycling";
            }
        });

    private ModRecipeTypes() {}
}
