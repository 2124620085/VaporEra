package com.vaporeora.vaporeoramod.content.energy;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Infinite FE source for testing. It exposes an extractable storage on every
 * side and pushes a configurable amount into each adjacent energy storage so
 * both pull-based and push-based machines work.
 */
public class CreativeEnergyBlockEntity extends BlockEntity
{
    private final IEnergyStorage energy = new IEnergyStorage()
    {
        @Override
        public int receiveEnergy(int maxReceive, boolean simulate)
        {
            return 0;
        }

        @Override
        public int extractEnergy(int maxExtract, boolean simulate)
        {
            return Math.max(0, maxExtract);
        }

        @Override
        public int getEnergyStored()
        {
            return Integer.MAX_VALUE;
        }

        @Override
        public int getMaxEnergyStored()
        {
            return Integer.MAX_VALUE;
        }

        @Override
        public boolean canExtract()
        {
            return true;
        }

        @Override
        public boolean canReceive()
        {
            return false;
        }
    };

    public CreativeEnergyBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.CREATIVE_ENERGY.get(), pos, state);
    }

    public IEnergyStorage getEnergyStorage()
    {
        return energy;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, CreativeEnergyBlockEntity energy)
    {
        final int amount = Config.CREATIVE_ENERGY_PUSH_PER_TICK.get();
        for (Direction direction : Direction.values())
        {
            final IEnergyStorage target = level.getCapability(
                Capabilities.EnergyStorage.BLOCK,
                pos.relative(direction),
                direction.getOpposite()
            );
            if (target != null && target.canReceive())
            {
                target.receiveEnergy(amount, false);
            }
        }
    }
}
