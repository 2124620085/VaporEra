package com.vaporeora.vaporeoramod.content.agriculture.niter;

import javax.annotation.Nullable;
import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Temporary niter pile made from {@code niter_mix}. The player right-clicks
 * the top of TFC dirt/grass (or an existing pile) with mix; eight layers make
 * a full block, then it settles for a few seconds and becomes a niter field.
 */
public class NiterPileBlock extends BaseEntityBlock
{
    public static final MapCodec<NiterPileBlock> CODEC = simpleCodec(NiterPileBlock::new);
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 8);

    private static final VoxelShape[] SHAPES = Util.make(new VoxelShape[9], shapes -> {
        for (int i = 0; i < 9; i++)
        {
            shapes[i] = Block.box(0, 0, 0, 16, Math.min(16, (i + 1) * 2), 16);
        }
    });

    public NiterPileBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 1));
    }

    @Override
    public MapCodec<NiterPileBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(STAGE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        // Full selection box so the thin layers are easy to right-click.
        return Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(STAGE)];
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos)
    {
        return SHAPES[state.getValue(STAGE)];
    }

    @Override
    protected VoxelShape getVisualShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(STAGE)];
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new NiterPileBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof NiterPileBlockEntity pile)
            {
                pile.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (stack.is(ModItems.NITER_MIX.get()))
        {
            if (!level.isClientSide && level.getBlockEntity(pos) instanceof NiterPileBlockEntity pile)
            {
                if (pile.addLayer())
                {
                    if (!player.isCreative())
                    {
                        stack.shrink(1);
                    }
                }
                else
                {
                    showStatus(level, pos, player);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        showStatus(level, pos, player);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        showStatus(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void showStatus(Level level, BlockPos pos, Player player)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof NiterPileBlockEntity pile)
        {
            player.displayClientMessage(pile.getStatus(), true);
        }
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return NiterBase.isValid(level.getBlockState(pos.below()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos currentPos, BlockPos facingPos)
    {
        if (facing == Direction.DOWN && !NiterBase.isValid(facingState))
        {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    public boolean canBeReplaced(BlockState state, BlockPlaceContext context)
    {
        return false;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide)
        {
            final int layers = level.getBlockEntity(pos) instanceof NiterPileBlockEntity pile
                ? pile.getLayers()
                : Math.max(1, state.getValue(STAGE));
            Block.popResource(level, pos, new ItemStack(ModItems.NITER_MIX.get(), layers));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target,
        LevelReader level, BlockPos pos, Player player)
    {
        return ItemStack.EMPTY;
    }
}
