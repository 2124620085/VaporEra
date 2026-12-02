package com.vaporeora.vaporeoramod.content.breath;

import com.vaporeora.vaporeoramod.network.BreathStatusPacket;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.util.data.Drinkable;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDrownEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = vaporeora.MODID)
public final class BreathEvents
{
    private BreathEvents()
    {
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }

        if (player.tickCount % 20 == 0)
        {
            BreathManager.tick(player);
            PacketDistributor.sendToPlayer(player, BreathStatusPacket.of(player));
        }

        // Vanilla air is disabled for our players; the custom bubble row reads
        // the synced oxygen instead. Keeping the real value full means water
        // breathing, Respiration and vanilla drowning never take over.
        if (BreathManager.isActiveFor(player))
        {
            player.setAirSupply(player.getMaxAirSupply());
        }
    }

    @SubscribeEvent
    public static void onLivingDrown(LivingDrownEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player && BreathManager.isActiveFor(player))
        {
            // Drowning in water is handled by BreathManager, not vanilla.
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingDamageEvent.Pre event)
    {
        if (event.getEntity() instanceof ServerPlayer player
            && event.getSource().is(DamageTypes.DROWN)
            && BreathManager.isActiveFor(player))
        {
            // Safety net in case another mod posts drowning damage directly.
            event.setNewDamage(0.0F);
        }
    }

    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }
        if (!isConsumable(event.getItemStack()))
        {
            return;
        }
        if (!BreathManager.canConsume(player))
        {
            // No text prompt: the hand swings and the item is not consumed.
            event.setCanceled(true);
            player.swing(event.getHand(), true);
        }
    }

    private static boolean isConsumable(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return false;
        }
        if (stack.get(DataComponents.FOOD) != null || FoodCapability.has(stack))
        {
            return true;
        }
        final IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler != null)
        {
            final FluidStack fluid = handler.drain(1, IFluidHandler.FluidAction.SIMULATE);
            return !fluid.isEmpty() && Drinkable.get(fluid.getFluid()) != null;
        }
        return false;
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            BreathManager.onLogin(player);
            PacketDistributor.sendToPlayer(player, BreathStatusPacket.of(player));
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event)
    {
        if (!(event.getEntity() instanceof ServerPlayer player))
        {
            return;
        }

        if (event.isWasDeath())
        {
            BreathManager.onRespawn(player);
            return;
        }

        final CompoundTag oldData = event.getOriginal().getPersistentData();
        if (oldData.contains(BreathData.ROOT, Tag.TAG_COMPOUND))
        {
            player.getPersistentData().put(BreathData.ROOT,
                oldData.getCompound(BreathData.ROOT).copy());
        }
        BreathManager.onDimensionChanged(player);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            BreathManager.onRespawn(player);
            PacketDistributor.sendToPlayer(player, BreathStatusPacket.of(player));
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event)
    {
        if (event.getEntity() instanceof ServerPlayer player)
        {
            BreathManager.onDimensionChanged(player);
            PacketDistributor.sendToPlayer(player, BreathStatusPacket.of(player));
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event)
    {
        BreathManager.clear(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event)
    {
        BreathManager.clearAll();
        AirSupplyRegistry.clearAll();
        TentManager.clearAll();
    }
}
