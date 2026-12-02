package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

/**
 * Cold tank: consumes cold/ice water and recovers 85% as normal water while
 * cooling the greenhouse. Must be outside the greenhouse, adjacent to a port.
 */
public class ColdTankBlock extends BaseEntityBlock
{
    public static final MapCodec<ColdTankBlock> CODEC = simpleCodec(ColdTankBlock::new);
    public static final BooleanProperty ACTIVE = BlockStateProperties.LIT;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public ColdTankBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(ACTIVE, FACING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new ColdTankBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) ->
        {
            if (blockEntity instanceof ColdTankBlockEntity tank)
            {
                ColdTankBlockEntity.serverTick(tickLevel, pos, tickState, tank);
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof ColdTankBlockEntity tank)
        {
            player.openMenu(tank);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof ColdTankBlockEntity tank))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        final IFluidHandlerItem container = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null)
        {
            player.openMenu(tank);
            return ItemInteractionResult.sidedSuccess(false);
        }

        // Cold/ice water container -> input tank.
        final FluidStack contained = container.drain(1000, IFluidHandler.FluidAction.SIMULATE);
        if (!contained.isEmpty() && tank.getInputTank().isFluidValid(contained))
        {
            final int accepted = tank.getInputTank().fill(contained, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final FluidStack drained = container.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty())
                {
                    tank.getInputTank().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    tank.markChanged();
                    player.setItemInHand(hand, container.getContainer());
                    return ItemInteractionResult.sidedSuccess(false);
                }
            }
        }

        // Empty container: recovered water first, then cold/ice water.
        if (container.getFluidInTank(0).isEmpty())
        {
            if (drainTankIntoContainer(tank.getOutputTank(), container, player, hand, tank))
            {
                return ItemInteractionResult.sidedSuccess(false);
            }
            if (drainTankIntoContainer(tank.getInputTank(), container, player, hand, tank))
            {
                return ItemInteractionResult.sidedSuccess(false);
            }
        }

        player.openMenu(tank);
        return ItemInteractionResult.sidedSuccess(false);
    }

    private static boolean drainTankIntoContainer(net.neoforged.neoforge.fluids.capability.templates.FluidTank source,
                                                   IFluidHandlerItem container, Player player,
                                                   InteractionHand hand, ColdTankBlockEntity tank)
    {
        if (source.isEmpty())
        {
            return false;
        }
        final FluidStack fluid = source.getFluid().copy();
        final int accepted = container.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0)
        {
            return false;
        }
        final int filled = container.fill(new FluidStack(fluid.getFluid(), accepted), IFluidHandler.FluidAction.EXECUTE);
        if (filled <= 0)
        {
            return false;
        }
        source.drain(filled, IFluidHandler.FluidAction.EXECUTE);
        tank.markChanged();
        player.setItemInHand(hand, container.getContainer());
        return true;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(ACTIVE) || random.nextInt(4) != 0)
        {
            return;
        }
        level.addParticle(ParticleTypes.SNOWFLAKE,
            pos.getX() + random.nextDouble(),
            pos.getY() + 0.9 + random.nextDouble() * 0.3,
            pos.getZ() + random.nextDouble(),
            0, -0.01, 0);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof ColdTankBlockEntity tank)
        {
            tank.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
