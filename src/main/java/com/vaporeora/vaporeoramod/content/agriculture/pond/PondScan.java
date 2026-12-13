package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

record PondScan(Condition condition, Water water, int sources, List<BlockPos> surface,
    List<BlockPos> bottom, List<BlockPos> sediment, List<BlockPos> refill, Set<BlockPos> cells,
    BlockPos min, BlockPos max, Outline outline)
{
    static final int MIN_WATER = 27;
    static final int MAX_AREA = 1024;
    static final int MAX_DEPTH = 16;
    static final int MAX_RIM = 256;
    enum Condition { OPEN_WALL, UNLOADED, FROZEN, MIXED, ROOFED, LOW_WATER, READY, OPEN_RIM, TOO_LARGE, TOO_DEEP, MULTIPLE, DISCONNECTED }
    enum Water { NONE, FRESH, SALT, MIXED }

    int volume() { return cells.size(); }
    int depth() { return cells.isEmpty() ? 0 : max.getY() - min.getY() + 1; }

    record Outline(Condition condition, Set<BlockPos> inside, Set<BlockPos> rim, BlockPos controller)
    {
        static Outline invalid(Condition condition)
        {
            return new Outline(condition, Set.of(), Set.of(), null);
        }

        boolean reusable(Level level, BlockPos start, BlockPos owner)
        {
            if (!owner.equals(controller) || !inside.contains(start) || inside.size() > Config.POND_MAX_AREA.get()
                || rim.size() > Config.POND_MAX_RIM.get()) return false;
            for (BlockPos pos : rim)
            {
                if (!level.hasChunkAt(pos) || !level.getBlockState(pos).is(pos.equals(owner)
                    ? ModBlocks.ALGAE_POND_CONTROLLER.get() : ModBlocks.POND_RIM.get())) return false;
            }
            for (BlockPos pos : inside)
            {
                if (!level.hasChunkAt(pos) || !interior(level.getBlockState(pos))) return false;
            }
            return true;
        }
    }

    private static boolean interior(BlockState state)
    {
        return state.isAir() || state.is(BlockTags.ICE) || state.is(ModBlocks.POND_SEDIMENT.get())
            || state.is(ModBlocks.POND_ROE.get()) || state.getBlock() instanceof LiquidBlock && water(state.getFluidState()) != Water.NONE;
    }

    static Outline trace(Level level, BlockPos start)
    {
        Set<BlockPos> inside = new LinkedHashSet<>();
        Set<BlockPos> rim = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        BlockPos owner = null;
        while (!queue.isEmpty())
        {
            BlockPos pos = queue.removeFirst();
            if (inside.contains(pos) || rim.contains(pos)) continue;
            if (!level.hasChunkAt(pos)) return Outline.invalid(Condition.UNLOADED);
            BlockState state = level.getBlockState(pos);
            if (state.is(ModBlocks.ALGAE_POND_CONTROLLER.get()))
            {
                if (owner != null) return Outline.invalid(Condition.MULTIPLE);
                owner = pos;
                rim.add(pos);
            }
            else if (state.is(ModBlocks.POND_RIM.get())) rim.add(pos);
            else
            {
                if (!interior(state)) return Outline.invalid(Condition.OPEN_RIM);
                inside.add(pos);
                if (inside.size() > Config.POND_MAX_AREA.get()) return Outline.invalid(Condition.TOO_LARGE);
                for (Direction side : Direction.Plane.HORIZONTAL) queue.add(pos.relative(side));
            }
        }
        if (owner == null || !inside.contains(owner.relative(level.getBlockState(owner).getValue(AlgaePondControllerBlock.FACING))))
            return Outline.invalid(Condition.OPEN_RIM);
        // Four-way flooding alone misses a missing corner between two perpendicular edges.
        for (BlockPos pos : inside)
        {
            for (Direction side : Direction.Plane.HORIZONTAL)
            {
                BlockPos edge = pos.relative(side);
                Direction turn = side.getClockWise();
                if (!rim.contains(edge) || !rim.contains(pos.relative(turn))) continue;
                BlockPos corner = edge.relative(turn);
                if (!level.hasChunkAt(corner)) return Outline.invalid(Condition.UNLOADED);
                if (!rim.contains(corner) && !level.getBlockState(corner).is(ModBlocks.POND_RIM.get()))
                    return Outline.invalid(Condition.OPEN_RIM);
                rim.add(corner);
            }
        }
        if (rim.size() > Config.POND_MAX_RIM.get()) return Outline.invalid(Condition.TOO_LARGE);
        return new Outline(Condition.READY, inside, rim, owner);
    }

    static PondScan find(Level level, BlockPos controller, Direction facing)
    {
        return find(level, controller, facing, null);
    }

    static PondScan find(Level level, BlockPos controller, Direction facing, Outline cached)
    {
        BlockPos start = controller.relative(facing);
        Outline outline = cached != null && cached.reusable(level, start, controller) ? cached : trace(level, start);
        if (outline.condition != Condition.READY) return empty(outline.condition);
        if (!controller.equals(outline.controller)) return empty(Condition.OPEN_RIM);
        List<BlockPos> surface = new ArrayList<>();
        List<BlockPos> bottom = new ArrayList<>();
        List<BlockPos> sediment = new ArrayList<>();
        List<BlockPos> refill = new ArrayList<>();
        Set<BlockPos> cells = new LinkedHashSet<>();
        Set<BlockPos> wet = new HashSet<>();
        int fresh = 0;
        int salt = 0;
        boolean frozen = false;
        boolean roofed = !level.dimensionType().hasSkyLight();
        BlockPos min = start;
        BlockPos max = start;
        for (BlockPos top : outline.inside)
        {
            roofed |= level.getHeight(Heightmap.Types.MOTION_BLOCKING, top.getX(), top.getZ()) > top.getY() + 1;
            for (int depth = 0; ; depth++)
            {
                BlockPos cell = top.below(depth);
                if (level.isOutsideBuildHeight(cell)) return empty(Condition.OPEN_WALL);
                BlockState state = level.getBlockState(cell);
                if (!interior(state))
                {
                    if (!solid(level, cell, Direction.UP)) return empty(Condition.OPEN_WALL);
                    if (wet.contains(cell.above())) bottom.add(cell.above());
                    break;
                }
                if (depth >= Config.POND_MAX_DEPTH.get()) return empty(Condition.TOO_DEEP);
                cells.add(cell);
                min = new BlockPos(Math.min(min.getX(), cell.getX()), Math.min(min.getY(), cell.getY()), Math.min(min.getZ(), cell.getZ()));
                max = new BlockPos(Math.max(max.getX(), cell.getX()), top.getY(), Math.max(max.getZ(), cell.getZ()));
                if (state.is(ModBlocks.POND_SEDIMENT.get())) sediment.add(cell);
                FluidState fluid = state.getFluidState();
                Water type = water(fluid);
                if (state.is(BlockTags.ICE)) frozen = true;
                else if (type != Water.NONE && fluid.isSource())
                {
                    wet.add(cell);
                    if (type == Water.FRESH) fresh++;
                    else salt++;
                    if (depth == 0) surface.add(cell.above());
                }
                else refill.add(cell);
            }
        }
        for (BlockPos cell : cells)
        {
            if (cell.getY() == start.getY()) continue;
            for (Direction side : Direction.Plane.HORIZONTAL)
            {
                BlockPos adjacent = cell.relative(side);
                if (!cells.contains(adjacent) && !solid(level, adjacent, side.getOpposite())) return empty(Condition.OPEN_WALL);
            }
        }
        refill.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        Water type = fresh > 0 ? (salt > 0 ? Water.MIXED : Water.FRESH) : salt > 0 ? Water.SALT : Water.NONE;
        int sources = fresh + salt;
        Condition condition = frozen ? Condition.FROZEN : type == Water.MIXED ? Condition.MIXED
            : roofed ? Condition.ROOFED : sources < MIN_WATER || surface.isEmpty() ? Condition.LOW_WATER
            : connected(wet, surface.getFirst().below()) ? Condition.READY : Condition.DISCONNECTED;
        return new PondScan(condition, type, sources, surface, bottom, sediment, refill, cells, min, max, outline);
    }

    private static boolean connected(Set<BlockPos> wet, BlockPos first)
    {
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(first);
        wet.remove(first);
        while (!queue.isEmpty())
        {
            BlockPos cell = queue.removeFirst();
            for (Direction direction : Direction.values())
            {
                BlockPos adjacent = cell.relative(direction);
                if (wet.remove(adjacent)) queue.add(adjacent);
            }
        }
        return wet.isEmpty();
    }

    static Water water(FluidState fluid)
    {
        if (Helpers.isFluid(fluid.getType(), TFCTags.Fluids.ANY_FRESH_WATER)) return Water.FRESH;
        if (Helpers.isFluid(fluid.getType(), TFCTags.Fluids.SALT_WATER)) return Water.SALT;
        return Water.NONE;
    }

    private static boolean solid(Level level, BlockPos pos, Direction face)
    {
        final BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.isFaceSturdy(level, pos, face);
    }

    private static PondScan empty(Condition condition)
    {
        return new PondScan(condition, Water.NONE, 0, List.of(), List.of(), List.of(), List.of(), Set.of(), BlockPos.ZERO, BlockPos.ZERO, Outline.invalid(condition));
    }
}
