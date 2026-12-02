package com.vaporeora.vaporeoramod.content.sawmill;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

public class SawmillBlock extends Block implements EntityBlock
{
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;
    private static final VoxelShape TABLE = Shapes.or(box(0, 0, 0, 16, 4, 16),
        box(1, 4, 13, 3, 15, 15), box(13, 4, 13, 15, 15, 15), box(1, 14, 13, 15, 16, 15));

    public SawmillBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
            .setValue(HALF, DoubleBlockHalf.LOWER).setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, HALF, POWERED);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        BlockPos top = context.getClickedPos().above();
        return !context.getLevel().isOutsideBuildHeight(top) && context.getLevel().getBlockState(top).canBeReplaced(context)
            ? defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()) : null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        if (!level.isClientSide)
        {
            level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level, BlockPos pos, BlockPos neighborPos)
    {
        DoubleBlockHalf half = state.getValue(HALF);
        if (side == (half == DoubleBlockHalf.UPPER ? Direction.DOWN : Direction.UP)
            && (!neighbor.is(this) || neighbor.getValue(HALF) == half))
        {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER)
        {
            BlockState lower = level.getBlockState(pos.below());
            if (lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER)
            {
                level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? TABLE : Shapes.block();
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? null : new SawmillBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide || state.getValue(HALF) == DoubleBlockHalf.UPPER || type != ModBlockEntities.SAWMILL.get())
        {
            return null;
        }
        return (world, pos, current, entity) -> ((SawmillBlockEntity) entity).serverTick();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moved)
    {
        if (!replacement.is(this) && level instanceof ServerLevel server
            && level.getBlockEntity(pos) instanceof SawmillBlockEntity sawmill)
        {
            sawmill.dropContents(server);
        }
        super.onRemove(state, level, pos, replacement, moved);
    }

    public static Direction tableRight(Direction front)
    {
        return front.getCounterClockWise();
    }

    public static int tableSlot(BlockPos pos, Direction front, BlockHitResult hit)
    {
        Direction right = tableRight(front);
        double offset = (hit.getLocation().x - pos.getX() - 0.5) * right.getStepX()
            + (hit.getLocation().z - pos.getZ() - 0.5) * right.getStepZ();
        if (offset < -1.0 / 6.0) return SawmillBlockEntity.INPUT;
        return offset > 1.0 / 6.0 ? SawmillBlockEntity.OUTPUT : SawmillBlockEntity.BLADE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
        InteractionHand hand, BlockHitResult hit)
    {
        if (state.getValue(HALF) != DoubleBlockHalf.UPPER || hand != InteractionHand.MAIN_HAND || stack.isEmpty()
            || !(level.getBlockEntity(pos.below()) instanceof SawmillBlockEntity sawmill))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        int slot = tableSlot(pos, sawmill.getBlockState().getValue(FACING), hit);
        if (!level.isClientSide)
        {
            ItemStack remainder = sawmill.insert(slot, stack.copy());
            if (remainder.getCount() != stack.getCount())
            {
                if (!player.isCreative()) player.setItemInHand(hand, remainder);
            }
            else
            {
                showStatus(player, "slot_rejected");
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        boolean upper = state.getValue(HALF) == DoubleBlockHalf.UPPER;
        BlockPos base = upper ? pos.below() : pos;
        if (!level.isClientSide && level.getBlockEntity(base) instanceof SawmillBlockEntity sawmill)
        {
            if (upper && player.getMainHandItem().isEmpty() && !player.isShiftKeyDown())
            {
                ItemStack taken = sawmill.take(tableSlot(pos, sawmill.getBlockState().getValue(FACING), hit));
                if (!taken.isEmpty()) ItemHandlerHelper.giveItemToPlayer(player, taken);
                else showStatus(player, sawmill.status());
            }
            else showStatus(player, sawmill.status());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void showStatus(Player player, String status)
    {
        player.displayClientMessage(Component.translatable("message.vaporeora.sawmill." + status), true);
    }
}
