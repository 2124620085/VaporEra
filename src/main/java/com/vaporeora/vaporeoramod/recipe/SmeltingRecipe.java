package com.vaporeora.vaporeoramod.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vaporeora.vaporeoramod.content.smelting.SmelterSlagItem;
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
 * One batch of reduction smelting.
 *
 * The input is the ore/calcine; reductant and flux are optional counted
 * ingredients checked by the furnace from their own slots. A recipe outputs one
 * solid item plus a generic slag whose metal value is written into the item's
 * data component. Sponge metals are melted later in a TFC crucible.
 */
public class SmeltingRecipe implements Recipe<SingleRecipeInput>
{
    public record Slag(String metal, int metalMb, String source, int count)
    {
        public static final Slag EMPTY = new Slag("", 0, "", 0);

        public static final Codec<Slag> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("metal", "").forGetter(Slag::metal),
            Codec.INT.optionalFieldOf("metal_mb", 0).forGetter(Slag::metalMb),
            Codec.STRING.optionalFieldOf("source", "").forGetter(Slag::source),
            Codec.INT.optionalFieldOf("count", 1).forGetter(Slag::count)
        ).apply(instance, Slag::new));

        public boolean isEmpty()
        {
            return count <= 0 || metal.isBlank() && metalMb <= 0;
        }
    }

    public static final MapCodec<SmeltingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Ingredient.CODEC.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
        Codec.INT.optionalFieldOf("input_count", 1).forGetter(recipe -> recipe.inputCount),
        Ingredient.CODEC.optionalFieldOf("reductant", Ingredient.EMPTY).forGetter(recipe -> recipe.reductant),
        Codec.INT.optionalFieldOf("reductant_count", 1).forGetter(recipe -> recipe.reductantCount),
        Ingredient.CODEC.optionalFieldOf("flux", Ingredient.EMPTY).forGetter(recipe -> recipe.flux),
        Codec.INT.optionalFieldOf("flux_count", 1).forGetter(recipe -> recipe.fluxCount),
        Codec.INT.optionalFieldOf("min_air_tier", 1).forGetter(recipe -> recipe.minAirTier),
        Codec.FLOAT.optionalFieldOf("temperature", 900f).forGetter(recipe -> recipe.temperature),
        Codec.INT.optionalFieldOf("time", 200).forGetter(recipe -> recipe.time),
        ItemStack.CODEC.optionalFieldOf("result_item", ItemStack.EMPTY).forGetter(recipe -> recipe.resultItem),
        Codec.FLOAT.optionalFieldOf("result_temperature", 0f).forGetter(recipe -> recipe.resultTemperature),
        Slag.CODEC.optionalFieldOf("slag", Slag.EMPTY).forGetter(recipe -> recipe.slag)
    ).apply(instance, SmeltingRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SmeltingRecipe> STREAM_CODEC = StreamCodec.of(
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
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, recipe.resultItem);
            ByteBufCodecs.FLOAT.encode(buf, recipe.resultTemperature);
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.slag.metal());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.slag.metalMb());
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.slag.source());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.slag.count());
        },
        buf -> new SmeltingRecipe(
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.FLOAT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
            ByteBufCodecs.FLOAT.decode(buf),
            new Slag(
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf)
            )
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
    private final ItemStack resultItem;
    private final float resultTemperature;
    private final Slag slag;

    public SmeltingRecipe(Ingredient ingredient, int inputCount, Ingredient reductant, int reductantCount,
                          Ingredient flux, int fluxCount, int minAirTier, float temperature, int time,
                          ItemStack resultItem, float resultTemperature, Slag slag)
    {
        this.ingredient = ingredient;
        this.inputCount = Math.max(1, inputCount);
        this.reductant = reductant;
        this.reductantCount = Math.max(0, reductantCount);
        this.flux = flux;
        this.fluxCount = Math.max(0, fluxCount);
        this.minAirTier = Math.max(0, Math.min(2, minAirTier));
        this.temperature = Math.max(0f, temperature);
        this.time = Math.max(1, time);
        this.resultItem = resultItem;
        this.resultTemperature = Math.max(0f, resultTemperature);
        this.slag = slag == null ? Slag.EMPTY : slag;
    }

    @Nullable
    public static SmeltingRecipe find(Level level, ItemStack stack)
    {
        if (level == null || stack.isEmpty())
        {
            return null;
        }
        return level.getRecipeManager()
            .getRecipeFor(ModRecipeTypes.SMELTING.get(), new SingleRecipeInput(stack), level)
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

    public ItemStack getResultItem()
    {
        return resultItem.copy();
    }

    public boolean hasResultItem()
    {
        return !resultItem.isEmpty();
    }

    public float getResultTemperature()
    {
        return resultTemperature;
    }

    public boolean hasSlag()
    {
        return !slag.isEmpty();
    }

    public ItemStack getSlagStack()
    {
        if (slag.isEmpty())
        {
            return ItemStack.EMPTY;
        }
        return SmelterSlagItem.create(slag.metal(), slag.metalMb(), slag.source(), Math.max(1, slag.count()));
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level)
    {
        // The furnace checks input_count separately so a partial stack still
        // resolves to the recipe and shows "missing material" instead of
        // "invalid input".
        return ingredient.test(input.getItem(0));
    }

    @Override
    public ItemStack assemble(SingleRecipeInput input, HolderLookup.Provider registries)
    {
        return resultItem.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height)
    {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries)
    {
        return resultItem.copy();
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
        return ModRecipeSerializers.SMELTING.get();
    }

    @Override
    public RecipeType<?> getType()
    {
        return ModRecipeTypes.SMELTING.get();
    }
}
