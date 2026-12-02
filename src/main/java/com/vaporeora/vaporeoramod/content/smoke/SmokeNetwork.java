package com.vaporeora.vaporeoramod.content.smoke;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Connectivity for the smoke exhaust network.
 *
 * The network is made of smoke pipes, dust settling chambers and smoke vents
 * connected face to face. Gas does not travel block by block; the furnace asks
 * this class for the nearest reachable outlets and the vent receives the whole
 * puff. That keeps the network stateless and cheap enough to scan once per
 * second.
 *
 * A valid network needs a vent and, by default, at least one dust settling
 * chamber. The chamber is the point where future flue dust will be collected;
 * without it the furnace keeps its old local toxic cloud.
 */
public final class SmokeNetwork
{
    private SmokeNetwork()
    {
    }

    /**
     * Nearest reachable vent and settling chamber. Both are null when the
     * network does not contain that kind of block.
     */
    public record Network(@Nullable BlockPos vent, @Nullable BlockPos chamber)
    {
        public static final Network EMPTY = new Network(null, null);

        public boolean hasVent()
        {
            return vent != null;
        }

        public boolean hasChamber()
        {
            return chamber != null;
        }
    }

    public static boolean isSmokePart(BlockState state)
    {
        return state.is(ModBlocks.SMOKE_PIPE.get())
            || state.is(ModBlocks.SMOKE_VENT.get())
            || state.is(ModBlocks.SMOKE_DUST_CHAMBER.get());
    }

    /**
     * Breadth-first search from every pipe/vent/chamber touching the furnace.
     * The first vent and the first chamber found are the nearest ones because
     * BFS visits by distance. The search stops once both have been found.
     */
    public static Network findNetwork(Level level, List<BlockPos> starts)
    {
        final int maxScan = Math.max(1, Config.SMOKE_PIPE_MAX_SCAN.get());
        final Set<BlockPos> visited = new HashSet<>();
        final ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        for (BlockPos start : starts)
        {
            if (isSmokePart(level.getBlockState(start)))
            {
                queue.add(start.immutable());
            }
        }

        BlockPos vent = null;
        BlockPos chamber = null;

        int scanned = 0;
        while (!queue.isEmpty() && scanned < maxScan)
        {
            final BlockPos pos = queue.poll();
            if (!visited.add(pos))
            {
                continue;
            }
            scanned++;

            final BlockState state = level.getBlockState(pos);
            if (vent == null && state.is(ModBlocks.SMOKE_VENT.get()))
            {
                vent = pos;
            }
            if (chamber == null && state.is(ModBlocks.SMOKE_DUST_CHAMBER.get()))
            {
                chamber = pos;
            }
            if (vent != null && chamber != null)
            {
                break;
            }

            for (Direction direction : Direction.values())
            {
                final BlockPos next = pos.relative(direction);
                if (!visited.contains(next) && isSmokePart(level.getBlockState(next)))
                {
                    queue.add(next);
                }
            }
        }
        return new Network(vent, chamber);
    }

    /**
     * Convenience for callers that only care whether the fume can reach a vent.
     */
    @Nullable
    public static BlockPos findNearestVent(Level level, List<BlockPos> starts)
    {
        return findNetwork(level, starts).vent();
    }
}
