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
    // Model bounds relative to the core block in 1/16ths, for a north-facing furnace.
    CONVERTING(-16, -5, 32, 32, 21),
    SMELTING(-11, -17, 32, 44, 32);

    private final Map<BlockPos, VoxelShape> cells = new HashMap<>();

    FurnaceFootprint(int minX, int minZ, int maxX, int maxY, int maxZ)
    {
        for (int y = 0; y * 16 < maxY; y++)
        {
            for (int x = Math.floorDiv(minX, 16); x * 16 < maxX; x++)
            {
                for (int z = Math.floorDiv(minZ, 16); z * 16 < maxZ; z++)
                {
                    cells.put(new BlockPos(x, y, z), Block.box(
                        Math.max(0, minX - x * 16), 0, Math.max(0, minZ - z * 16),
                        Math.min(16, maxX - x * 16), Math.min(16, maxY - y * 16), Math.min(16, maxZ - z * 16)));
                }
            }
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

    public void fillFreeCells(Level level, BlockPos core, BlockState state)
    {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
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

    private boolean isUnobstructed(Level level, BlockPos pos, BlockPos offset, Direction facing)
    {
        return level.isUnobstructed(null, shape(offset, facing).move(pos.getX(), pos.getY(), pos.getZ()));
    }

    public void removeExtensions(Level level, BlockPos core, BlockState state)
    {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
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
        if (northShape == null) return Shapes.empty();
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
