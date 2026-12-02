package com.vaporeora.vaporeoramod.content.toxic;

import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.registry.ModMobEffects;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;

/**
 * Shared symptom handling for the furnace and for medicine. Keeping it in one
 * place means a cure always removes the same effects the furnace applies.
 */
public final class ToxinSymptoms
{
    private ToxinSymptoms()
    {
    }

    private static final int ARSENIC_HUNGER_DURATION_FACTOR = 9;
    private static final int ARSENIC_WEAKNESS_DURATION_FACTOR = 6;

    private static List<Holder<MobEffect>> effects(RoastingHazard hazard)
    {
        return switch (hazard)
        {
            case SULFUR_DIOXIDE -> List.of(MobEffects.CONFUSION, MobEffects.WEAKNESS);
            case ARSENIC -> List.of(ModMobEffects.ARSENIC_POISONING, MobEffects.HUNGER, MobEffects.WEAKNESS);
            case ZINC_FUME -> List.of(MobEffects.CONFUSION, MobEffects.DIG_SLOWDOWN, MobEffects.WEAKNESS);
            case CARBON_MONOXIDE -> List.of(MobEffects.CONFUSION, MobEffects.BLINDNESS, MobEffects.MOVEMENT_SLOWDOWN);
            default -> List.of();
        };
    }

    /**
     * Applies the acute effects once the accumulated dose reaches its threshold.
     * Shared by the roasting furnace and the smoke vent so both sources use the
     * same symptoms, durations and death messages.
     */
    public static void applyAcute(ServerPlayer player, RoastingHazard hazard)
    {
        final int duration = Math.max(20, (int) Math.round(
            Config.ROASTING_FURNACE_HAZARD_DURATION_TICKS.get() * hazard.symptomDurationMultiplier()));

        switch (hazard)
        {
            case SULFUR_DIOXIDE ->
            {
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration / 2, 0));
            }
            case ARSENIC ->
            {
                player.addEffect(new MobEffectInstance(ModMobEffects.ARSENIC_POISONING, duration, 0));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER,
                    duration * ARSENIC_HUNGER_DURATION_FACTOR, 0));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                    duration * ARSENIC_WEAKNESS_DURATION_FACTOR, 0));
            }
            case ZINC_FUME ->
            {
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0));
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, duration, 0));
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, duration, 0));
            }
            case CARBON_MONOXIDE ->
            {
                player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, duration, 0));
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, duration / 2, 0));
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 0));
            }
            default ->
            {
            }
        }

        // The marker lasts until the longest symptom effect expires; arsenic's
        // lingering hunger is twice the base duration.
        ToxinExposureManager.markSymptoms(player, hazard,
            hazard == RoastingHazard.ARSENIC ? duration * 2 : duration);
        player.displayClientMessage(Component.translatable(hazard.symptomMessageKey()), true);
    }

    public static void clearAcuteEffects(Player player, RoastingHazard hazard)
    {
        for (Holder<MobEffect> effect : effects(hazard))
        {
            player.removeEffect(effect);
        }
    }

    /**
     * Relief does not remove the poison; it removes the most disruptive short
     * symptom (nausea) and halves the remaining weakness/hunger duration.
     */
    public static void relieve(Player player, RoastingHazard hazard)
    {
        switch (hazard)
        {
            case SULFUR_DIOXIDE ->
            {
                player.removeEffect(MobEffects.CONFUSION);
                halveRemaining(player, MobEffects.WEAKNESS);
            }
            case ARSENIC ->
            {
                halveRemaining(player, ModMobEffects.ARSENIC_POISONING);
                halveRemaining(player, MobEffects.HUNGER);
                halveRemaining(player, MobEffects.WEAKNESS);
            }
            case ZINC_FUME ->
            {
                halveRemaining(player, MobEffects.CONFUSION);
                halveRemaining(player, MobEffects.DIG_SLOWDOWN);
                halveRemaining(player, MobEffects.WEAKNESS);
            }
            case CARBON_MONOXIDE ->
            {
                halveRemaining(player, MobEffects.CONFUSION);
                halveRemaining(player, MobEffects.BLINDNESS);
                halveRemaining(player, MobEffects.MOVEMENT_SLOWDOWN);
            }
            default ->
            {
            }
        }
    }

    private static void halveRemaining(Player player, Holder<MobEffect> effect)
    {
        final MobEffectInstance instance = player.getEffect(effect);
        if (instance == null || instance.getDuration() <= 20)
        {
            return;
        }
        player.removeEffect(effect);
        player.addEffect(new MobEffectInstance(effect, instance.getDuration() / 2, instance.getAmplifier()));
    }

    /**
     * Chronic effects are intentionally light: a cough message, then very
     * short weakness/fatigue pulses at higher stages. No max-health or
     * movement penalties.
     */
    public static void applyChronic(ServerPlayer player, ToxinData data)
    {
        final long ticks = player.tickCount;
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            final int stage = data.getStage(hazard);
            if (stage <= 0)
            {
                continue;
            }

            final int interval = stage >= 3 ? 1800 : 2400;
            if (ticks % interval != 0)
            {
                continue;
            }

            player.displayClientMessage(
                Component.translatable("message.vaporeora.chronic.cough." + hazard.getSerializedName()), true);

            if (stage >= 2)
            {
                player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, stage >= 3 ? 60 : 40, 0));
            }
            if (stage >= 3)
            {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 40, 0));
                player.addEffect(new MobEffectInstance(MobEffects.HUNGER, 100, 0));
            }
        }
    }
}
