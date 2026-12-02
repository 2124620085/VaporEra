package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

/**
 * Small shared helpers for the two butchering paths (ground carcass and
 * butcher's block): Strength-scaled knife progress and the occasional red
 * blood burst.
 */
public final class Butchering
{
    private static final Vector3f BLOOD_COLOR = new Vector3f(0.55f, 0.06f, 0.06f);

    /**
     * Strength adds 50% progress per level by default. Creative/other effects
     * are intentionally not considered; only the vanilla Strength amplifier
     * matters here.
     */
    public static int efficiency(Player player, int base)
    {
        final var effect = player.getEffect(MobEffects.DAMAGE_BOOST);
        final int level = effect == null ? 0 : effect.getAmplifier() + 1;
        if (level <= 0)
        {
            return Math.max(1, base);
        }

        final float multiplier = 1.0f + Config.CARCASS_STRENGTH_BONUS_PER_LEVEL.get().floatValue() * level;
        return Math.max(1, Math.round(base * multiplier));
    }

    /** Rare red dust burst above the cutting surface. */
    public static void spawnBloodParticles(ServerLevel level, BlockPos pos)
    {
        if (level.random.nextDouble() >= Config.CARCASS_BLOOD_PARTICLE_CHANCE.get())
        {
            return;
        }

        level.sendParticles(new DustParticleOptions(BLOOD_COLOR, 0.8f),
            pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
            4, 0.25, 0.2, 0.25, 0.01);
    }

    private Butchering() {}
}
