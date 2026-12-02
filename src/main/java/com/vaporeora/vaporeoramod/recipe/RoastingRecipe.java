package com.vaporeora.vaporeoramod.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vaporeora.vaporeoramod.registry.ModRecipeSerializers;
import com.vaporeora.vaporeoramod.registry.ModRecipeTypes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class RoastingRecipe implements Recipe<SingleRecipeInput>
{
    public static final MapCodec<RoastingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Ingredient.CODEC.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
        ItemStack.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
        ItemStack.CODEC.optionalFieldOf("secondary_result", ItemStack.EMPTY).forGetter(recipe -> recipe.secondaryResult),
        Codec.FLOAT.optionalFieldOf("secondary_chance", 1.0f).forGetter(recipe -> recipe.secondaryChance),
        Codec.INT.optionalFieldOf("time", 200).forGetter(recipe -> recipe.time),
        Codec.INT.optionalFieldOf("min_air_tier", 1).forGetter(recipe -> recipe.minAirTier),
        RoastingHazard.CODEC.optionalFieldOf("hazard", RoastingHazard.NONE).forGetter(recipe -> recipe.hazard),
        DustKind.CODEC.optionalFieldOf("dust", DustKind.NONE).forGetter(recipe -> recipe.dustKind),
        Codec.INT.optionalFieldOf("dust_count", 8).forGetter(recipe -> recipe.dustCount)
    ).apply(instance, RoastingRecipe::new));

    // StreamCodec.composite only goes up to six fields in this version, so the
    // recipe is written explicitly. Keep encode and decode in the same order.
    public static final StreamCodec<RegistryFriendlyByteBuf, RoastingRecipe> STREAM_CODEC = StreamCodec.of(
        (buf, recipe) ->
        {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.ingredient);
            ItemStack.STREAM_CODEC.encode(buf, recipe.result);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, recipe.secondaryResult);
            ByteBufCodecs.FLOAT.encode(buf, recipe.secondaryChance);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.time);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.minAirTier);
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.hazard.getSerializedName());
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.dustKind.getSerializedName());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.dustCount);
        },
        buf -> new RoastingRecipe(
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ItemStack.STREAM_CODEC.decode(buf),
            ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
            ByteBufCodecs.FLOAT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            RoastingHazard.fromName(ByteBufCodecs.STRING_UTF8.decode(buf)),
            DustKind.fromName(ByteBufCodecs.STRING_UTF8.decode(buf)),
            ByteBufCodecs.VAR_INT.decode(buf)
        )
    );

    private final Ingredient ingredient;
    private final ItemStack result;
    private final ItemStack secondaryResult;
    private final float secondaryChance;
    private final int time;
    private final int minAirTier;
    private final RoastingHazard hazard;
    private final DustKind dustKind;
    private final int dustCount;

    public RoastingRecipe(Ingredient ingredient, ItemStack result, ItemStack secondaryResult, float secondaryChance,
                          int time, int minAirTier, RoastingHazard hazard, DustKind dustKind, int dustCount)
    {
        this.ingredient = ingredient;
        this.result = result;
        this.secondaryResult = secondaryResult;
        this.secondaryChance = Math.max(0f, Math.min(1f, secondaryChance));
        this.time = Math.max(1, time);
        this.minAirTier = Math.max(0, Math.min(2, minAirTier));
        this.hazard = hazard;
        this.dustKind = dustKind == null ? DustKind.NONE : dustKind;
        this.dustCount = this.dustKind.isNone() ? 0 : Math.max(0, dustCount);
    }

    @Nullable
    public static RoastingRecipe find(Level level, ItemStack stack)
    {
        if (level == null || stack.isEmpty())
        {
            return null;
        }
        return level.getRecipeManager()
            .getRecipeFor(ModRecipeTypes.ROASTING.get(), new SingleRecipeInput(stack), level)
            .map(RecipeHolder::value)
            .orElse(null);
    }

    public ItemStack getResult()
    {
        return result.copy();
    }

    public ItemStack getSecondaryResult()
    {
        return secondaryResult.copy();
    }

    public float getSecondaryChance()
    {
        return secondaryChance;
    }

    public int getTime()
    {
        return time;
    }

    public int getMinAirTier()
    {
        return minAirTier;
    }

    public RoastingHazard getHazard()
    {
        return hazard;
    }

    public DustKind getDustKind()
    {
        return dustKind;
    }

    public int getDustCount()
    {
        return dustCount;
    }

    public boolean hasDust()
    {
        return !dustKind.isNone() && dustCount > 0;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level)
    {
        return ingredient.test(input.getItem(0));
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries)
    {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height)
    {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries)
    {
        return result.copy();
    }

    @Override
    public NonNullList<Ingredient> getIngredients()
    {
        final NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(ingredient);
        return ingredients;
    }

    @Override
    public boolean isSpecial()
    {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer()
    {
        return ModRecipeSerializers.ROASTING.get();
    }

    @Override
    public RecipeType<?> getType()
    {
        return ModRecipeTypes.ROASTING.get();
    }
}
