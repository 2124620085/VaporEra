package com.vaporeora.vaporeoramod.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vaporeora.vaporeoramod.registry.ModRecipeSerializers;
import com.vaporeora.vaporeoramod.registry.ModRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;

public record SawmillRecipe(Ingredient ingredient, ItemStack result, int duration, ItemStack residue) implements Recipe<SingleRecipeInput>
{
    public static final MapCodec<SawmillRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Ingredient.CODEC_NONEMPTY.fieldOf("ingredient").forGetter(SawmillRecipe::ingredient),
        ItemStack.STRICT_CODEC.fieldOf("result").forGetter(SawmillRecipe::result),
        Codec.intRange(1, 72_000).fieldOf("duration").forGetter(SawmillRecipe::duration),
        ItemStack.STRICT_CODEC.optionalFieldOf("residue", ItemStack.EMPTY).forGetter(SawmillRecipe::residue)
    ).apply(instance, SawmillRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SawmillRecipe> STREAM_CODEC = StreamCodec.composite(
        Ingredient.CONTENTS_STREAM_CODEC, SawmillRecipe::ingredient,
        ItemStack.STREAM_CODEC, SawmillRecipe::result,
        ByteBufCodecs.VAR_INT, SawmillRecipe::duration,
        ItemStack.OPTIONAL_STREAM_CODEC, SawmillRecipe::residue,
        SawmillRecipe::new);

    @Override
    public boolean matches(SingleRecipeInput input, Level level) { return ingredient.test(input.item()); }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries) { return result.copy(); }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) { return result.copy(); }

    @Override
    public boolean canCraftInDimensions(int width, int height) { return false; }

    @Override
    public boolean isSpecial() { return true; }

    @Override
    public RecipeSerializer<?> getSerializer() { return ModRecipeSerializers.SAWMILL.get(); }

    @Override
    public RecipeType<?> getType() { return ModRecipeTypes.SAWMILL.get(); }
}
