package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/**
 * Ice cellar dryer block. Right-click with coal/charcoal to add fuel; sneak
 * right-click with an empty hand to take one fuel item back. The controller
 * consumes the fuel while drying the cellar.
 */
public class IceCellarDryerBlock extends BaseEntityBlock
{
    public static final MapCodec<IceCellarDryerBlock> CODEC = simpleCodec(IceCellarDryerBlock::new);

    public IceCellarDryerBlock(Properties properties)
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
        return new IceCellarDryerBlockEntity(pos, state);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof IceCellarDryerBlockEntity dryer))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (dryer.insertFuel(stack) && !player.isCreative())
        {
            stack.shrink(1);
        }
        else
        {
            player.displayClientMessage(dryer.statusComponent(), false);
        }
        return ItemInteractionResult.sidedSuccess(false);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof IceCellarDryerBlockEntity dryer))
        {
            return InteractionResult.SUCCESS;
        }

        if (player.isShiftKeyDown())
        {
            final ItemStack extracted = dryer.extractFuel();
            if (!extracted.isEmpty())
            {
                if (!player.getInventory().add(extracted))
                {
                    player.drop(extracted, false);
                }
                player.displayClientMessage(Component.translatable("message.vaporeora.ice_cellar.dryer.fuel_removed", extracted.getHoverName()), true);
            }
            else
            {
                player.displayClientMessage(dryer.statusComponent(), false);
            }
        }
        else
        {
            player.displayClientMessage(dryer.statusComponent(), false);
        }
        return InteractionResult.sidedSuccess(false);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof IceCellarDryerBlockEntity dryer)
        {
            while (true)
            {
                final ItemStack fuel = dryer.extractFuel();
                if (fuel.isEmpty())
                {
                    break;
                }
                Block.popResource(level, pos, fuel);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
