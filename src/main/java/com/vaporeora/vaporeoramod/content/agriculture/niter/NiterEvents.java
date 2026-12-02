package com.vaporeora.vaporeoramod.content.agriculture.niter;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Places and extends niter piles with {@code niter_mix}. The first click on
 * the top of TFC dirt/grass creates the pile; further clicks add layers.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class NiterEvents
{
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
    {
        final Player player = event.getEntity();
        final Level level = event.getLevel();
        final BlockPos pos = event.getPos();
        final Direction face = event.getFace();
        final ItemStack stack = event.getItemStack();
        if (stack.isEmpty() || !stack.is(ModItems.NITER_MIX.get()))
        {
            return;
        }

        if (level.getBlockState(pos).getBlock() instanceof NiterPileBlock)
        {
            event.setUseBlock(TriState.FALSE);
            event.setUseItem(TriState.FALSE);
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
            if (level.isClientSide)
            {
                return;
            }
            if (level.getBlockEntity(pos) instanceof NiterPileBlockEntity pile && pile.addLayer())
            {
                if (!player.isCreative())
                {
                    stack.shrink(1);
                }
            }
            else
            {
                NiterPileBlock.showStatus(level, pos, player);
            }
            return;
        }

        if (face != Direction.UP || !NiterBase.isValid(level.getBlockState(pos)))
        {
            return;
        }
        final BlockPos above = pos.above();
        if (!level.getBlockState(above).canBeReplaced())
        {
            return;
        }

        event.setUseBlock(TriState.FALSE);
        event.setUseItem(TriState.FALSE);
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
        if (level.isClientSide)
        {
            return;
        }

        level.setBlockAndUpdate(above, ModBlocks.NITER_PILE.get().defaultBlockState());
        if (!player.isCreative())
        {
            stack.shrink(1);
        }
        level.playSound(null, above, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
    }

    private NiterEvents() {}
}
