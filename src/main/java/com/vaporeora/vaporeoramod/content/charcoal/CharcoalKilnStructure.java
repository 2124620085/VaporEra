package com.vaporeora.vaporeoramod.content.charcoal;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Geometry helper for the 3x3x2 charcoal kiln.
 *
 * The core is the front-top-middle block: the middle of the second (top)
 * layer's front edge. The rest of the structure grows away from the core's
 * front face: width 3 along the core's right/left, depth 3 backwards, and one
 * layer below the core. All 17 non-core positions must be vanilla bricks or TFC
 * fire bricks.
 */
public final class CharcoalKilnStructure
{
    public static final int WIDTH = 3;
    public static final int DEPTH = 3;
    public static final int HEIGHT = 2;
    public static final int BLOCK_COUNT = WIDTH * DEPTH * HEIGHT;

    /**
     * Wall material shown on the core block. The shell accepts both, but the
     * core should visually match whichever one the player built with.
     */
    public enum Shell implements StringRepresentable
    {
        BRICKS("bricks"),
        FIRE_BRICKS("fire_bricks");

        private final String name;

        Shell(String name)
        {
            this.name = name;
        }

        @Override
        public String getSerializedName()
        {
            return name;
        }
    }

    private CharcoalKilnStructure()
    {
    }

    /**
     * All 18 positions, including the core itself. Callers should compare
     * positions rather than relying on where the core appears in the list.
     */
    public static List<BlockPos> positions(BlockPos corePos, Direction facing)
    {
        final Direction back = facing.getOpposite();
        final Direction right = facing.getClockWise();
        final List<BlockPos> positions = new ArrayList<>(BLOCK_COUNT);
        // The core sits on the top layer, so the shell extends one layer down.
        for (int dy = -(HEIGHT - 1); dy <= 0; dy++)
        {
            for (int dz = 0; dz < DEPTH; dz++)
            {
                for (int dx = -1; dx <= 1; dx++)
                {
                    positions.add(corePos.relative(right, dx).relative(back, dz).above(dy));
                }
            }
        }
        return positions;
    }

    /**
     * Number of non-core positions that are not bricks or fire bricks.
     */
    public static int missing(BlockGetter level, BlockPos corePos, Direction facing)
    {
        int missing = 0;
        for (BlockPos pos : positions(corePos, facing))
        {
            if (pos.equals(corePos))
            {
                continue;
            }
            if (!isShell(level.getBlockState(pos)))
            {
                missing++;
            }
        }
        return missing;
    }

    public static boolean isShell(BlockState state)
    {
        return state.is(Blocks.BRICKS)
            || state.is(TFCBlocks.FIRE_BRICKS.get())
            || state.is(ModBlocks.KILN_OUTPUT_PORT.get());
    }

    /**
     * Picks the core's visual material from the 17 shell positions.
     *
     * Fire bricks only win when they are the strict majority, so an unfinished
     * or mixed shell keeps the vanilla brick look (the default appearance).
     */
    public static Shell shell(BlockGetter level, BlockPos corePos, Direction facing)
    {
        int bricks = 0;
        int fireBricks = 0;
        for (BlockPos pos : positions(corePos, facing))
        {
            if (pos.equals(corePos))
            {
                continue;
            }
            final BlockState state = level.getBlockState(pos);
            if (state.is(Blocks.BRICKS))
            {
                bricks++;
            }
            else if (state.is(TFCBlocks.FIRE_BRICKS.get()))
            {
                fireBricks++;
            }
        }
        return fireBricks > bricks ? Shell.FIRE_BRICKS : Shell.BRICKS;
    }

    /**
     * Air block just above the top-center block of the structure. Used for the
     * smoke particles, which should come out of the roof rather than the door.
     */
    public static BlockPos smokePosition(BlockPos corePos, Direction facing)
    {
        // The core is already on the top layer, so the roof is one block above it.
        return corePos.relative(facing.getOpposite()).above(1);
    }
}
