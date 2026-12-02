package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.Nullable;

/**
 * Ice cellar cold water tank block. Bucket interactions fill it with cold/ice
 * water and drain recovered normal water. The controller drives the actual
 * cooling; this block only stores the fluids.
 */
public class IceCellarColdTankBlock extends BaseEntityBlock
{
    public static final MapCodec<IceCellarColdTankBlock> CODEC = simpleCodec(IceCellarColdTankBlock::new);

    public IceCellarColdTankBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return CODEC;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new IceCellarColdTankBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof IceCellarColdTankBlockEntity tank)
        {
            player.displayClientMessage(tank.statusComponent(), false);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof IceCellarColdTankBlockEntity tank))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        final IFluidHandlerItem container = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null)
        {
            player.displayClientMessage(tank.statusComponent(), false);
            return ItemInteractionResult.sidedSuccess(false);
        }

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

        player.displayClientMessage(tank.statusComponent(), false);
        return ItemInteractionResult.sidedSuccess(false);
    }

    private static boolean drainTankIntoContainer(FluidTank source, IFluidHandlerItem container,
                                                   Player player, InteractionHand hand, IceCellarColdTankBlockEntity tank)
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
}
