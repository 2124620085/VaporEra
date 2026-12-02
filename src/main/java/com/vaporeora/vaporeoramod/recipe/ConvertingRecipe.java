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
 * One batch of matte conversion or dead roasting in the converting furnace.
 *
 * The input is a matte; flux is optional (copper converting needs it, nickel
 * dead roasting does not). The recipe also carries the toxic gas and flue dust
 * produced by the batch, because the converting furnace is the toxic stage of
 * the metallurgy chain.
 */
public class ConvertingRecipe implements Recipe<SingleRecipeInput>
{
    public static final MapCodec<ConvertingRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Ingredient.CODEC.fieldOf("ingredient").forGetter(recipe -> recipe.ingredient),
        Codec.INT.optionalFieldOf("input_count", 1).forGetter(recipe -> recipe.inputCount),
        Ingredient.CODEC.optionalFieldOf("flux", Ingredient.EMPTY).forGetter(recipe -> recipe.flux),
        Codec.INT.optionalFieldOf("flux_count", 1).forGetter(recipe -> recipe.fluxCount),
        Codec.INT.optionalFieldOf("min_air_tier", 1).forGetter(recipe -> recipe.minAirTier),
        Codec.FLOAT.optionalFieldOf("temperature", 900f).forGetter(recipe -> recipe.temperature),
        Codec.INT.optionalFieldOf("time", 200).forGetter(recipe -> recipe.time),
        ItemStack.CODEC.optionalFieldOf("result_item", ItemStack.EMPTY).forGetter(recipe -> recipe.resultItem),
        SmeltingRecipe.Slag.CODEC.optionalFieldOf("slag", SmeltingRecipe.Slag.EMPTY).forGetter(recipe -> recipe.slag),
        RoastingHazard.CODEC.optionalFieldOf("hazard", RoastingHazard.NONE).forGetter(recipe -> recipe.hazard),
        Codec.INT.optionalFieldOf("gas", 0).forGetter(recipe -> recipe.gas),
        DustKind.CODEC.optionalFieldOf("dust", DustKind.NONE).forGetter(recipe -> recipe.dustKind),
        Codec.INT.optionalFieldOf("dust_count", 8).forGetter(recipe -> recipe.dustCount)
    ).apply(instance, ConvertingRecipe::new));

    // StreamCodec.composite only goes up to six fields in this version, so the
    // recipe is written explicitly. Keep encode and decode in the same order.
    public static final StreamCodec<RegistryFriendlyByteBuf, ConvertingRecipe> STREAM_CODEC = StreamCodec.of(
        (buf, recipe) ->
        {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.ingredient);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.inputCount);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buf, recipe.flux);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.fluxCount);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.minAirTier);
            ByteBufCodecs.FLOAT.encode(buf, recipe.temperature);
            ByteBufCodecs.VAR_INT.encode(buf, recipe.time);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, recipe.resultItem);
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.slag.metal());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.slag.metalMb());
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.slag.source());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.slag.count());
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.hazard.getSerializedName());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.gas);
            ByteBufCodecs.STRING_UTF8.encode(buf, recipe.dustKind.getSerializedName());
            ByteBufCodecs.VAR_INT.encode(buf, recipe.dustCount);
        },
        buf -> new ConvertingRecipe(
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            Ingredient.CONTENTS_STREAM_CODEC.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ByteBufCodecs.FLOAT.decode(buf),
            ByteBufCodecs.VAR_INT.decode(buf),
            ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
            new SmeltingRecipe.Slag(
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf),
                ByteBufCodecs.STRING_UTF8.decode(buf),
                ByteBufCodecs.VAR_INT.decode(buf)
            ),
            RoastingHazard.fromName(ByteBufCodecs.STRING_UTF8.decode(buf)),
            ByteBufCodecs.VAR_INT.decode(buf),
            DustKind.fromName(ByteBufCodecs.STRING_UTF8.decode(buf)),
            ByteBufCodecs.VAR_INT.decode(buf)
        )
    );

    private final Ingredient ingredient;
    private final int inputCount;
    private final Ingredient flux;
    private final int fluxCount;
    private final int minAirTier;
    private final float temperature;
    private final int time;
    private final ItemStack resultItem;
    private final SmeltingRecipe.Slag slag;
    private final RoastingHazard hazard;
    private final int gas;
    private final DustKind dustKind;
    private final int dustCount;

    public ConvertingRecipe(Ingredient ingredient, int inputCount, Ingredient flux, int fluxCount,
                            int minAirTier, float temperature, int time, ItemStack resultItem,
                            SmeltingRecipe.Slag slag, RoastingHazard hazard, int gas,
                            DustKind dustKind, int dustCount)
    {
        this.ingredient = ingredient;
        this.inputCount = Math.max(1, inputCount);
        this.flux = flux == null ? Ingredient.EMPTY : flux;
        this.fluxCount = Math.max(0, fluxCount);
        this.minAirTier = Math.max(0, Math.min(2, minAirTier));
        this.temperature = Math.max(0f, temperature);
        this.time = Math.max(1, time);
        this.resultItem = resultItem == null ? ItemStack.EMPTY : resultItem;
        this.slag = slag == null ? SmeltingRecipe.Slag.EMPTY : slag;
        this.hazard = hazard == null ? RoastingHazard.NONE : hazard;
        this.gas = Math.max(0, gas);
        this.dustKind = dustKind == null ? DustKind.NONE : dustKind;
        this.dustCount = this.dustKind.isNone() ? 0 : Math.max(0, dustCount);
    }

    @Nullable
    public static ConvertingRecipe find(Level level, ItemStack stack)
    {
        if (level == null || stack.isEmpty())
        {
            return null;
        }
        return level.getRecipeManager()
            .getRecipeFor(ModRecipeTypes.CONVERTING.get(), new SingleRecipeInput(stack), level)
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

    public RoastingHazard getHazard()
    {
        return hazard;
    }

    public int getGas()
    {
        return gas;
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
        return dustCount > 0 && !dustKind.isNone();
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
        return ModRecipeSerializers.CONVERTING.get();
    }

    @Override
    public RecipeType<?> getType()
    {
        return ModRecipeTypes.CONVERTING.get();
    }
}
