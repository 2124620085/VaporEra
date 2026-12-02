package com.vaporeora.vaporeoramod.content;

import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerTopBlock;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnBlock;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnBlockEntity;
import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenBlock;
import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenBlockEntity;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerBlock;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerBlockEntity;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveBlock;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.util.events.StartFireEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * TFC fires StartFireEvent for flint and steel (instant) and for the firestarter
 * after its hold-to-use completes. Cancel it on our devices and light them
 * instead of placing a fire block. The item durability and the firestarter's
 * 72-tick hold are handled by TFC's own item logic.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class IgnitionEvents
{
    @SubscribeEvent
    public static void onStartFire(StartFireEvent event)
    {
        final Level level = event.getLevel();
        final BlockPos pos = event.getPos();
        final Block block = event.getState().getBlock();

        if (block instanceof CharcoalKilnBlock)
        {
            event.setCanceled(true);
            if (level.isClientSide)
            {
                return;
            }
            if (level.getBlockEntity(pos) instanceof CharcoalKilnBlockEntity kiln && kiln.ignite(event.getPlayer()))
            {
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
            }
        }
        else if (block instanceof HotBlastStoveBlock)
        {
            event.setCanceled(true);
            if (level.isClientSide)
            {
                return;
            }
            HotBlastStoveBlock.tryIgnite(level, pos, event.getPlayer());
        }
        else if (block instanceof SmokingOvenBlock)
        {
            event.setCanceled(true);
            if (level.isClientSide)
            {
                return;
            }
            if (level.getBlockEntity(pos) instanceof SmokingOvenBlockEntity oven && oven.ignite(event.getPlayer()))
            {
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
            }
        }
        else if (block instanceof MechanicalHammerBlock)
        {
            event.setCanceled(true);
            if (level.isClientSide)
            {
                return;
            }
            if (level.getBlockEntity(pos) instanceof MechanicalHammerBlockEntity machine && machine.ignite(event.getPlayer()))
            {
                level.playSound(null, pos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
            }
        }
        else if (block instanceof CompostTowerBlock || block instanceof CompostTowerTopBlock)
        {
            event.setCanceled(true);
            if (level.isClientSide)
            {
                return;
            }
            final BlockPos towerPos = block instanceof CompostTowerTopBlock ? pos.below() : pos;
            if (level.getBlockEntity(towerPos) instanceof CompostTowerBlockEntity tower
                && tower.ignite(event.getPlayer()))
            {
                level.playSound(null, towerPos, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 1f, 1f);
            }
        }
    }

    public static boolean isFirestarter(ItemStack stack)
    {
        return stack.is(TFCItems.FIRESTARTER.get());
    }

    public static boolean isHoldingFirestarter(Player player)
    {
        return isFirestarter(player.getMainHandItem()) || isFirestarter(player.getOffhandItem());
    }

    private IgnitionEvents()
    {
    }
}
