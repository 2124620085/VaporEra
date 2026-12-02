package com.vaporeora.vaporeoramod.content.animal;

import net.dries007.tfc.common.blockentities.BarrelBlockEntity;
import net.dries007.tfc.common.blocks.devices.SealableDeviceBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Shared barrel reading and quench feedback for the knife and tool handlers.
 */
public final class BarrelQuenchHelper
{
    public static final long HOLD_TIMEOUT_TICKS = 20;

    @Nullable
    public static KnifeQuenchMedium mediumInBarrel(Level level, BlockPos pos)
    {
        if (!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel))
        {
            return null;
        }

        final BlockState state = level.getBlockState(pos);
        if (state.getValue(SealableDeviceBlock.SEALED))
        {
            return null;
        }

        // The unsided handler exposes the tank directly; sided handlers can be
        // fill-only or drain-only wrappers depending on barrel orientation.
        IFluidHandler handler = barrel.getSidedFluidInventory(null);
        if (handler == null)
        {
            handler = barrel.getSidedFluidInventory(Direction.UP);
        }
        if (handler == null)
        {
            return null;
        }

        for (int tank = 0; tank < handler.getTanks(); tank++)
        {
            final FluidStack fluid = handler.getFluidInTank(tank);
            final KnifeQuenchMedium medium = KnifeQuenchMedium.fromFluid(fluid);
            if (medium != null)
            {
                return medium;
            }
        }
        return null;
    }

    public static void playCoolingEffects(Level level, BlockPos pos, KnifeQuenchMedium medium)
    {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
            0.3f, medium.trait() == KnifeTrait.CUTTING ? 0.9f : 0.6f);
        if (level instanceof ServerLevel serverLevel)
        {
            final ParticleOptions particle = medium.particle();
            serverLevel.sendParticles(particle,
                pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                3, 0.2, 0.15, 0.2, 0.01);
        }
    }

    public static void playCompletionEffects(Level level, BlockPos pos, KnifeQuenchMedium medium)
    {
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS,
            0.9f, medium.trait() == KnifeTrait.CUTTING ? 0.7f : 0.5f);
        if (level instanceof ServerLevel serverLevel)
        {
            serverLevel.sendParticles(medium.particle(),
                pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                12, 0.25, 0.2, 0.25, 0.02);
        }
    }

    private BarrelQuenchHelper() {}
}
