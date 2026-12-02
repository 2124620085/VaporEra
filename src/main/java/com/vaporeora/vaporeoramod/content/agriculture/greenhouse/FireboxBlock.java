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
import net.minecraft.world.level.BlockGetter;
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
 * Greenhouse firebox / boiler. It must be placed on the outside of a
 * greenhouse fluid port to connect to the controller.
 */
public class FireboxBlock extends BaseEntityBlock
{
    public static final MapCodec<FireboxBlock> CODEC = simpleCodec(FireboxBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public FireboxBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT, FACING);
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
        return new FireboxBlockEntity(pos, state);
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
            if (blockEntity instanceof FireboxBlockEntity firebox)
            {
                FireboxBlockEntity.serverTick(tickLevel, pos, tickState, firebox);
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FireboxBlockEntity firebox)
        {
            player.openMenu(firebox);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof FireboxBlockEntity firebox))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        final IFluidHandlerItem container = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null)
        {
            player.openMenu(firebox);
            return ItemInteractionResult.sidedSuccess(false);
        }

        // Container -> water tank.
        final FluidStack contained = container.drain(1000, IFluidHandler.FluidAction.SIMULATE);
        if (!contained.isEmpty() && firebox.getWaterTank().isFluidValid(contained))
        {
            final int accepted = firebox.getWaterTank().fill(contained, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final FluidStack drained = container.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty())
                {
                    firebox.getWaterTank().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    firebox.markChanged();
                    player.setItemInHand(hand, container.getContainer());
                    return ItemInteractionResult.sidedSuccess(false);
                }
            }
        }

        // Water tank -> container.
        if (!firebox.getWaterTank().isEmpty())
        {
            final FluidStack fluid = firebox.getWaterTank().getFluid().copy();
            final int accepted = container.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final int filled = container.fill(new FluidStack(fluid.getFluid(), accepted),
                    IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0)
                {
                    firebox.getWaterTank().drain(filled, IFluidHandler.FluidAction.EXECUTE);
                    firebox.markChanged();
                    player.setItemInHand(hand, container.getContainer());
                    return ItemInteractionResult.sidedSuccess(false);
                }
            }
        }

        player.openMenu(firebox);
        return ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT))
        {
            return;
        }
        final Direction facing = state.getValue(FACING);
        final double x = pos.getX() + 0.5 + facing.getStepX() * 0.45;
        final double y = pos.getY() + 0.55;
        final double z = pos.getZ() + 0.5 + facing.getStepZ() * 0.45;
        if (random.nextInt(3) == 0)
        {
            level.addParticle(ParticleTypes.FLAME,
                x + (random.nextDouble() - 0.5) * 0.45,
                y,
                z + (random.nextDouble() - 0.5) * 0.45,
                0, 0.01, 0);
        }
        if (random.nextInt(5) == 0)
        {
            level.addParticle(ParticleTypes.SMOKE,
                x + (random.nextDouble() - 0.5) * 0.3,
                pos.getY() + 1.0,
                z + (random.nextDouble() - 0.5) * 0.3,
                0, 0.02, 0);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof FireboxBlockEntity firebox)
        {
            firebox.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
