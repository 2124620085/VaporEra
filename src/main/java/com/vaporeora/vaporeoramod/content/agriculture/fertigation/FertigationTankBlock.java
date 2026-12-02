package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import org.jetbrains.annotations.Nullable;

/**
 * Fertigation tank: stores liquid fertilizer and exposes it to the pipe
 * network. Right-click with a fluid container to fill/drain; empty hand opens
 * the display GUI.
 */
public class FertigationTankBlock extends BaseEntityBlock
{
    public static final MapCodec<FertigationTankBlock> CODEC = simpleCodec(FertigationTankBlock::new);

    public FertigationTankBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<FertigationTankBlock> codec()
    {
        return CODEC;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new FertigationTankBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof FertigationTankBlockEntity tank)
        {
            player.openMenu(tank);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof FertigationTankBlockEntity tank))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        final IFluidHandlerItem container = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (container == null)
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // Container -> tank.
        final FluidStack contained = container.drain(1000, IFluidHandler.FluidAction.SIMULATE);
        if (!contained.isEmpty() && LiquidFertilizerProfile.forStack(contained) != null)
        {
            final int accepted = tank.getTank().fill(contained, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final FluidStack drained = container.drain(accepted, IFluidHandler.FluidAction.EXECUTE);
                if (!drained.isEmpty())
                {
                    tank.getTank().fill(drained, IFluidHandler.FluidAction.EXECUTE);
                    player.setItemInHand(hand, container.getContainer());
                    tank.markChanged();
                    return ItemInteractionResult.sidedSuccess(false);
                }
            }
        }

        // Tank -> container.
        if (!tank.getTank().isEmpty())
        {
            final FluidStack fluid = tank.getTank().getFluid().copy();
            final int accepted = container.fill(fluid, IFluidHandler.FluidAction.SIMULATE);
            if (accepted > 0)
            {
                final int filled = container.fill(new FluidStack(fluid.getFluid(), accepted),
                    IFluidHandler.FluidAction.EXECUTE);
                if (filled > 0)
                {
                    tank.getTank().drain(filled, IFluidHandler.FluidAction.EXECUTE);
                    player.setItemInHand(hand, container.getContainer());
                    tank.markChanged();
                    return ItemInteractionResult.sidedSuccess(false);
                }
            }
        }

        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock()
            && level.getBlockEntity(pos) instanceof FertigationTankBlockEntity tank)
        {
            tank.dropContents();
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
