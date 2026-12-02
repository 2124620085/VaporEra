package com.vaporeora.vaporeoramod.content.breath;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Cloth flap door. Two stacked blocks form one 1x2 doorway; right-click toggles
 * both. The tent is only sealed while both halves are closed.
 */
public class TentDoorBlock extends Block
{
    public static final MapCodec<TentDoorBlock> CODEC = simpleCodec(TentDoorBlock::new);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    private static final VoxelShape OPEN_SHAPE = Block.box(0, 0, 0, 4, 16, 16);

    public TentDoorBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    public MapCodec<TentDoorBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(OPEN);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(OPEN) ? OPEN_SHAPE : Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide)
        {
            final boolean open = !state.getValue(OPEN);
            setOpen(level, pos, state, open);
            final BlockPos other = level.getBlockState(pos.above()).is(this) ? pos.above()
                : level.getBlockState(pos.below()).is(this) ? pos.below() : null;
            if (other != null)
            {
                setOpen(level, other, level.getBlockState(other), open);
            }
            level.playSound(null, pos, open ? SoundEvents.WOOL_PLACE : SoundEvents.WOOL_BREAK,
                SoundSource.BLOCKS, 0.7F, 1.0F);
            if (level instanceof ServerLevel serverLevel)
            {
                final OxygenTentBlockEntity tent = TentManager.tentForShell(serverLevel, pos);
                if (tent != null)
                {
                    tent.refreshSealed();
                }
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void setOpen(Level level, BlockPos pos, BlockState state, boolean open)
    {
        if (state.hasProperty(OPEN) && state.getValue(OPEN) != open)
        {
            level.setBlock(pos, state.setValue(OPEN, open), Block.UPDATE_ALL);
        }
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel)
        {
            final OxygenTentBlockEntity tent = TentManager.tentForShell(serverLevel, pos);
            if (tent != null)
            {
                tent.collapse(player, true, true);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
