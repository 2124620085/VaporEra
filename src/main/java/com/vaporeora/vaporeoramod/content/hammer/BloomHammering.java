package com.vaporeora.vaporeoramod.content.hammer;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.client.particle.TFCParticles;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Shared "hit a bloom once" logic used by the manual hammer anvil, TFC anvils
 * and the mechanical hammer. The caller owns the slot and tool damage; this
 * class only advances the progress component and returns the drops.
 */
public final class BloomHammering
{
    public record Strike(ItemStack stack, List<ItemStack> outputs, boolean roundCompleted, int toolDamage)
    {
        public boolean consumed()
        {
            return stack.isEmpty();
        }
    }

    /**
     * Checks the anvil tier and, for hot-work recipes, the bloom's own
     * temperature. Cold recipes such as kiln briquettes leave both at zero.
     */
    public static boolean canUse(HammerAnvilRecipe recipe, ItemStack input, int anvilTier)
    {
        if (recipe.getMinAnvilTier() > anvilTier)
        {
            return false;
        }
        return recipe.getMinTemperature() <= 0f
            || HeatCapability.getTemperature(input) >= recipe.getMinTemperature();
    }

    public static Strike strike(ItemStack input, HammerAnvilRecipe recipe, RandomSource random)
    {
        final int rounds = Math.max(1, recipe.getRounds());
        final int hits = Math.max(1, recipe.getHits());

        BloomProgress progress = input.getOrDefault(ModDataComponents.BLOOM_PROGRESS, BloomProgress.EMPTY);
        if (progress.maxIntegrity() != rounds || progress.hitsPerRound() != hits || progress.integrity() <= 0)
        {
            progress = new BloomProgress(rounds, rounds, 0, hits);
        }

        final int hitProgress = progress.progress() + 1;
        if (hitProgress < hits)
        {
            final ItemStack updated = input.copy();
            updated.set(ModDataComponents.BLOOM_PROGRESS,
                new BloomProgress(progress.integrity(), rounds, hitProgress, hits));
            return new Strike(updated, List.of(), false, recipe.getToolDamage());
        }

        final List<ItemStack> outputs = new ArrayList<>();
        final ItemStack roundByproduct = recipe.getRoundByproduct();
        if (!roundByproduct.isEmpty() && random.nextFloat() < recipe.getRoundByproductChance())
        {
            outputs.add(roundByproduct);
        }

        final int remaining = progress.integrity() - 1;
        if (remaining > 0)
        {
            final ItemStack updated = input.copy();
            updated.set(ModDataComponents.BLOOM_PROGRESS,
                new BloomProgress(remaining, rounds, 0, hits));
            return new Strike(updated, outputs, true, recipe.getToolDamage());
        }

        final ItemStack result = recipe.getResult();
        if (!result.isEmpty())
        {
            final float inputTemperature = HeatCapability.getTemperature(input);
            if (inputTemperature > 0f)
            {
                HeatCapability.setTemperature(result,
                    Math.max(inputTemperature, HeatCapability.getTemperature(result)));
            }
            outputs.add(result);
        }

        final ItemStack bonus = recipe.getBonusResult();
        if (!bonus.isEmpty() && random.nextFloat() < recipe.getBonusChance())
        {
            outputs.add(bonus);
        }

        final ItemStack byproduct = recipe.getByproduct();
        if (!byproduct.isEmpty() && random.nextFloat() < recipe.getByproductChance())
        {
            outputs.add(byproduct);
        }

        return new Strike(ItemStack.EMPTY, outputs, true, recipe.getToolDamage());
    }

    /** TFC anvil hit sound plus sparks, for the manual VaporEora hammer anvil. */
    public static void playHitEffects(Level level, BlockPos pos)
    {
        level.playSound(null, pos, TFCSounds.ANVIL_HIT.get(), SoundSource.PLAYERS, 0.4f, 1.0f);
        spawnSparks(level, pos);
    }

    /** Same spark burst as TFC's AnvilBlockEntity#createForgingEffects. */
    public static void spawnSparks(Level level, BlockPos pos)
    {
        if (level instanceof ServerLevel server)
        {
            final double x = pos.getX() + Mth.nextDouble(level.random, 0.2, 0.8);
            final double z = pos.getZ() + Mth.nextDouble(level.random, 0.2, 0.8);
            final double y = pos.getY() + Mth.nextDouble(level.random, 0.8, 1.0);
            server.sendParticles(TFCParticles.SPARK.get(), x, y, z, 5, 0, 0, 0, 0.2f);
        }
    }

    private BloomHammering() {}
}
