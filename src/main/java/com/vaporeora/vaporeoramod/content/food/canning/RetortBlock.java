package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.level.block.state.BlockBehaviour;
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
 * Heat-driven retort. Right-click with a sealed can to load it, right-click
 * with a water container to fill or drain the tank, and empty-hand right-click
 * opens the GUI (start / extract / water bath-pressure). Sneak + empty hand
 * still toggles the pressure mode for quick access.
 *
 * <p>The retort does not burn fuel. It receives heat from a hot blast stove
 * directly below through TFC's block heat capability.</p>
 */
public class RetortBlock extends BaseEntityBlock
{
    public static final MapCodec<RetortBlock> CODEC = simpleCodec(RetortBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final BooleanProperty BROKEN = BooleanProperty.create("broken");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;

    public RetortBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(LIT, false)
            .setValue(BROKEN, false)
            .setValue(FACING, Direction.NORTH));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
    public MapCodec<RetortBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LIT, BROKEN, FACING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new RetortBlockEntity(pos, state);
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
            if (blockEntity instanceof RetortBlockEntity retort)
            {
                retort.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(level.getBlockEntity(pos) instanceof RetortBlockEntity retort))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (stack.getItem() instanceof CanItem)
        {
            if (!level.isClientSide)
            {
                retort.insertCan(stack, player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide)
        {
            if (handleWaterContainer(retort, stack, player, hand))
            {
                return ItemInteractionResult.sidedSuccess(false);
            }
            player.openMenu(retort);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    private static boolean handleWaterContainer(RetortBlockEntity retort, ItemStack stack, Player player,
                                                InteractionHand hand)
    {
        final IFluidHandlerItem container = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null)
        {
            return false;
        }

        // Container -> retort water tank.
        final FluidStack contained = container.drain(1000, IFluidHandler.FluidAction.SIMULATE);
        if (!contained.isEmpty() && retort.getWaterTank().isFluidValid(contained))
        {
            final int accepted = retort.getWaterTank().fill(contained, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final FluidStack drained = container.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty())
                {
                    retort.getWaterTank().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    player.setItemInHand(hand, container.getContainer());
                    player.displayClientMessage(Component.translatable(
                        "message.vaporeora.retort.water_filled", drained.getAmount()), true);
                    return true;
                }
            }
        }

        // Retort water tank -> container.
        if (!retort.getWaterTank().isEmpty())
        {
            final FluidStack fluid = retort.getWaterTank().getFluid().copy();
            final int accepted = container.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final int filled = container.fill(new FluidStack(fluid.getFluid(), accepted),
                    IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0)
                {
                    retort.getWaterTank().drain(filled, IFluidHandler.FluidAction.EXECUTE);
                    player.setItemInHand(hand, container.getContainer());
                    player.displayClientMessage(Component.translatable(
                        "message.vaporeora.retort.water_drained", filled), true);
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult)
    {
        if (level.getBlockEntity(pos) instanceof RetortBlockEntity retort)
        {
            if (!level.isClientSide)
            {
                if (player.isShiftKeyDown())
                {
                    retort.togglePressure(player);
                }
                else
                {
                    player.openMenu(retort);
                }
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof RetortBlockEntity retort)
        {
            retort.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(BROKEN))
        {
            // Steam still bleeds out of the burst seam and the open hatch.
            if (random.nextFloat() > 0.4f)
            {
                return;
            }
            final Direction front = state.getValue(FACING);
            final Direction side = front.getClockWise();
            final double x = pos.getX() + 0.5;
            final double y = pos.getY() + 0.9;
            final double z = pos.getZ() + 0.5;
            final boolean seam = random.nextBoolean();
            final double jitter = (random.nextDouble() - 0.5) * 0.7;
            level.addParticle(seam ? ParticleTypes.CLOUD : ParticleTypes.LARGE_SMOKE,
                x + front.getStepX() * 0.35 + side.getStepX() * jitter,
                y + (seam ? 0.0 : -0.3),
                z + front.getStepZ() * 0.35 + side.getStepZ() * jitter,
                0.0, 0.025, 0.0);
            if (random.nextFloat() < 0.03f)
            {
                level.playLocalSound(x, y, z, SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.25f, 1.5f, false);
            }
            return;
        }
        if (!state.getValue(LIT) || random.nextFloat() > 0.45f)
        {
            return;
        }
        final double x = pos.getX() + 0.5;
        final double y = pos.getY() + 1.02;
        final double z = pos.getZ() + 0.5;
        level.addParticle(ParticleTypes.CLOUD,
            x + (random.nextDouble() - 0.5) * 0.5,
            y,
            z + (random.nextDouble() - 0.5) * 0.5,
            0.0, 0.02, 0.0);
    }
}
