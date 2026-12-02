package com.vaporeora.vaporeoramod.content.breath;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;

/**
 * Geometry of the 5x5x5 oxygen tent. The controller block sits on the ground
 * at the centre; the 3x3x3 interior rises above it and the shell is the outer
 * ring plus the roof. The floor is the existing ground, so no shell blocks are
 * placed below the controller.
 */
public final class TentLayout
{
    private TentLayout()
    {
    }

    public static List<BlockPos> shellPositions(BlockPos center, Direction facing)
    {
        final List<BlockPos> positions = new ArrayList<>(73);
        for (int dx = -2; dx <= 2; dx++)
        {
            for (int dz = -2; dz <= 2; dz++)
            {
                for (int dy = 0; dy <= 3; dy++)
                {
                    if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1 && dy <= 2)
                    {
                        continue;
                    }
                    positions.add(center.offset(dx, dy, dz));
                }
            }
        }
        return positions;
    }

    public static List<BlockPos> doorPositions(BlockPos center, Direction facing)
    {
        final int dx = facing.getStepX() * 2;
        final int dz = facing.getStepZ() * 2;
        return List.of(
            center.offset(dx, 0, dz),
            center.offset(dx, 1, dz)
        );
    }

    public static AABB interior(BlockPos center)
    {
        return new AABB(
            center.getX() - 1.0, center.getY(), center.getZ() - 1.0,
            center.getX() + 2.0, center.getY() + 3.0, center.getZ() + 2.0);
    }
}
