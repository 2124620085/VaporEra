package com.vaporeora.vaporeoramod.content.agriculture.pond;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;

import java.util.HashSet;
import java.util.Set;

public record PondWaterTint(BlockPos min, BlockPos max, int rgb, int stage, Set<BlockPos> cells)
{
    static final int GREEN = 0xFF5E9B4A;
    static final int PHOSPHORUS = 0xFFD3B93F;
    static final int POTASSIUM = 0xFFD77AA0;

    private static final int GREEN_LIGHT = 0xFF8AB772;
    private static final int GREEN_DEEP = 0xFF3D702C;
    private static final int P_LIGHT = 0xFFDDCF7C;
    private static final int P_DEEP = 0xFFB8861C;
    private static final int K_LIGHT = 0xFFE5A9C4;
    private static final int K_DEEP = 0xFFC14E7F;

    /** Colour for a stage (GREEN/PHOSPHORUS/POTASSIUM) and an 0..8 strength step. */
    static int shade(int stage, int step)
    {
        final int light;
        final int deep;
        if (stage == PHOSPHORUS)
        {
            light = P_LIGHT;
            deep = P_DEEP;
        }
        else if (stage == POTASSIUM)
        {
            light = K_LIGHT;
            deep = K_DEEP;
        }
        else
        {
            light = GREEN_LIGHT;
            deep = GREEN_DEEP;
        }
        return lerpColor(light, deep, Mth.clamp(step, 0, 8) / 8.0);
    }

    private static int lerpColor(int from, int to, double t)
    {
        final int r = (int) Math.round(Mth.lerp(t, from >> 16 & 0xFF, to >> 16 & 0xFF));
        final int g = (int) Math.round(Mth.lerp(t, from >> 8 & 0xFF, to >> 8 & 0xFF));
        final int b = (int) Math.round(Mth.lerp(t, from & 0xFF, to & 0xFF));
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    public boolean contains(BlockPos pos)
    {
        return cells.contains(pos);
    }

    boolean fitsController(BlockPos controller)
    {
        if (stage != GREEN && stage != PHOSPHORUS && stage != POTASSIUM) return false;
        if (max.getY() != controller.getY() || cells.isEmpty() || max.getY() - min.getY() >= PondScan.MAX_DEPTH) return false;
        for (BlockPos corner : java.util.List.of(min, max))
        {
            if (Math.abs(corner.getX() - controller.getX()) > PondScan.MAX_RIM
                || Math.abs(corner.getZ() - controller.getZ()) > PondScan.MAX_RIM) return false;
        }
        return true;
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putLong("Min", min.asLong());
        tag.putLong("Max", max.asLong());
        tag.putLongArray("Cells", cells.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putInt("Color", rgb);
        tag.putInt("Stage", stage);
        return tag;
    }

    static PondWaterTint load(CompoundTag tag)
    {
        final Set<BlockPos> cells = new HashSet<>();
        for (long cell : tag.getLongArray("Cells")) cells.add(BlockPos.of(cell));
        return new PondWaterTint(BlockPos.of(tag.getLong("Min")), BlockPos.of(tag.getLong("Max")),
            tag.getInt("Color"), tag.getInt("Stage"), cells);
    }

    public interface ClientView
    {
        void updatePondTint(BlockPos controller, PondWaterTint previous, PondWaterTint next);
        int pondTintAt(BlockPos pos);
    }
}
