package com.vaporeora.vaporeoramod.content.agriculture.compost;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.*;
import net.minecraft.world.level.block.RenderShape;
import static com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlock.FACING;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public class CompostTowerPartBlock extends Block
{
    public static final MapCodec<CompostTowerPartBlock> CODEC = simpleCodec(CompostTowerPartBlock::new);

    // Local 3x3 layers, ordered X then Z then Y. 45 is the old upper block.
    static final int LEGACY = 45, CORE = 4, REAR = 7, PORT = 40;
    static final IntegerProperty PART = IntegerProperty.create("part", 0, LEGACY);

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(PART, FACING);
    }

    static BlockPos offset(int index, Direction front)
    {
        if (index == LEGACY) return BlockPos.ZERO.above();
        return BlockPos.ZERO.relative(front.getClockWise(), index % 3 - 1)
            .relative(front.getOpposite(), index / 3 % 3 - 1).above(index / 9);
    }

    public static BlockPos owner(BlockState state, BlockPos pos)
    {
        return pos.subtract(offset(state.getValue(PART), state.getValue(FACING)));
    }

    // Diagonal rails at local (-X, +Z), ending at the deck below the shaft.
    private static boolean ladderPart(int index)
    {
        return index < 36 && index % 9 == 6;
    }

    @Override
    public boolean isLadder(BlockState state, LevelReader level, BlockPos pos, LivingEntity entity)
    {
        return ladderPart(state.getValue(PART));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        int index = state.getValue(PART);
        if (index == LEGACY) return Shapes.block();
        BlockPos delta = offset(index, state.getValue(FACING));
        int x = delta.getX(), z = delta.getZ();
        // Keep the corner clear of the projecting base all the way to the deck.
        int inset = x != 0 && z != 0 ? 11 : 7;

        VoxelShape shell = box(x < 0 ? inset : 0, 0, z < 0 ? inset : 0,
            x > 0 ? 16 - inset : 16, 16, z > 0 ? 16 - inset : 16);
        if (ladderPart(index)) return shell;
        return switch (delta.getY())
        {
            case 0 -> Shapes.or(box(0, 0, 0, 16, 2, 16), box(x < 0 ? 3 : 0, 0, z < 0 ? 3 : 0,
                x > 0 ? 13 : 16, 16, z > 0 ? 13 : 16), index == REAR ? Shapes.block() : Shapes.empty());
            case 1 -> Shapes.or(shell, box(x < 0 ? 3 : 0, 0, z < 0 ? 3 : 0,
                x > 0 ? 13 : 16, 3, z > 0 ? 13 : 16));
            case 4 -> {
                if (x == 0 && z == 0) yield box(1, 0, 1, 15, 16, 15);
                if (index % 9 == 3 || index % 9 == 5)
                    yield box(x < 0 ? 7 : x > 0 ? 0 : 5, 0, z < 0 ? 7 : z > 0 ? 0 : 5,
                        x > 0 ? 9 : x < 0 ? 16 : 11, 8, z > 0 ? 9 : z < 0 ? 16 : 11);
                yield Shapes.empty();
            }
            default -> shell;
        };
    }

    public CompostTowerPartBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, LEGACY).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends CompostTowerPartBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return level.getBlockState(owner(state, pos)).is(ModBlocks.COMPOST_TOWER.get());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        return CompostTowerBlock.useTowerItem(stack, level, owner(state, pos), player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        return CompostTowerBlock.openTower(level, owner(state, pos), player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide && player.isCreative() && level.getBlockState(owner(state, pos)).is(ModBlocks.COMPOST_TOWER.get()))
        {
            level.destroyBlock(owner(state, pos), false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston)
    {
        // Moving a saved rear port swaps the block type but keeps the same part and owner.
        if (replacement.getBlock() instanceof CompostTowerPartBlock && replacement.getValue(PART).equals(state.getValue(PART))
            && replacement.getValue(FACING) == state.getValue(FACING))
        {
            super.onRemove(state, level, pos, replacement, movedByPiston);
            return;
        }
        if (!level.isClientSide && !replacement.is(this) && level.getBlockState(owner(state, pos)).is(ModBlocks.COMPOST_TOWER.get()))
        {
            level.destroyBlock(owner(state, pos), true);
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player)
    {
        return new ItemStack(ModBlocks.COMPOST_TOWER.get());
    }
}
