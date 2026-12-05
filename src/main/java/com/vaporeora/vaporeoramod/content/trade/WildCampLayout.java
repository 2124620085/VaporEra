package com.vaporeora.vaporeoramod.content.trade;

import java.util.LinkedHashMap;
import java.util.Map;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

final class WildCampLayout
{
    private static final int EAVES_HEIGHT = 3;
    static final int CLEARANCE = EAVES_HEIGHT + 2;

    static BlockState oak(Wood.BlockType type)
    {
        return TFCBlocks.WOODS.get(Wood.OAK).get(type).get().defaultBlockState();
    }

    static Map<BlockPos, BlockState> blocksAt(BlockPos center)
    {
        final Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        final BlockState thatch = TFCBlocks.THATCH.get().defaultBlockState();
        final BlockState log = oak(Wood.BlockType.STRIPPED_LOG);
        final BlockState fence = oak(Wood.BlockType.FENCE);
        for (int x : new int[] {-2, 2})
        {
            for (int z : new int[] {-2, 2})
            {
                blocks.put(center.offset(x, 0, z), log);
                for (int y = 1; y < EAVES_HEIGHT; y++)
                    blocks.put(center.offset(x, y, z), fence);
            }
        }
        for (int x = -2; x <= 2; x++)
        {
            for (int z = -2; z <= 2; z++)
            {
                blocks.put(center.offset(x, EAVES_HEIGHT, z), thatch);
                if (x == 0) blocks.put(center.offset(x, EAVES_HEIGHT + 1, z), thatch);
            }
        }
        blocks.put(center.north(), TFCBlocks.FIREPIT.get().defaultBlockState());
        blocks.put(center.west().south(), oak(Wood.BlockType.STAIRS)
            .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH));
        return blocks;
    }
}
