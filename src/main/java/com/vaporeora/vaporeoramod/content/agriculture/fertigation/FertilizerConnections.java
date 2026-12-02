package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.vaporeora.vaporeoramod.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Six-face connection logic for the fertilizer pipe.
 *
 * This deliberately mirrors the project's {@code SmokeConnections} pattern:
 * the pipe only stores a connection mask in block states, and the emitter's
 * network scan walks adjacent pipe blocks by type rather than trusting the
 * rendered arms.
 */
public final class FertilizerConnections
{
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    public static final BooleanProperty EAST = BooleanProperty.create("east");

    private static final BooleanProperty[] PROPERTIES = { DOWN, UP, NORTH, SOUTH, WEST, EAST };

    private FertilizerConnections()
    {
    }

    public static BooleanProperty property(Direction direction)
    {
        return PROPERTIES[direction.ordinal()];
    }

    /**
     * @param direction direction from the pipe to the neighbour
     */
    public static boolean canConnectTo(BlockState neighbour, Direction direction)
    {
        // The combined emitter is itself a pipe segment, so it connects on any
        // face just like a regular fertilizer pipe.
        if (neighbour.getBlock() instanceof FertilizerPipeBlock
            || neighbour.getBlock() instanceof DripEmitterBlock)
        {
            return true;
        }
        if (neighbour.getBlock() instanceof FertigationTankBlock)
        {
            return direction.getAxis().isHorizontal();
        }
        return neighbour.is(ModTags.Blocks.FERTILIZER_CONNECTABLE);
    }

    public static BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos)
    {
        for (Direction direction : Direction.values())
        {
            final BooleanProperty property = property(direction);
            if (state.hasProperty(property))
            {
                state = state.setValue(property, canConnectTo(level.getBlockState(pos.relative(direction)), direction));
            }
        }
        return state;
    }

    public static BlockState update(BlockState state, Direction direction, BlockState neighbourState)
    {
        final BooleanProperty property = property(direction);
        return state.hasProperty(property)
            ? state.setValue(property, canConnectTo(neighbourState, direction))
            : state;
    }

    public static int mask(BlockState state)
    {
        int mask = 0;
        for (Direction direction : Direction.values())
        {
            final BooleanProperty property = property(direction);
            if (state.hasProperty(property) && state.getValue(property))
            {
                mask |= 1 << direction.ordinal();
            }
        }
        return mask;
    }

    public static VoxelShape armShape(Direction direction)
    {
        return switch (direction)
        {
            case DOWN -> Block.box(6, 0, 6, 10, 6, 10);
            case UP -> Block.box(6, 10, 6, 10, 16, 10);
            case NORTH -> Block.box(6, 6, 0, 10, 10, 6);
            case SOUTH -> Block.box(6, 6, 10, 10, 10, 16);
            case WEST -> Block.box(0, 6, 6, 6, 10, 10);
            case EAST -> Block.box(10, 6, 6, 16, 10, 10);
        };
    }

    public static VoxelShape[] buildShapes(VoxelShape core)
    {
        final VoxelShape[] shapes = new VoxelShape[64];
        for (int mask = 0; mask < 64; mask++)
        {
            VoxelShape shape = core;
            for (Direction direction : Direction.values())
            {
                if ((mask & (1 << direction.ordinal())) != 0)
                {
                    shape = Shapes.or(shape, armShape(direction));
                }
            }
            shapes[mask] = shape;
        }
        return shapes;
    }
}
