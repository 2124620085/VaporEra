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
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Hammer-anvil recipe.
 *
 * <p>Older recipes are one-hit: {@code hits=1}, {@code rounds=1}, and the
 * result/byproduct appear immediately. Bloom-like recipes can set
 * {@code hits}/{@code rounds}; each completed round consumes one integrity
 * point, may drop a round byproduct (slag), and only the last round produces
 * the main result. Hot-work recipes may also set {@code min_temperature} and
 * {@code min_anvil_tier}; the sponge-iron shortcuts use 921 C and a tier 2
 * anvil. The same recipe works on TFC anvils, the VaporEora hammer anvil and
 * the mechanical hammer because progress lives on the item stack.</p>
 */
public class HammerAnvilRecipe implements Recipe<HammerAnvilInput>
{
    /** Slag produced by one hammering round. Built from data so it can carry metal NBT. */
    public record RoundSlag(String metal, int metalMb, String source)
    {
        public static final RoundSlag EMPTY = new RoundSlag("", 0, "");

        public static final Codec<RoundSlag> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.optionalFieldOf("metal", "").forGetter(RoundSlag::metal),
            Codec.INT.optionalFieldOf("metal_mb", 0).forGetter(RoundSlag::metalMb),
            Codec.STRING.optionalFieldOf("source", "").forGetter(RoundSlag::source)
        ).apply(instance, RoundSlag::new));

        public boolean isEmpty()
        {
            return metal.isEmpty() && metalMb <= 0 && source.isEmpty();
        }
    }

    public static final MapCodec<HammerAnvilRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        Ingredient.CODEC.fieldOf("input").forGetter(recipe -> recipe.input),
        Ingredient.CODEC.fieldOf("tool").forGetter(recipe -> recipe.tool),
        ItemStack.CODEC.fieldOf("result").forGetter(recipe -> recipe.result),
        ItemStack.CODEC.optionalFieldOf("bonus_result", ItemStack.EMPTY).forGetter(recipe -> recipe.bonusResult),
        Codec.FLOAT.optionalFieldOf("bonus_chance", 0f).forGetter(recipe -> recipe.bonusChance),
        ItemStack.CODEC.optionalFieldOf("byproduct", ItemStack.EMPTY).forGetter(recipe -> recipe.byproduct),
        Codec.FLOAT.optionalFieldOf("byproduct_chance", 1f).forGetter(recipe -> recipe.byproductChance),
        Codec.INT.optionalFieldOf("tool_damage", 1).forGetter(recipe -> recipe.toolDamage),
        Codec.INT.optionalFieldOf("hits", 1).forGetter(recipe -> recipe.hits),
        Codec.INT.optionalFieldOf("rounds", 1).forGetter(recipe -> recipe.rounds),
        ItemStack.CODEC.optionalFieldOf("round_byproduct", ItemStack.EMPTY).forGetter(recipe -> recipe.roundByproduct),
        Codec.FLOAT.optionalFieldOf("round_byproduct_chance", 1f).forGetter(recipe -> recipe.roundByproductChance),
        RoundSlag.CODEC.optionalFieldOf("round_slag", RoundSlag.EMPTY).forGetter(recipe -> recipe.roundSlag),
        Codec.FLOAT.optionalFieldOf("min_temperature", 0f).forGetter(recipe -> recipe.minTemperature),
        Codec.INT.optionalFieldOf("min_anvil_tier", 0).forGetter(recipe -> recipe.minAnvilTier)
    ).apply(instance, HammerAnvilRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, HammerAnvilRecipe> STREAM_CODEC = StreamCodec.of(
        (buffer, recipe) ->
        {
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.input);
            Ingredient.CONTENTS_STREAM_CODEC.encode(buffer, recipe.tool);
            ItemStack.STREAM_CODEC.encode(buffer, recipe.result);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.bonusResult);
            buffer.writeFloat(recipe.bonusChance);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.byproduct);
            buffer.writeFloat(recipe.byproductChance);
            buffer.writeVarInt(recipe.toolDamage);
            buffer.writeVarInt(recipe.hits);
            buffer.writeVarInt(recipe.rounds);
            ItemStack.OPTIONAL_STREAM_CODEC.encode(buffer, recipe.getRoundByproduct());
            buffer.writeFloat(recipe.roundByproductChance);
            buffer.writeFloat(recipe.minTemperature);
            buffer.writeVarInt(recipe.minAnvilTier);
        },
        buffer -> new HammerAnvilRecipe(
            Ingredient.CONTENTS_STREAM_CODEC.decode(buffer),
            Ingredient.CONTENTS_STREAM_CODEC.decode(buffer),
            ItemStack.STREAM_CODEC.decode(buffer),
            ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
            buffer.readFloat(),
            ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
            buffer.readFloat(),
            buffer.readVarInt(),
            buffer.readVarInt(),
            buffer.readVarInt(),
            ItemStack.OPTIONAL_STREAM_CODEC.decode(buffer),
            buffer.readFloat(),
            RoundSlag.EMPTY,
            buffer.readFloat(),
            buffer.readVarInt()
        )
    );

    private final Ingredient input;
    private final Ingredient tool;
    private final ItemStack result;
    private final ItemStack bonusResult;
    private final float bonusChance;
    private final ItemStack byproduct;
    private final float byproductChance;
    private final int toolDamage;
    private final int hits;
    private final int rounds;
    private final ItemStack roundByproduct;
    private final float roundByproductChance;
    private final RoundSlag roundSlag;
    private final float minTemperature;
    private final int minAnvilTier;

    public HammerAnvilRecipe(Ingredient input, Ingredient tool, ItemStack result, ItemStack bonusResult, float bonusChance,
                             ItemStack byproduct, float byproductChance, int toolDamage, int hits, int rounds,
                             ItemStack roundByproduct, float roundByproductChance, RoundSlag roundSlag,
                             float minTemperature, int minAnvilTier)
    {
        this.input = input;
        this.tool = tool;
        this.result = result;
        this.bonusResult = bonusResult;
        this.bonusChance = Math.max(0f, Math.min(1f, bonusChance));
        this.byproduct = byproduct;
        this.byproductChance = Math.max(0f, Math.min(1f, byproductChance));
        this.toolDamage = Math.max(0, toolDamage);
        this.hits = Math.max(1, hits);
        this.rounds = Math.max(1, rounds);
        this.roundByproduct = roundByproduct == null ? ItemStack.EMPTY : roundByproduct;
        this.roundByproductChance = Math.max(0f, Math.min(1f, roundByproductChance));
        this.roundSlag = roundSlag == null ? RoundSlag.EMPTY : roundSlag;
        this.minTemperature = Math.max(0f, minTemperature);
        this.minAnvilTier = Math.max(0, minAnvilTier);
    }

    @Nullable
    public static HammerAnvilRecipe find(Level level, ItemStack input, ItemStack tool)
    {
        if (level == null || input.isEmpty() || tool.isEmpty())
        {
            return null;
        }
        return level.getRecipeManager()
            .getRecipeFor(ModRecipeTypes.HAMMER_ANVIL.get(), new HammerAnvilInput(input, tool), level)
            .map(RecipeHolder::value)
            .orElse(null);
    }

    public ItemStack getResult()
    {
        return result.copy();
    }

    public ItemStack getBonusResult()
    {
        return bonusResult.copy();
    }

    public float getBonusChance()
    {
        return bonusChance;
    }

    public ItemStack getByproduct()
    {
        return byproduct.copy();
    }

    public float getByproductChance()
    {
        return byproductChance;
    }

    public int getToolDamage()
    {
        return toolDamage;
    }

    public int getHits()
    {
        return hits;
    }

    public int getRounds()
    {
        return rounds;
    }

    public boolean isMultiRound()
    {
        return rounds > 1 || hits > 1;
    }

    public ItemStack getRoundByproduct()
    {
        if (!roundSlag.isEmpty())
        {
            return SmelterSlagItem.create(roundSlag.metal(), roundSlag.metalMb(), roundSlag.source());
        }
        return roundByproduct.copy();
    }

    public float getRoundByproductChance()
    {
        return roundByproductChance;
    }

    public float getMinTemperature()
    {
        return minTemperature;
    }

    public int getMinAnvilTier()
    {
        return minAnvilTier;
    }

    @Override
    public boolean matches(HammerAnvilInput input, Level level)
    {
        return this.input.test(input.input()) && this.tool.test(input.tool());
    }

    @Override
    public ItemStack assemble(HammerAnvilInput input, HolderLookup.Provider registries)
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
        ingredients.add(input);
        ingredients.add(tool);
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
        return ModRecipeSerializers.HAMMER_ANVIL.get();
    }

    @Override
    public RecipeType<?> getType()
    {
        return ModRecipeTypes.HAMMER_ANVIL.get();
    }
}
