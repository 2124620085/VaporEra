package com.vaporeora.vaporeoramod.content.tool;

import java.util.List;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/**
 * GT6-style powered-tool pickup: block drops go straight into the player's
 * inventory; only the overflow is left/dropped on the ground.
 *
 * <p>GT6 does this in {@code ToolCompat} / {@code GT_API_Proxy} by iterating
 * {@code HarvestDropsEvent.drops} for tools whose {@code canCollectDropsDirectly}
 * is true, adding each stack to the player, and leaving the remainder in the
 * drop list. NeoForge's equivalent is {@link BlockDropsEvent}: its drop list is
 * mutable and is spawned into the world after the event.</p>
 *
 * <p>In 1.21 vanilla/TFC tree felling and our 3x3 cobble pass call
 * {@code destroyBlock}, which passes an empty tool in the event. In that case we
 * fall back to the player's main hand.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class PoweredToolDropEvents
{
    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event)
    {
        if (!(event.getBreaker() instanceof Player player))
        {
            return;
        }

        ItemStack tool = event.getTool();
        if (!PoweredToolHelper.isPoweredTool(tool))
        {
            tool = player.getMainHandItem();
        }
        if (!PoweredToolHelper.isPoweredTool(tool))
        {
            return;
        }

        final List<ItemEntity> drops = event.getDrops();
        if (drops.isEmpty())
        {
            return;
        }

        // placeItemBackInInventory adds as much as fits and drops the overflow
        // at the player. Removing the original entries prevents a second copy.
        for (ItemEntity drop : drops)
        {
            final ItemStack stack = drop.getItem();
            if (!stack.isEmpty())
            {
                player.getInventory().placeItemBackInInventory(stack.copy(), true);
            }
        }
        drops.clear();

        player.level().playSound(
            null,
            player.blockPosition(),
            SoundEvents.ITEM_PICKUP,
            SoundSource.PLAYERS,
            0.2F,
            1.0F + player.level().random.nextFloat() * 0.5F
        );
    }

    private PoweredToolDropEvents()
    {
    }
}
