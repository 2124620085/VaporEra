package com.vaporeora.vaporeoramod.content.breath;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Updates the safety lamp's colour from the block's local air band and makes
 * the light pulse while the band is anoxic.
 */
public class SafetyLampBlockEntity extends BlockEntity
{
    public SafetyLampBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SAFETY_LAMP.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final long time = level.getGameTime();
        if (time % 20 == 0)
        {
            updateAir();
        }
        updatePulse(time);
    }

    private void updateAir()
    {
        final BreathEnvironment environment = environmentAt();
        final BlockState state = getBlockState();
        if (state.hasProperty(SafetyLampBlock.AIR)
            && state.getValue(SafetyLampBlock.AIR) != environment.ordinal())
        {
            level.setBlock(worldPosition,
                state.setValue(SafetyLampBlock.AIR, environment.ordinal()), Block.UPDATE_ALL);
        }
    }

    private void updatePulse(long time)
    {
        final BlockState state = getBlockState();
        if (!state.hasProperty(SafetyLampBlock.AIR) || !state.hasProperty(SafetyLampBlock.PULSE))
        {
            return;
        }
        final boolean anoxic = state.getValue(SafetyLampBlock.AIR) == BreathEnvironment.ANOXIC.ordinal();
        final boolean pulse = anoxic && (time / 10) % 2 == 0;
        if (state.getValue(SafetyLampBlock.PULSE) != pulse)
        {
            level.setBlock(worldPosition,
                state.setValue(SafetyLampBlock.PULSE, pulse), Block.UPDATE_ALL);
        }
    }

    private BreathEnvironment environmentAt()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return BreathEnvironment.SAFE;
        }
        final OxygenTentBlockEntity tent = TentManager.tentAt(serverLevel, worldPosition);
        if (tent != null && tent.isSealed())
        {
            return tent.getBand();
        }
        if (serverLevel.canSeeSky(worldPosition))
        {
            return BreathEnvironment.SAFE;
        }
        if (AirSupplyRegistry.isSupplied(serverLevel, worldPosition))
        {
            return BreathEnvironment.SAFE;
        }
        final int y = worldPosition.getY();
        if (y >= Config.OXYGEN_THIN_START_Y.get())
        {
            return BreathEnvironment.SAFE;
        }
        if (y >= Config.OXYGEN_LOW_START_Y.get())
        {
            return BreathEnvironment.THIN;
        }
        if (y >= Config.OXYGEN_ANOXIC_START_Y.get())
        {
            return BreathEnvironment.LOW;
        }
        return BreathEnvironment.ANOXIC;
    }
}
