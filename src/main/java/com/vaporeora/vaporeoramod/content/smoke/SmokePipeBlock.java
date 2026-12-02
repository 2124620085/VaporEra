package com.vaporeora.vaporeoramod.content.smoke;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Plain smoke pipe segment.
 *
 * The six boolean block states are the same idea as GregTech Modern's pipe
 * connection mask: an arm is rendered only toward another pipe, vent, furnace
 * or future treatment block. Nothing is stored in the pipe block itself; the
 * network scan only cares about the block type.
 */
public class SmokePipeBlock extends Block
{
    public static final MapCodec<SmokePipeBlock> CODEC = simpleCodec(SmokePipeBlock::new);

    private static final VoxelShape[] SHAPES = SmokeConnections.buildShapes(
        Block.box(5, 5, 5, 11, 11, 11));

    public SmokePipeBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(SmokeConnections.DOWN, false)
            .setValue(SmokeConnections.UP, false)
            .setValue(SmokeConnections.NORTH, false)
            .setValue(SmokeConnections.SOUTH, false)
            .setValue(SmokeConnections.WEST, false)
            .setValue(SmokeConnections.EAST, false));
    }

    @Override
    public MapCodec<SmokePipeBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SmokeConnections.DOWN, SmokeConnections.UP, SmokeConnections.NORTH,
            SmokeConnections.SOUTH, SmokeConnections.WEST, SmokeConnections.EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return SmokeConnections.withConnections(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos)
    {
        return SmokeConnections.update(state, direction, neighbourState);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[SmokeConnections.mask(state)];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[SmokeConnections.mask(state)];
    }
}
