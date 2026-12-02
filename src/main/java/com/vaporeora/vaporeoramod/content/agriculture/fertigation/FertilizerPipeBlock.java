package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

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
 * Copper pipe for liquid fertilizer. It is intentionally stateless: only the
 * six connection booleans live on the block, and the emitter walks adjacent
 * pipe blocks to find a fertigation tank.
 */
public class FertilizerPipeBlock extends Block
{
    public static final MapCodec<FertilizerPipeBlock> CODEC = simpleCodec(FertilizerPipeBlock::new);

    private static final VoxelShape[] SHAPES = FertilizerConnections.buildShapes(
        Block.box(6, 6, 6, 10, 10, 10));
    // The pipe itself is thin, and its arms reach the block faces. Use the
    // full block as the selection box so right-clicking any part of the pipe
    // reliably targets the pipe instead of the block behind it. Collision
    // remains the thin shape below.
    private static final VoxelShape SELECTION_SHAPE = Block.box(0, 0, 0, 16, 16, 16);

    public FertilizerPipeBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FertilizerConnections.DOWN, false)
            .setValue(FertilizerConnections.UP, false)
            .setValue(FertilizerConnections.NORTH, false)
            .setValue(FertilizerConnections.SOUTH, false)
            .setValue(FertilizerConnections.WEST, false)
            .setValue(FertilizerConnections.EAST, false));
    }

    @Override
    public MapCodec<FertilizerPipeBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FertilizerConnections.DOWN, FertilizerConnections.UP, FertilizerConnections.NORTH,
            FertilizerConnections.SOUTH, FertilizerConnections.WEST, FertilizerConnections.EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return FertilizerConnections.withConnections(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos)
    {
        return FertilizerConnections.update(state, direction, neighbourState);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SELECTION_SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[FertilizerConnections.mask(state)];
    }
}
