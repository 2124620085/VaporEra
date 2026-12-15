package com.vaporeora.vaporeoramod.content.breath;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.network.BreathStatusPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Owns the shared reserve during a dive and until surface recovery ends. */
final class DiveState
{
    private static final Map<UUID, DiveState> ACTIVE = new HashMap<>();
    private AshCanAir.Effect ash;
    private boolean wasSubmerged;
    private int emptyTicks;
    private float prepaid;

    static boolean submerged(net.minecraft.world.entity.player.Player player)
    {
        return player.isEyeInFluid(FluidTags.WATER);
    }

    static void clear(UUID id) { ACTIVE.remove(id); }
    static void clearAll() { ACTIVE.clear(); }

    /** True skips the slower land update, including on the final recovery tick. */
    static boolean tick(ServerPlayer player)
    {
        final UUID id = player.getUUID();
        final boolean submerged = submerged(player);
        if (!submerged && !ACTIVE.containsKey(id)) return false;
        if (!BreathManager.isActiveFor(player) || ((player.isCreative() || player.isSpectator())
            && !Config.OXYGEN_AFFECTS_CREATIVE.get()))
        {
            clear(id);
            return false;
        }
        final BreathEnvironment air = BreathManager.environmentFor(player);
        if (!submerged && air != BreathEnvironment.SAFE)
        {
            clear(id);
            PacketDistributor.sendToPlayer(player, BreathStatusPacket.of(player));
            return false;
        }
        ACTIVE.computeIfAbsent(id, ignored -> new DiveState()).update(player, submerged, air);
        return true;
    }

    private void update(ServerPlayer player, boolean submerged, BreathEnvironment air)
    {
        final boolean second = player.tickCount % 20 == 0;
        if (ash == null || second) ash = AshCanAir.effectFor(player);
        final float max = Math.max(1, Config.BREATH_MAX.get() * ash.maxBreathMultiplier());
        final BreathData data = BreathData.get(player);
        final ItemStack mask = BreathManager.findRespirator(player);
        final float cost = submerged ? consume(mask, (float) (max / (20 * Config.OXYGEN_UNDERWATER_SECONDS.get()))) : 0;
        final float recovery = submerged ? Config.OXYGEN_RECOVERY_PER_SECOND.get().floatValue() / 20 : max / 75;
        final float oxygen = advance(Mth.clamp(data.getOxygen(max), 0, max), max, submerged, cost,
            recovery * ash.recoveryMultiplier());
        data.setOxygen(oxygen);
        data.setGraceUntil(0);
        data.setLastDamage(0);
        data.setLastEnvironment(air.ordinal());
        if (damageDue()) player.hurt(player.damageSources().drown(), 2.0F);
        final boolean fresh = !submerged && BreathManager.isFreshAir(player);
        if (second)
        {
            BreathManager.refillUnequippedRespirators(player, fresh);
            DeepAirTorches.tick(player, air);
        }
        final boolean done = !submerged && oxygen >= max;
        if (done || wasSubmerged != submerged || player.tickCount % 4 == 0)
        {
            PacketDistributor.sendToPlayer(player, BreathStatusPacket.snapshot(oxygen, max, air, fresh, mask, !done));
        }
        wasSubmerged = submerged;
        if (done) clear(player.getUUID());
    }

    // Carry fractional supply because the mask stores whole units only.
    private float consume(ItemStack mask, float cost)
    {
        final int air = RespiratorItem.getAir(mask);
        final int used = Math.min(air, Math.max(0, (int) Math.ceil(cost - prepaid)));
        if (used > 0) RespiratorItem.setAir(mask, air - used);
        prepaid += used;
        final float supplied = Math.min(cost, prepaid);
        prepaid -= supplied;
        return cost - supplied;
    }

    float advance(float oxygen, float max, boolean submerged, float cost, float recovery)
    {
        if (!submerged || cost <= 0)
        {
            emptyTicks = 0;
            return Math.min(max, oxygen + recovery);
        }
        emptyTicks = oxygen > 0 ? 0 : emptyTicks + 1;
        return Math.max(0, oxygen - cost);
    }

    boolean damageDue()
    {
        return emptyTicks > 0 && emptyTicks % 20 == 0;
    }
}
