package com.vaporeora.vaporeoramod.content.minesupport;

import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Server-side state for a tiered support beam.
 *
 * <p>Intact beams periodically recompute the roof load. The first overload
 * breaks the whole span. A broken span waits for a nearby collapse trigger,
 * then counts 15 seconds down before deciding between a TFC collapse, a medium
 * local collapse and a small local collapse.</p>
 */
public class TieredSupportBeamBlockEntity extends BlockEntity
{
    private double load;
    private double capacity;
    private int span;
    private int overloadCount;
    private int warningTicks;
    private int graceTicks;
    private long triggerPos = Long.MIN_VALUE;
    private long disturbedUntil;
    private int lastWarningSecond = -1;
    private boolean initialized;
    private String originalBlockId = "";

    public TieredSupportBeamBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SUPPORT_BEAM.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, TieredSupportBeamBlockEntity be)
    {
        if (level.isClientSide() || !Config.MINESUPPORT_ENABLED.get())
        {
            return;
        }
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block))
        {
            return;
        }
        if (!be.initialized)
        {
            be.initialized = true;
            be.graceTicks = Config.MINESUPPORT_GRACE_TICKS.get();
        }
        if (block.isBroken())
        {
            be.tickWarning(level, pos);
            return;
        }
        if (be.graceTicks > 0)
        {
            // Compute once during the grace period so inspection shows a real
            // load immediately. recalculate() will not break the beam while
            // graceTicks is still positive.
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
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block) || block.isBroken())
        {
            return;
        }
        final List<BlockPos> spanPositions = MineSupportHelper.collectSpan(level, worldPosition, state);
        span = spanPositions.size();
        load = MineSupportHelper.calculateLoad(level, spanPositions);
        capacity = MineSupportHelper.capacity(block.getTier(), span);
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
            breakSpan(level, state);
        }
        else
        {
            setChanged();
        }
    }

    private void breakSpan(Level level, BlockState state)
    {
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block) || block.isBroken())
        {
            return;
        }
        final List<BlockPos> spanPositions = MineSupportHelper.collectSpan(level, worldPosition, state);
        MineSupportHelper.convertSpan(level, worldPosition, true);
        for (BlockPos pos : spanPositions)
        {
            if (level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity be)
            {
                be.overloadCount = 1;
                be.warningTicks = 0;
                be.graceTicks = 0;
                be.triggerPos = Long.MIN_VALUE;
                be.lastWarningSecond = -1;
                be.setChanged();
            }
        }
        MineSupportHelper.playBreakEffects(level, worldPosition);
        MineSupportHelper.notifyNearby(level, worldPosition,
            Component.translatable("message.vaporeora.mine_support.break"));
    }

    public void startWarning(Level level, BlockPos trigger)
    {
        if (warningTicks > 0)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block) || !block.isBroken())
        {
            return;
        }
        warningTicks = Math.max(20, Config.MINESUPPORT_WARNING_TICKS.get());
        triggerPos = trigger.asLong();
        lastWarningSecond = -1;
        setChanged();
        MineSupportHelper.playWarningEffects(level, worldPosition);
        final int seconds = (warningTicks + 19) / 20;
        MineSupportHelper.notifyNearby(level, worldPosition,
            Component.translatable("message.vaporeora.mine_support.warning", seconds));
    }

    private void tickWarning(Level level, BlockPos pos)
    {
        if (warningTicks <= 0)
        {
            return;
        }
        warningTicks--;
        final int seconds = (warningTicks + 19) / 20;
        if (warningTicks % 40 == 0)
        {
            MineSupportHelper.playWarningEffects(level, pos);
        }
        if (seconds > 0 && seconds <= 5 && seconds != lastWarningSecond)
        {
            lastWarningSecond = seconds;
            MineSupportHelper.notifyNearby(level, pos,
                Component.translatable("message.vaporeora.mine_support.warning", seconds));
        }
        if (warningTicks <= 0)
        {
            resolveCollapse(level);
        }
        setChanged();
    }

    private void resolveCollapse(Level level)
    {
        final BlockPos focus = triggerPos == Long.MIN_VALUE ? worldPosition : BlockPos.of(triggerPos);
        final int intact = MineSupportHelper.countIntactSpans(level, focus,
            Config.MINESUPPORT_COUNT_RADIUS.get(),
            Config.MINESUPPORT_COUNT_VERTICAL.get(),
            Config.MINESUPPORT_COUNT_TFC_BEAMS.get());
        warningTicks = 0;
        triggerPos = Long.MIN_VALUE;
        lastWarningSecond = -1;
        setChanged();
        MineSupportHelper.resolveCollapse(level, worldPosition, intact);
    }

    /**
     * Initializes a broken wooden beam created from a vanilla TFC wood span.
     */
    public void setWoodBreakData(int span, double load, double capacity, String originalBlockId)
    {
        this.span = span;
        this.load = load;
        this.capacity = capacity;
        this.originalBlockId = originalBlockId == null ? "" : originalBlockId;
        this.overloadCount = 1;
        this.warningTicks = 0;
        this.graceTicks = 0;
        this.triggerPos = Long.MIN_VALUE;
        this.initialized = true;
        setChanged();
    }

    public String getOriginalBlockId()
    {
        return originalBlockId;
    }

    public void setDisturbed(Level level, int ticks)
    {
        disturbedUntil = level.getGameTime() + Math.max(20, ticks);
        setChanged();
    }

    public boolean isDisturbed(Level level)
    {
        return level.getGameTime() < disturbedUntil;
    }

    public long getDisturbedUntil()
    {
        return disturbedUntil;
    }

    public void copyFrom(TieredSupportBeamBlockEntity other)
    {
        load = other.load;
        capacity = other.capacity;
        span = other.span;
        overloadCount = other.overloadCount;
        warningTicks = other.warningTicks;
        graceTicks = other.graceTicks;
        triggerPos = other.triggerPos;
        disturbedUntil = other.disturbedUntil;
        lastWarningSecond = other.lastWarningSecond;
        initialized = other.initialized;
        originalBlockId = other.originalBlockId;
        setChanged();
    }

    public void resetAfterRepair(int newGraceTicks)
    {
        load = 0;
        capacity = 0;
        span = 0;
        overloadCount = 0;
        warningTicks = 0;
        graceTicks = newGraceTicks;
        triggerPos = Long.MIN_VALUE;
        lastWarningSecond = -1;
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

    public int getWarningTicks()
    {
        return warningTicks;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putDouble("Load", load);
        tag.putDouble("Capacity", capacity);
        tag.putInt("Span", span);
        tag.putInt("OverloadCount", overloadCount);
        tag.putInt("WarningTicks", warningTicks);
        tag.putInt("GraceTicks", graceTicks);
        tag.putLong("TriggerPos", triggerPos);
        tag.putLong("DisturbedUntil", disturbedUntil);
        tag.putInt("LastWarningSecond", lastWarningSecond);
        tag.putBoolean("Initialized", initialized);
        tag.putString("OriginalBlockId", originalBlockId);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        load = tag.getDouble("Load");
        capacity = tag.getDouble("Capacity");
        span = tag.getInt("Span");
        overloadCount = tag.getInt("OverloadCount");
        warningTicks = tag.getInt("WarningTicks");
        graceTicks = tag.getInt("GraceTicks");
        triggerPos = tag.contains("TriggerPos") ? tag.getLong("TriggerPos") : Long.MIN_VALUE;
        disturbedUntil = tag.getLong("DisturbedUntil");
        lastWarningSecond = tag.getInt("LastWarningSecond");
        initialized = tag.getBoolean("Initialized");
        originalBlockId = tag.getString("OriginalBlockId");
    }
}
