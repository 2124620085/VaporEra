package com.vaporeora.vaporeoramod.client.gui;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * Fluid tooltip lines modelled on GregTech's fluid tank display: fluid name,
 * amount, state (liquid/gas) and temperature. Used by every tank widget and
 * by the backpack's fluid-container slot.
 */
public final class FluidTooltip
{
    public static void append(List<Component> tooltip, FluidStack stack, int capacity)
    {
        final int safeCapacity = Math.max(1, capacity);
        if (stack.isEmpty() || stack.getAmount() <= 0)
        {
            tooltip.add(Component.translatable("gui.vaporeora.fluid.empty").withStyle(ChatFormatting.GRAY));
            if (capacity > 0)
            {
                tooltip.add(Component.translatable("gui.vaporeora.fluid.amount", 0,
                        formatAmount(safeCapacity))
                    .withStyle(ChatFormatting.BLUE));
            }
            return;
        }

        final var type = stack.getFluid().getFluidType();

        tooltip.add(stack.getHoverName().copy().withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("gui.vaporeora.fluid.amount",
                formatAmount(stack.getAmount()), formatAmount(safeCapacity))
            .withStyle(ChatFormatting.BLUE));
        tooltip.add(Component.translatable("gui.vaporeora.fluid.state",
                Component.translatable(type.isLighterThanAir()
                    ? "gui.vaporeora.fluid.state.gas"
                    : "gui.vaporeora.fluid.state.liquid"))
            .withStyle(ChatFormatting.GREEN));
    }

    /**
     * Adds the same lines for a fluid container in an item slot. Does nothing
     * when the item has no fluid capability.
     */
    public static void appendContainer(List<Component> tooltip, ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return;
        }
        final IFluidHandlerItem handler = stack.getCapability(Capabilities.FluidHandler.ITEM);
        if (handler == null || handler.getTanks() <= 0)
        {
            return;
        }
        append(tooltip, handler.getFluidInTank(0), handler.getTankCapacity(0));
    }

    public static String formatAmount(int amount)
    {
        return String.format("%,d", Math.max(0, amount));
    }

    private FluidTooltip() {}
}
