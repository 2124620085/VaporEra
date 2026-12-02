package com.vaporeora.vaporeoramod.content.breath;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side registry of deployed oxygen tents. Breath checks, the safety
 * lamp and shell-block breaking all use this to find the controller without
 * scanning the world.
 */
public final class TentManager
{
    private static final Map<ResourceKey<Level>, Map<BlockPos, OxygenTentBlockEntity>> TENTS = new HashMap<>();

    private TentManager()
    {
    }

    public static void register(ServerLevel level, OxygenTentBlockEntity tent)
    {
        TENTS.computeIfAbsent(level.dimension(), ignored -> new HashMap<>())
            .put(tent.getBlockPos(), tent);
    }

    public static void unregister(ServerLevel level, BlockPos pos)
    {
        final Map<BlockPos, OxygenTentBlockEntity> tents = TENTS.get(level.dimension());
        if (tents != null)
        {
            tents.remove(pos);
            if (tents.isEmpty())
            {
                TENTS.remove(level.dimension());
            }
        }
    }

    public static OxygenTentBlockEntity tentAt(ServerLevel level, Vec3 pos)
    {
        final Map<BlockPos, OxygenTentBlockEntity> tents = TENTS.get(level.dimension());
        if (tents == null || tents.isEmpty())
        {
            return null;
        }
        for (OxygenTentBlockEntity tent : tents.values())
        {
            if (!tent.isRemoved() && tent.isDeployed() && tent.contains(pos))
            {
                return tent;
            }
        }
        return null;
    }

    public static OxygenTentBlockEntity tentAt(ServerLevel level, BlockPos pos)
    {
        return tentAt(level, Vec3.atCenterOf(pos));
    }

    public static OxygenTentBlockEntity tentForShell(ServerLevel level, BlockPos pos)
    {
        final Map<BlockPos, OxygenTentBlockEntity> tents = TENTS.get(level.dimension());
        if (tents == null || tents.isEmpty())
        {
            return null;
        }
        for (OxygenTentBlockEntity tent : tents.values())
        {
            if (!tent.isRemoved() && tent.isDeployed() && tent.isShellPosition(pos))
            {
                return tent;
            }
        }
        return null;
    }

    public static boolean isInsideSealedTent(Player player)
    {
        if (!(player.level() instanceof ServerLevel level))
        {
            return false;
        }
        final OxygenTentBlockEntity tent = tentAt(level, player.position());
        return tent != null && tent.isSealed();
    }

    public static void clearAll()
    {
        TENTS.clear();
    }
}
