package com.vaporeora.vaporeoramod.content.agriculture.pond;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.phys.AABB;

/** One unobstructed swimming area, derived from the scan and never persisted. */
public record PondFishView(PondFishSpecies species, int count, BlockPos min, BlockPos max, BlockPos start, BlockPos end)
{
    static PondFishView find(Level level, PondScan pond, PondFishStock fish)
    {
        if (fish == null || fish.nursery || pond.condition() != PondScan.Condition.READY
            || pond.water() != fish.species.water()) return null;
        final BlockPos min = pond.min();
        final BlockPos max = pond.max();
        final int width = max.getX() - min.getX() + 1;
        final int length = max.getZ() - min.getZ() + 1;
        // Largest rectangle of source water. Prefer the upper layer on ties.
        int best = 0;
        PondFishView view = null;
        for (int y = max.getY(); y >= min.getY() && best < width * length; y--)
        {
            final int[] runs = new int[width];
            for (int z = min.getZ(); z <= max.getZ(); z++)
            {
                for (int x = 0; x < width; x++)
                {
                    final BlockPos cell = new BlockPos(min.getX() + x, y, z);
                    runs[x] = pond.cells().contains(cell) && canSwim(level, cell, fish.species) ? runs[x] + 1 : 0;
                    int depth = runs[x];
                    for (int left = x; left >= 0 && depth > 0; left--)
                    {
                        depth = Math.min(depth, runs[left]);
                        final int area = depth * (x - left + 1);
                        if (area <= best) continue;
                        best = area;
                        final BlockPos start = new BlockPos(min.getX() + left, y, z - depth + 1);
                        view = new PondFishView(fish.species, Math.min(12, fish.count), min, max, start, cell);
                    }
                }
            }
        }
        return view;
    }

    public static boolean canSwim(Level level, BlockPos pos, PondFishSpecies species)
    {
        if (!level.hasChunkAt(pos)) return false;
        final var state = level.getBlockState(pos);
        final var fluid = state.getFluidState();
        return state.getBlock() instanceof LiquidBlock && fluid.isSource() && PondScan.water(fluid) == species.water();
    }

    public AABB bounds()
    {
        return new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putString("Species", species.entityId().toString());
        tag.putInt("Count", count);
        tag.putLong("Min", min.asLong());
        tag.putLong("Max", max.asLong());
        tag.putLong("Start", start.asLong());
        tag.putLong("End", end.asLong());
        return tag;
    }

    static PondFishView load(CompoundTag tag, BlockPos controller)
    {
        final PondFishSpecies species = PondFishSpecies.fromId(tag.getString("Species"));
        final int count = tag.getInt("Count");
        if (species == null || count < 1 || count > 12) return null;
        final BlockPos min = BlockPos.of(tag.getLong("Min"));
        final BlockPos max = BlockPos.of(tag.getLong("Max"));
        final BlockPos start = BlockPos.of(tag.getLong("Start"));
        final BlockPos end = BlockPos.of(tag.getLong("End"));
        if (max.getY() != controller.getY() || !new AABB(controller).inflate(PondScan.MAX_RIM).contains(min.getCenter())
            || !new AABB(controller).inflate(PondScan.MAX_RIM).contains(max.getCenter()) || min.getY() > max.getY()
            || max.getY() - min.getY() >= PondScan.MAX_DEPTH || max.getX() < min.getX() || max.getX() - min.getX() > PondScan.MAX_RIM
            || max.getZ() < min.getZ() || max.getZ() - min.getZ() > PondScan.MAX_RIM || start.getY() != end.getY()
            || start.getX() > end.getX() || start.getZ() > end.getZ()) return null;
        final PondFishView view = new PondFishView(species, count, min, max, start, end);
        return view.bounds().contains(start.getCenter()) && view.bounds().contains(end.getCenter()) ? view : null;
    }
}
