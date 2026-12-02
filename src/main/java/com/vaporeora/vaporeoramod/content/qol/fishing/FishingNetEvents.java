package com.vaporeora.vaporeoramod.content.qol.fishing;

import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Right-clicking a small TFC fish with a fishing net catches it (and nearby
 * fish within the net's radius). The event is cancelled so the fish does not
 * also try its normal bucket interaction.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class FishingNetEvents
{
    private FishingNetEvents() {}

    @SubscribeEvent
    public static void onEntityInteract(PlayerInteractEvent.EntityInteract event)
    {
        if (!(event.getItemStack().getItem() instanceof FishingNetItem net))
        {
            return;
        }

        final Entity target = event.getTarget();
        if (!target.getType().is(ModTags.Entities.FISHING_NET_CATCHABLE))
        {
            return;
        }

        final Player player = event.getEntity();
        if (event.getLevel() instanceof ServerLevel serverLevel)
        {
            net.catchFish(serverLevel, player, event.getItemStack(), target.position(), event.getHand());
        }

        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
