package com.vaporeora.vaporeoramod.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vaporeora.vaporeoramod.content.smelting.SlagMetals;
import com.vaporeora.vaporeoramod.content.smelting.SmelterSlagItem;
import com.vaporeora.vaporeoramod.registry.ModItems;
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

/**
 * One batch of smelter slag recycling.
 *
 * The recipe only describes the batch size and the charcoal/flux cost. The
 * actual metal and the amount of fluid come from the slag's custom data, so
 * one recipe covers copper, nickel, iron, tin, bismuth and zinc slag.
 */
public class SlagRecyclingRecipe implements Recipe<SingleRecipeInput>
{
    public static final MapCodec<SlagRecyclingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Ingredient.CODEC.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
        Codec.INT.optionalFieldOf("input_count", 5).forGetter(recipe -> recipe.inputCount),
        Ingredient.CODEC.optionalFieldOf("reductant", Ingredient.EMPTY).forGetter(recipe -> recipe.reductant),
        Codec.INT.optionalFieldOf("reductant_count", 1).forGetter(recipe -> recipe.reductantCount),
        Ingredient.CODEC.optionalFieldOf("flux", Ingredient.EMPTY).forGetter(recipe -> recipe.flux),
        Codec.INT.optionalFieldOf("flux_count", 1).forGetter(recipe -> recipe.fluxCount),
        Codec.INT.optionalFieldOf("min_air_tier", 1).forGetter(recipe -> recipe.minAirTier),
        Codec.FLOAT.optionalFieldOf("temperature", 900f).forGetter(recipe -> recipe.temperature),
        Codec.INT.optionalFieldOf("time", 200).forGetter(recipe -> recipe.time)
    ).apply(instance, SlagRecyclingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SlagRecyclingRecipe> STREAM_CODEC = StreamCodec.of(
        (buf, recipe) ->
        {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.ingredient);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.inputCount);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.reductant);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.reductantCount);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.flux);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.fluxCount);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.minAirTier);
            ByteBufCodecs.FLOAT.encode(buf, recipe.temperature);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.time);
        },
        buf -> new SlagRecyclingRecipe(
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.FLOAT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf)
        )
    );

    private final Ingredient ingredient;
    private final int inputCount;
    private final Ingredient reductant;
    private final int reductantCount;
    private final Ingredient flux;
    private final int fluxCount;
    private final int minAirTier;
    private final float temperature;
    private final int time;

    public SlagRecyclingRecipe(Ingredient ingredient, int inputCount, Ingredient reductant, int reductantCount,
                               Ingredient flux, int fluxCount, int minAirTier, float temperature, int time)
    {
        this.ingredient = ingredient;
        this.inputCount = Math.max(1, inputCount);
        this.reductant = reductant == null ? Ingredient.EMPTY : reductant;
        this.reductantCount = Math.max(0, reductantCount);
        this.flux = flux == null ? Ingredient.EMPTY : flux;
        this.fluxCount = Math.max(0, fluxCount);
        this.minAirTier = Math.max(0, Math.min(2, minAirTier));
        this.temperature = Math.max(0f, temperature);
        this.time = Math.max(1, time);
    }

    @Nullable
    public static SlagRecyclingRecipe find(Level level, ItemStack stack)
    {
        if (level == null || stack.isEmpty() || !stack.is(ModItems.SMELTER_SLAG.get()))
        {
            return null;
        }
        if (SmelterSlagItem.metalMb(stack) <= 0 || !SlagMetals.isRecyclable(SmelterSlagItem.metal(stack)))
        {
            return null;
        }
        return level.getRecipeManager()
            .getRecipeFor(ModRecipeTypes.SLAG_RECYCLING.get(), new SingleRecipeInput(stack), level)
            .map(RecipeHolder::value)
            .orElse(null);
    }

    public Ingredient getIngredient()
    {
        return ingredient;
    }

    public int getInputCount()
    {
        return inputCount;
    }

    public Ingredient getReductant()
    {
        return reductant;
    }

    public int getReductantCount()
    {
        return reductantCount;
    }

    public Ingredient getFlux()
    {
        return flux;
    }

    public int getFluxCount()
    {
        return fluxCount;
    }

    public int getMinAirTier()
    {
        return minAirTier;
    }

    public float getTemperature()
    {
        return temperature;
    }

    public int getTime()
    {
        return time;
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level)
    {
        return ingredient.test(input.getItem(0));
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries)
    {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height)
    {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries)
    {
        return ItemStack.EMPTY;
    }

    @Override
    public NonNullList<Ingredient> getIngredients()
    {
        final NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(ingredient);
        if (!reductant.isEmpty())
        {
            ingredients.add(reductant);
        }
        if (!flux.isEmpty())
        {
            ingredients.add(flux);
        }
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
        return ModRecipeSerializers.SLAG_RECYCLING.get();
    }

    @Override
    public RecipeType<?> getType()
    {
        return ModRecipeTypes.SLAG_RECYCLING.get();
    }
}
