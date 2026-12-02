package com.vaporeora.vaporeoramod.content.agriculture.niter;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Small helper for using fluids from any item that exposes NeoForge's item
 * fluid capability (buckets, TFC jars, etc.). Creative players keep their
 * container so the niter field can be tested without an animal-urine source.
 */
public final class FluidContainerHelper
{
    public static boolean hasFluid(ItemStack stack, Fluid fluid, int amount)
    {
        if (stack.isEmpty() || amount <= 0)
        {
            return false;
        }
        final IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null)
        {
            return false;
        }
        final FluidStack tank = handler.getFluidInTank(0);
        return !tank.isEmpty() && tank.getFluid().isSame(fluid) && tank.getAmount() >= amount;
    }

    public static boolean drain(Player player, InteractionHand hand, ItemStack stack, Fluid fluid, int amount)
    {
        if (stack.isEmpty() || amount <= 0)
        {
            return false;
        }

        final IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null)
        {
            return false;
        }

        final FluidStack tank = handler.getFluidInTank(0);
        if (tank.isEmpty() || !tank.getFluid().isSame(fluid) || tank.getAmount() < amount)
        {
            return false;
        }

        if (player.isCreative())
        {
            return true;
        }

        final FluidStack drained = handler.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        if (drained.getAmount() < amount)
        {
            return false;
        }

        final ItemStack container = handler.getContainer();
        if (stack.getCount() > 1)
        {
            // Fluid containers are normally stack size 1. If a modded container
            // is stackable, consume one and hand back the resulting container.
            stack.shrink(1);
            if (!container.isEmpty())
            {
                if (!player.getInventory().add(container))
                {
                    player.drop(container, false);
                }
            }
        }
        else
        {
            player.setItemInHand(hand, container);
        }
        return true;
    }

    private FluidContainerHelper() {}
}
