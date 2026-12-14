package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Safety net: ice cellar preservation is storage-only. If a trait somehow ends
 * up in a player inventory (broken chest, hopper, another mod's menu), remove
 * it once per second so food cannot carry the bonus outside the cellar.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class IceCellarEvents
{
    /** Covers both TFC inventory ejection and vanilla container drops. */
    @SubscribeEvent
    public static void onItemJoin(EntityJoinLevelEvent event)
    {
        if (event.getEntity() instanceof ItemEntity item && !event.getLevel().isClientSide())
        {
            IceCellarPreservation.sanitizeTakenStack(item.getItem());
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }
        if (player.level().getGameTime() % 20 != 0)
        {
            return;
        }

        boolean changed = false;
        final Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
        {
            final ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty() && IceCellarPreservation.sanitizeTakenStack(stack))
            {
                changed = true;
            }
        }
        if (changed)
        {
            player.containerMenu.broadcastChanges();
            player.inventoryMenu.broadcastChanges();
        }
    }

    private IceCellarEvents()
    {
    }
}
