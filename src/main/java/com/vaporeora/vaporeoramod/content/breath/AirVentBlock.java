package com.vaporeora.vaporeoramod.content.breath;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A ventilation vent placed at the bottom of a shaft that reaches the sky.
 * The block entity marks nearby players as having fresh air; the block itself
 * only needs to remember whether the shaft is currently open.
 */
public class AirVentBlock extends BaseEntityBlock
{
    public static final MapCodec<AirVentBlock> CODEC = simpleCodec(AirVentBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(4, 0, 4, 12, 3, 12),
        Block.box(5, 3, 5, 11, 11, 11),
        Block.box(2, 11, 2, 14, 14, 14),
        Block.box(3, 14, 3, 13, 16, 13)
    );

    public AirVentBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false));
    }

    @Override
    public MapCodec<AirVentBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ACTIVE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AirVentBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) ->
        {
            if (blockEntity instanceof AirVentBlockEntity vent)
            {
                vent.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AirVentBlockEntity vent)
        {
            player.displayClientMessage(vent.getStatus(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(ACTIVE) || random.nextInt(3) != 0)
        {
            return;
        }
        final double x = pos.getX() + 0.5;
        final double y = pos.getY() + 1.05;
        final double z = pos.getZ() + 0.5;
        level.addParticle(ParticleTypes.CLOUD,
            x + (random.nextDouble() - 0.5) * 0.35,
            y + random.nextDouble() * 0.2,
            z + (random.nextDouble() - 0.5) * 0.35,
            0.0, 0.015 + random.nextDouble() * 0.02, 0.0);
    }
}
