package com.vaporeora.vaporeoramod.content;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public enum FurnaceFootprint
{
    CONVERTING(3), SMELTING(4);

    private final Map<BlockPos, VoxelShape> cells = new HashMap<>();

    FurnaceFootprint(int height)
    {
        for (int y = 0; y < height; y++)
        for (int x = -1; x <= 1; x++)
        for (int z = -1; z <= 1; z++)
        {
            // Local coordinates in sixteenths. Keep the full placement envelope,
            // but only collide with the actual deck, housing and flue.
            int width, depth, top = 16;
            if (height == 3)
            {
                if (y == 2 && z != 0) { cells.put(new BlockPos(x,y,z), Shapes.empty()); continue; }
                width = y == 0 ? 24 : y == 1 ? 23 : x == 0 ? 6 : 18;
                depth = y == 0 ? 24 : y == 1 ? 12 : 4;
                if (y == 0 && z != 0 && x != 0) top = 6;
                if (y == 2 && x != 0) top = 2;
            }
            else
            {
                width = y == 0 ? 19 : y == 1 ? 14 : y == 2 ? 12 : 17;
                depth = width;
            }
            // West ladder face at x=6; keep a continuous approach up to the deck at y=58.
            if (height == 4)
            {
                if (x == -1 && z == 0)
                {
                    cells.put(new BlockPos(x,y,z), Block.box(6,0,0,16,y == 3 ? 10 : 16,16));
                    continue;
                }
                if (y == 3) top = x == 0 && z == 0 ? 12 : 10;
            }
            int minZ = height == 4 && y == 0 && x == 0 ? -16 : 8 - depth;
            int maxX = height == 4 && y == 0 && z == 0 ? 32 : 8 + width;
            cells.put(new BlockPos(x, y, z), Block.box(
                Math.max(0, 8 - width - x * 16), 0, Math.max(0, minZ - z * 16),
                Math.min(16, maxX - x * 16), top, Math.min(16, 8 + depth - z * 16)));
        }
    }

    @Nullable
    static FurnaceFootprint of(BlockState state)
    {
        if (state.is(ModBlocks.CONVERTING_FURNACE.get())) return CONVERTING;
        if (state.is(ModBlocks.SMELTING_FURNACE.get())) return SMELTING;
        return null;
    }

    // The central upper block already exists in saves and retains its original ID.
    private static boolean isExtension(BlockPos offset)
    {
        return offset.getY() > 1 || offset.getX() != 0 || offset.getZ() != 0;
    }

    public boolean canPlace(Level level, BlockPos core, Direction facing)
    {
        for (BlockPos offset : cells.keySet())
        {
            if (!isExtension(offset)) continue;
            BlockPos pos = core.offset(turn(offset, facing));
            if (!level.isInWorldBounds(pos) || !level.getWorldBorder().isWithinBounds(pos)
                || !level.hasChunkAt(pos) || !level.getBlockState(pos).isAir()
                || !isUnobstructed(level, pos, pos.subtract(core), facing)) return false;
        }
        return true;
    }

    public boolean isComplete(Level level, BlockPos core)
    {
        Block top = this == SMELTING ? ModBlocks.SMELTING_FURNACE_TOP.get() : ModBlocks.CONVERTING_FURNACE_TOP.get();
        if (!level.getBlockState(core.above()).is(top)) return false;
        // Both envelopes are square, so rotation changes shapes but not occupied positions.
        for (BlockPos offset : cells.keySet())
        {
            if (!isExtension(offset)) continue;
            BlockPos pos = core.offset(offset);
            if (!level.hasChunkAt(pos) || !FurnaceExtensionBlock.belongsTo(level.getBlockState(pos), pos, core)) return false;
        }
        return true;
    }

    public void fillFreeCells(Level level, BlockPos core, BlockState state)
    {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (this == SMELTING) clearOldSpout(level, core, facing);
        for (BlockPos offset : cells.keySet())
        {
            if (!isExtension(offset)) continue;
            BlockPos turned = turn(offset, facing);
            BlockPos pos = core.offset(turned);
            if (level.isInWorldBounds(pos) && level.getWorldBorder().isWithinBounds(pos)
                && level.hasChunkAt(pos) && level.getBlockState(pos).isAir()
                && isUnobstructed(level, pos, turned, facing))
            {
                level.setBlock(pos, FurnaceExtensionBlock.stateFor(turned), Block.UPDATE_ALL);
            }
        }
    }

    private static void clearOldSpout(Level level, BlockPos core, Direction facing)
    {
        for (int y = 0; y < 3; y++)
        for (int x = -1; x <= 1; x++)
        {
            BlockPos pos = core.relative(facing, 2).relative(facing.getClockWise(), x).above(y);
            if (level.hasChunkAt(pos) && FurnaceExtensionBlock.belongsTo(level.getBlockState(pos), pos, core))
                level.removeBlock(pos, false);
        }
    }

    boolean contains(BlockPos offset)
    {
        return cells.containsKey(offset);
    }

    private boolean isUnobstructed(Level level, BlockPos pos, BlockPos offset, Direction facing)
    {
        VoxelShape bounds = shape(offset, facing);
        return bounds.isEmpty() || level.isUnobstructed(null, bounds.move(pos.getX(), pos.getY(), pos.getZ()));
    }

    public void removeExtensions(Level level, BlockPos core, BlockState state)
    {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (this == SMELTING) clearOldSpout(level, core, facing);
        for (BlockPos offset : cells.keySet())
        {
            if (!isExtension(offset)) continue;
            BlockPos pos = core.offset(turn(offset, facing));
            if (level.hasChunkAt(pos) && FurnaceExtensionBlock.belongsTo(level.getBlockState(pos), pos, core))
            {
                level.removeBlock(pos, false);
            }
        }
    }

    VoxelShape shape(BlockPos offset, Direction facing)
    {
        Direction inverse = facing == Direction.EAST ? Direction.WEST : facing == Direction.WEST ? Direction.EAST : facing;
        VoxelShape northShape = cells.get(turn(offset, inverse));
        if (northShape == null || northShape.isEmpty()) return Shapes.empty();
        var box = northShape.bounds();
        return switch (facing)
        {
            case EAST -> Shapes.box(1 - box.maxZ, box.minY, box.minX, 1 - box.minZ, box.maxY, box.maxX);
            case SOUTH -> Shapes.box(1 - box.maxX, box.minY, 1 - box.maxZ, 1 - box.minX, box.maxY, 1 - box.minZ);
            case WEST -> Shapes.box(box.minZ, box.minY, 1 - box.maxX, box.maxZ, box.maxY, 1 - box.minX);
            default -> northShape;
        };
    }

    private static BlockPos turn(BlockPos offset, Direction facing)
    {
        int x = offset.getX();
        int z = offset.getZ();
        return switch (facing)
        {
            case EAST -> new BlockPos(-z, offset.getY(), x);
            case SOUTH -> new BlockPos(-x, offset.getY(), -z);
            case WEST -> new BlockPos(z, offset.getY(), -x);
            default -> offset;
        };
    }

    public static BlockPos adjacentPort(Level level, BlockPos core, Direction side, int height)
    {
        BlockPos pos = core.above(height).relative(side);
        while (FurnaceExtensionBlock.belongsTo(level.getBlockState(pos), pos, core))
        {
            pos = pos.relative(side);
        }
        return pos;
    }
}
