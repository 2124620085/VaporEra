package com.vaporeora.vaporeoramod.content.breath;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Copper hood placed over a ventilation shaft. It is deliberately
 * non-colliding and transparent to the vent's own column scan, so a vent at
 * the bottom still sees open sky but gains a larger supply radius.
 */
public class WindCowlBlock extends Block
{
    public static final MapCodec<WindCowlBlock> CODEC = simpleCodec(WindCowlBlock::new);

    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(0, 0, 0, 2, 14, 2),
        Block.box(14, 0, 0, 16, 14, 2),
        Block.box(0, 0, 14, 2, 14, 16),
        Block.box(14, 0, 14, 16, 14, 16),
        Block.box(0, 14, 0, 16, 16, 2),
        Block.box(0, 14, 14, 16, 16, 16),
        Block.box(0, 14, 2, 2, 16, 14),
        Block.box(14, 14, 2, 16, 16, 14)
    );

    public WindCowlBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<WindCowlBlock> codec()
    {
        return CODEC;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return Shapes.empty();
    }
}
