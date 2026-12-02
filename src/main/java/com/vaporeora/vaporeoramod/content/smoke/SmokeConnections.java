package com.vaporeora.vaporeoramod.content.smoke;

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
 * Shared connection logic for the smoke pipe and vent.
 *
 * This follows the useful part of GregTech Modern's pipe rendering: each pipe
 * knows a six-face connection mask and only renders the arm for faces that are
 * connected. We keep the mask in vanilla block states instead of a pipe net, so
 * the whole network stays simple and server-cheap.
 */
public final class SmokeConnections
{
    public static final BooleanProperty DOWN = BooleanProperty.create("down");
    public static final BooleanProperty UP = BooleanProperty.create("up");
    public static final BooleanProperty NORTH = BooleanProperty.create("north");
    public static final BooleanProperty SOUTH = BooleanProperty.create("south");
    public static final BooleanProperty WEST = BooleanProperty.create("west");
    public static final BooleanProperty EAST = BooleanProperty.create("east");

    private static final BooleanProperty[] PROPERTIES = { DOWN, UP, NORTH, SOUTH, WEST, EAST };

    private SmokeConnections()
    {
    }

    public static BooleanProperty property(Direction direction)
    {
        return PROPERTIES[direction.ordinal()];
    }

    public static boolean canConnectTo(BlockState neighbour)
    {
        return neighbour.is(ModTags.Blocks.SMOKE_CONNECTABLE);
    }

    /**
     * Sets every connection property the block actually has, based on the six
     * adjacent blocks. Pipe has all six; the vent only has the four horizontal
     * directions because its hood and base already cover the vertical ports.
     */
    public static BlockState withConnections(BlockState state, BlockGetter level, BlockPos pos)
    {
        for (Direction direction : Direction.values())
        {
            final BooleanProperty property = property(direction);
            if (state.hasProperty(property))
            {
                state = state.setValue(property, canConnectTo(level.getBlockState(pos.relative(direction))));
            }
        }
        return state;
    }

    /**
     * Called by {@link Block#updateShape}; only the changed face needs updating.
     */
    public static BlockState update(BlockState state, Direction direction, BlockState neighbourState)
    {
        final BooleanProperty property = property(direction);
        return state.hasProperty(property)
            ? state.setValue(property, canConnectTo(neighbourState))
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

    /**
     * Connection arm in the same place as the multipart arm model: a 6x6 arm
     * from the central cube to one block face.
     */
    public static VoxelShape armShape(Direction direction)
    {
        return switch (direction)
        {
            case DOWN -> Block.box(5, 0, 5, 11, 5, 11);
            case UP -> Block.box(5, 11, 5, 11, 16, 11);
            case NORTH -> Block.box(5, 5, 0, 11, 11, 5);
            case SOUTH -> Block.box(5, 5, 11, 11, 11, 16);
            case WEST -> Block.box(0, 5, 5, 5, 11, 11);
            case EAST -> Block.box(11, 5, 5, 16, 11, 11);
        };
    }

    /**
     * Precomputes the 64 possible connection shapes. Unused bits simply never
     * appear in the vent's state.
     */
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
