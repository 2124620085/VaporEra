package com.vaporeora.vaporeoramod.content.breath;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.smoke.AshCanBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Converts nearby ash-can fill into a breath penalty.
 *
 * At zero dust the effect is neutral. At a full can the configured maximum
 * breath penalty is applied (50% by default) and breath recovery drops to the
 * configured fraction (25% by default). Multiple cans use the fullest one.
 */
public final class AshCanAir
{
    public record Effect(float maxBreathMultiplier, float recoveryMultiplier)
    {
        public static final Effect NONE = new Effect(1.0F, 1.0F);
    }

    private AshCanAir()
    {
    }

    public static Effect effectFor(ServerPlayer player)
    {
        if (!Config.OXYGEN_ENABLED.get() || !BreathManager.appliesTo(player))
        {
            return Effect.NONE;
        }
        if ((player.isCreative() || player.isSpectator()) && !Config.OXYGEN_AFFECTS_CREATIVE.get())
        {
            return Effect.NONE;
        }

        final double radius = Math.max(0.0, Config.ASH_CAN_AIR_RADIUS.get());
        if (radius <= 0.0)
        {
            return Effect.NONE;
        }

        final int scan = Mth.ceil(radius);
        final BlockPos center = player.blockPosition();
        final double radiusSq = radius * radius;
        float maxFill = 0.0F;

        for (BlockPos pos : BlockPos.betweenClosed(
            center.offset(-scan, -scan, -scan), center.offset(scan, scan, scan)))
        {
            if (player.distanceToSqr(Vec3.atCenterOf(pos)) > radiusSq)
            {
                continue;
            }
            if (player.level().getBlockEntity(pos) instanceof AshCanBlockEntity can)
            {
                maxFill = Math.max(maxFill, can.getFillFraction());
            }
        }

        if (maxFill <= 0.0F)
        {
            return Effect.NONE;
        }

        final float maxPenalty = Mth.clamp(Config.ASH_CAN_MAX_BREATH_PENALTY.get().floatValue(), 0.0F, 1.0F);
        final float recoveryAtFull = Mth.clamp(Config.ASH_CAN_RECOVERY_AT_FULL.get().floatValue(), 0.0F, 1.0F);
        return new Effect(
            1.0F - maxFill * maxPenalty,
            1.0F - maxFill * (1.0F - recoveryAtFull));
    }
}
