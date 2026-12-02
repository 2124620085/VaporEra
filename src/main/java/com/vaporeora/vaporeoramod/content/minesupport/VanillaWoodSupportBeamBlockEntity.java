package com.vaporeora.vaporeoramod.content.minesupport;

import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Load/failure state for TFC's original wood horizontal support beams.
 *
 * <p>Those blocks have no block entity of their own, so a small Mixin attaches
 * this one to every TFC horizontal support. The intact wood beam only needs to
 * compute load and break the span; once broken, the span is replaced by the
 * mod's broken wooden beam blocks, which use {@link TieredSupportBeamBlockEntity}
 * for the 15-second warning, collapse decision and repair.</p>
 */
public class VanillaWoodSupportBeamBlockEntity extends BlockEntity
{
    private double load;
    private double capacity;
    private int span;
    private int graceTicks;
    private boolean initialized;
    private long disturbedUntil;

    public VanillaWoodSupportBeamBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.VANILLA_WOOD_SUPPORT_BEAM.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, VanillaWoodSupportBeamBlockEntity be)
    {
        if (level.isClientSide() || !Config.MINESUPPORT_ENABLED.get())
        {
            return;
        }
        if (!(state.getBlock() instanceof net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock)
            || state.getBlock() instanceof TieredSupportBeamBlock)
        {
            return;
        }
        if (!be.initialized)
        {
            be.initialized = true;
            be.graceTicks = Config.MINESUPPORT_GRACE_TICKS.get();
        }
        if (be.graceTicks > 0)
        {
            if (be.capacity <= 0 && be.isPlayerNear(level))
            {
                be.recalculate(level);
            }
            be.graceTicks--;
            be.setChanged();
            return;
        }
        if (!be.isPlayerNear(level))
        {
            return;
        }
        final int interval = Math.max(1, Config.MINESUPPORT_TICK_INTERVAL.get());
        if (level.getGameTime() % interval == 0)
        {
            be.recalculate(level);
        }
    }

    private boolean isPlayerNear(Level level)
    {
        final double range = Config.MINESUPPORT_PLAYER_RANGE.get();
        final double rangeSq = range * range;
        for (Player player : level.players())
        {
            if (player.distanceToSqr(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= rangeSq)
            {
                return true;
            }
        }
        return false;
    }

    private void recalculate(Level level)
    {
        final BlockState state = getBlockState();
        final List<BlockPos> spanPositions = MineSupportHelper.collectVanillaWoodSpan(level, worldPosition, state);
        span = spanPositions.size();
        load = MineSupportHelper.calculateLoad(level, spanPositions);
        capacity = MineSupportHelper.capacity(MineSupportTier.WOOD, span);
        final double ratio = capacity > 0 ? load / capacity : 0;
        if (ratio >= Config.MINESUPPORT_CRITICAL_RATIO.get() && level.getGameTime() % 60 == 0)
        {
            MineSupportHelper.playWarningEffects(level, worldPosition);
        }
        else if (ratio >= Config.MINESUPPORT_WARNING_RATIO.get() && level.getGameTime() % 120 == 0)
        {
            MineSupportHelper.playWarningEffects(level, worldPosition);
        }
        if (capacity > 0 && load > capacity && graceTicks <= 0)
        {
            MineSupportHelper.convertVanillaWoodSpan(level, worldPosition, true);
        }
        else
        {
            setChanged();
        }
    }

    public void setDisturbed(Level level, int ticks)
    {
        disturbedUntil = level.getGameTime() + Math.max(20, ticks);
        setChanged();
    }

    public void resetAfterRepair(int newGraceTicks)
    {
        load = 0;
        capacity = 0;
        span = 0;
        graceTicks = newGraceTicks;
        initialized = true;
        setChanged();
    }

    public double getLoad()
    {
        return load;
    }

    public double getCapacity()
    {
        return capacity;
    }

    public int getSpan()
    {
        return span;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putDouble("Load", load);
        tag.putDouble("Capacity", capacity);
        tag.putInt("Span", span);
        tag.putInt("GraceTicks", graceTicks);
        tag.putBoolean("Initialized", initialized);
        tag.putLong("DisturbedUntil", disturbedUntil);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        load = tag.getDouble("Load");
        capacity = tag.getDouble("Capacity");
        span = tag.getInt("Span");
        graceTicks = tag.getInt("GraceTicks");
        initialized = tag.getBoolean("Initialized");
        disturbedUntil = tag.getLong("DisturbedUntil");
    }
}
