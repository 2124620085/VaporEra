package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhousePortBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Walks the fertilizer pipe network from an emitter and returns the nearest
 * fertigation tank.
 *
 * The combined drip emitter is itself a pipe node, so the walk can start on
 * an emitter or on a regular pipe. The walk is type-based: adjacent pipe-like
 * blocks are queued, and a tank adjacent to any visited node is a source.
 * Rendered arms are only cosmetic, so a stale arm can never break the
 * functional network.
 */
public final class FertilizerNetwork
{
    /**
     * A liquid fertilizer source reachable through the pipe network. Smart
     * emitters iterate this list and pick a source per farmland; normal
     * emitters require every source to be the same kind.
     */
    public record Source(BlockPos pos, IFluidHandler handler, FluidStack fluid,
                         LiquidFertilizerKind kind, LiquidFertilizerProfile.Profile profile)
    {
    }

    /**
     * Collects every fertilizer source in the network. Empty tanks and
     * non-fertilizer fluids are ignored. The same tank exposed by both a
     * greenhouse port and its own block is only listed once.
     */
    public static List<Source> findSources(Level level, BlockPos start, int maxScan)
    {
        final List<Source> sources = new ArrayList<>();
        if (!isPipeNode(level.getBlockState(start)) && !hasAdjacentNode(level, start))
        {
            return sources;
        }

        final int cap = Math.max(1, maxScan);
        final Set<BlockPos> visited = new HashSet<>();
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start.immutable());

        int scanned = 0;
        while (!queue.isEmpty() && scanned < cap)
        {
            final BlockPos pos = queue.poll();
            if (!visited.add(pos))
            {
                continue;
            }
            final BlockState state = level.getBlockState(pos);
            if (!isPipeNode(state))
            {
                continue;
            }
            scanned++;

            // A greenhouse port exposes an outside tank through the block
            // fluid capability. Treat it as a fertigation source.
            if (state.getBlock() instanceof GreenhousePortBlock)
            {
                addSource(sources, pos.immutable(),
                    level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null));
            }

            for (Direction direction : Direction.values())
            {
                final BlockPos next = pos.relative(direction);
                if (!level.isLoaded(next))
                {
                    continue;
                }
                if (isPipeNode(level.getBlockState(next)))
                {
                    if (!visited.contains(next))
                    {
                        queue.add(next.immutable());
                    }
                }
                else if (direction.getAxis().isHorizontal()
                    && level.getBlockEntity(next) instanceof FertigationTankBlockEntity tank)
                {
                    addSource(sources, next.immutable(), tank.getTank());
                }
            }
        }
        return sources;
    }

    /**
     * Convenience for callers that only need one source position. Kept for
     * compatibility; the emitter uses {@link #findSources} so it can detect a
     * network with several different fertilizer types.
     */
    @Nullable
    public static BlockPos findTank(Level level, BlockPos start, int maxScan)
    {
        final List<Source> sources = findSources(level, start, maxScan);
        return sources.isEmpty() ? null : sources.get(0).pos();
    }

    private static void addSource(List<Source> sources, BlockPos pos, @Nullable IFluidHandler handler)
    {
        if (handler == null)
        {
            return;
        }
        for (Source source : sources)
        {
            if (source.handler() == handler)
            {
                return;
            }
        }
        final FluidStack fluid = handler.getFluidInTank(0);
        final LiquidFertilizerKind kind = LiquidFertilizerKind.forFluid(fluid.getFluid());
        final LiquidFertilizerProfile.Profile profile = LiquidFertilizerProfile.forStack(fluid);
        if (fluid.isEmpty() || kind == null || profile == null)
        {
            return;
        }
        sources.add(new Source(pos, handler, fluid.copy(), kind, profile));
    }

    /** True when the block is part of the functional pipe network. */
    public static boolean isPipeNode(BlockState state)
    {
        return state.getBlock() instanceof FertilizerPipeBlock
            || state.getBlock() instanceof DripEmitterBlock
            || state.getBlock() instanceof GreenhousePortBlock;
    }

    /** True when at least one horizontal neighbour is a pipe node or a tank. */
    public static boolean hasAdjacentNode(Level level, BlockPos pos)
    {
        for (Direction direction : Direction.values())
        {
            final BlockPos next = pos.relative(direction);
            if (!level.isLoaded(next))
            {
                continue;
            }
            if (isPipeNode(level.getBlockState(next)))
            {
                return true;
            }
            if (direction.getAxis().isHorizontal()
                && level.getBlockEntity(next) instanceof FertigationTankBlockEntity)
            {
                return true;
            }
        }
        return false;
    }

    private FertilizerNetwork() {}
}
