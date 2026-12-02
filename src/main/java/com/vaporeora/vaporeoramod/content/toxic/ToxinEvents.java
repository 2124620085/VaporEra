package com.vaporeora.vaporeoramod.content.toxic;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.network.ToxinStatusPacket;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = vaporeora.MODID)
public final class ToxinEvents
{
    private ToxinEvents()
    {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event)
    {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0)
        {
            ToxinExposureManager.tickPlayer(player);
            PacketDistributor.sendToPlayer(player, ToxinStatusPacket.of(player));
        }
    }

    @SubscribeEvent
    public static void onLivingHeal(LivingHealEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player
            && ToxinExposureManager.hasAnyToxin(player))
        {
            event.setAmount(event.getAmount() * Config.DISEASE_HEALING_MULTIPLIER.get().floatValue());
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event)
    {
        // The persistent toxin data stays; only the transient mask-wear flag is
        // cleared.
        ToxinExposureManager.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event)
    {
        final CompoundTag oldData = event.getOriginal().getPersistentData();
        if (!oldData.contains(ToxinData.ROOT))
        {
            return;
        }
        event.getEntity().getPersistentData().put(ToxinData.ROOT,
            oldData.getCompound(ToxinData.ROOT).copy());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event)
    {
        ToxinExposureManager.clearAll();
    }
}
