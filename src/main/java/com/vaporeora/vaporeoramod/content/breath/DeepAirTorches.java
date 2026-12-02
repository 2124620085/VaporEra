package com.vaporeora.vaporeoramod.content.breath;

import java.util.function.BiConsumer;

import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.common.blockentities.TFCBlockEntities;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.config.TFCConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Makes TFC torches react to deep air. Thin air slowly accelerates the normal
 * TFC burn-out counter, low oxygen accelerates it hard, and anoxic air (or a
 * toxic cloud, which the breath system treats as anoxic) snuffs the torch out
 * immediately. Torches near open sky or a working vent are in a SAFE band and
 * are left alone.
 * <p>
 * The scan is player-centric on purpose: it only touches torches near a
 * player, so a server never walks every loaded chunk every second.
 */
public final class DeepAirTorches
{
    private DeepAirTorches()
    {
    }

    public static void tick(ServerPlayer player, BreathEnvironment environment)
    {
        if (!Config.OXYGEN_TORCH_EFFECTS_ENABLED.get() || environment == BreathEnvironment.SAFE)
        {
            return;
        }

        if (environment == BreathEnvironment.ANOXIC)
        {
            if (!Config.OXYGEN_TORCH_ANOXIC_EXTINGUISH.get())
            {
                return;
            }
            forEachTorch(player, (pos, state) -> extinguish(player.serverLevel(), pos, state));
            return;
        }

        // Thin / low oxygen: accelerate TFC's own burn-out counter instead of
        // inventing a second timer. Existing torch age counts normally.
        final int torchTicks = TFCConfig.SERVER.torchTicks.get();
        if (torchTicks <= 0)
        {
            return;
        }
        final int targetSeconds = environment == BreathEnvironment.THIN
            ? Config.OXYGEN_TORCH_THIN_BURN_SECONDS.get()
            : Config.OXYGEN_TORCH_LOW_BURN_SECONDS.get();
        if (targetSeconds <= 0)
        {
            return;
        }

        // Normal TFC time already advances 20 counter ticks per second.
        final long extraPerSecond = Math.max(1L,
            Math.round((double) torchTicks / targetSeconds) - 20L);
        final ServerLevel level = player.serverLevel();
        forEachTorch(player, (pos, state) ->
            level.getBlockEntity(pos, TFCBlockEntities.TICK_COUNTER.get()).ifPresent(counter ->
            {
                counter.increaseCounter(extraPerSecond);
                if (counter.getTicksSinceUpdate() >= torchTicks)
                {
                    extinguish(level, pos, state);
                }
            }));
    }

    private static void forEachTorch(ServerPlayer player, BiConsumer<BlockPos, BlockState> action)
    {
        final ServerLevel level = player.serverLevel();
        final BlockPos center = player.blockPosition();
        final int radius = Math.max(1, Config.OXYGEN_TORCH_SCAN_RADIUS.get());
        final int height = Math.max(1, Config.OXYGEN_TORCH_SCAN_HEIGHT.get());
        final BlockPos from = center.offset(-radius, -height, -radius);
        final BlockPos to = center.offset(radius, height, radius);
        for (BlockPos pos : BlockPos.betweenClosed(from, to))
        {
            final BlockState state = level.getBlockState(pos);
            if (state.is(TFCBlocks.TORCH.get()) || state.is(TFCBlocks.WALL_TORCH.get()))
            {
                action.accept(pos.immutable(), state);
            }
        }
    }

    private static void extinguish(ServerLevel level, BlockPos pos, BlockState state)
    {
        final BlockState dead;
        if (state.is(TFCBlocks.WALL_TORCH.get()))
        {
            dead = TFCBlocks.DEAD_WALL_TORCH.get().withPropertiesOf(state);
        }
        else
        {
            dead = TFCBlocks.DEAD_TORCH.get().defaultBlockState();
        }

        level.setBlockAndUpdate(pos, dead);
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH,
            SoundSource.BLOCKS, 0.5F, 0.9F + level.random.nextFloat() * 0.2F);
        level.sendParticles(ParticleTypes.SMOKE,
            pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
            5, 0.12, 0.12, 0.12, 0.01);
    }
}
