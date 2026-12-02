package com.vaporeora.vaporeoramod.content.smoke;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import net.dries007.tfc.client.particle.TFCParticles;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
 * Chimney mouth. It receives gas from the pipe network, stores it and releases
 * it as a toxic cloud at its own height. A tall vent lifts the cloud above the
 * workshop.
 */
public class SmokeVentBlock extends BaseEntityBlock
{
    public static final MapCodec<SmokeVentBlock> CODEC = simpleCodec(SmokeVentBlock::new);
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");

    private static final VoxelShape CORE_SHAPE = Shapes.or(
        Block.box(4, 0, 4, 12, 4, 12),
        Block.box(5, 4, 5, 11, 14, 11),
        Block.box(3, 14, 3, 13, 16, 13)
    );
    private static final VoxelShape[] SHAPES = SmokeConnections.buildShapes(CORE_SHAPE);

    public SmokeVentBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(ACTIVE, false)
            .setValue(SmokeConnections.NORTH, false)
            .setValue(SmokeConnections.SOUTH, false)
            .setValue(SmokeConnections.WEST, false)
            .setValue(SmokeConnections.EAST, false));
    }

    @Override
    public MapCodec<SmokeVentBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ACTIVE, SmokeConnections.NORTH,
            SmokeConnections.SOUTH, SmokeConnections.WEST, SmokeConnections.EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return SmokeConnections.withConnections(
            defaultBlockState().setValue(ACTIVE, false), context.getLevel(), context.getClickedPos());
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

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new SmokeVentBlockEntity(pos, state);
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
            if (blockEntity instanceof SmokeVentBlockEntity vent)
            {
                vent.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SmokeVentBlockEntity vent)
        {
            player.displayClientMessage(vent.getStatus(), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(ACTIVE) || random.nextInt(4) != 0)
        {
            return;
        }

        final double x = pos.getX() + 0.5;
        final double y = pos.getY() + 1.04;
        final double z = pos.getZ() + 0.5;
        for (int i = 0; i < 1 + random.nextInt(2); i++)
        {
            level.addAlwaysVisibleParticle(
                TFCParticles.SMOKES.get(3).get(),
                x + Helpers.triangle(random) * 0.35,
                y + random.nextDouble() * 0.25,
                z + Helpers.triangle(random) * 0.35,
                0.0, 0.09, 0.0
            );
        }
    }

}
