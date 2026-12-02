package com.vaporeora.vaporeoramod.content.breath;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Indicator lantern. The glass colour follows the local air band: green,
 * yellow, orange or red. It never supplies air; in anoxic air the light also
 * pulses between bright and dim so the warning is visible in the dark.
 */
public class SafetyLampBlock extends BaseEntityBlock
{
    public static final MapCodec<SafetyLampBlock> CODEC = simpleCodec(SafetyLampBlock::new);
    public static final IntegerProperty AIR = IntegerProperty.create("air", 0, 3);
    public static final BooleanProperty PULSE = BooleanProperty.create("pulse");

    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(4, 0, 4, 12, 2, 12),
        Block.box(5, 2, 5, 11, 10, 11),
        Block.box(3, 10, 3, 13, 12, 13),
        Block.box(7, 12, 7, 9, 15, 9)
    );

    public SafetyLampBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(AIR, BreathEnvironment.SAFE.ordinal())
            .setValue(PULSE, false));
    }

    @Override
    public MapCodec<SafetyLampBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(AIR, PULSE);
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
        return new SafetyLampBlockEntity(pos, state);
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
            if (blockEntity instanceof SafetyLampBlockEntity lamp)
            {
                lamp.serverTick();
            }
        };
    }
}
