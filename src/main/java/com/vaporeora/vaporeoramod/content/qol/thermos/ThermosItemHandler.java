package com.vaporeora.vaporeoramod.content.qol.thermos;

import com.vaporeora.vaporeoramod.content.qol.container.ThermosContents;
import com.vaporeora.vaporeoramod.content.qol.container.ThermosSlot;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Item handler for the thermos: 16 slots, one item per slot, only heatable
 * non-food items. Each slot keeps its own temperature history.
 */
public class ThermosItemHandler implements IItemHandlerModifiable
{
    private final ItemStack thermosStack;

    public ThermosItemHandler(ItemStack thermosStack)
    {
        this.thermosStack = thermosStack;
    }

    private ThermosContents contents()
    {
        return thermosStack.getOrDefault(ModDataComponents.THERMOS_CONTENTS, ThermosContents.EMPTY);
    }

    private void setContents(ThermosContents contents)
    {
        thermosStack.set(ModDataComponents.THERMOS_CONTENTS, contents);
    }

    public static boolean isValidInput(ItemStack stack)
    {
        return !stack.isEmpty() && HeatCapability.has(stack) && !FoodCapability.has(stack);
    }

    @Override
    public int getSlots()
    {
        return ThermosContents.SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot)
    {
        return contents().get(slot).stack();
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack)
    {
        final ThermosContents contents = contents();
        if (stack.isEmpty())
        {
            setContents(contents.with(slot, ThermosSlot.EMPTY));
        }
        else
        {
            setContents(contents.with(slot, new ThermosSlot(
                stack.copyWithCount(1),
                HeatCapability.getTemperature(stack),
                Calendars.get().getTicks()
            )));
        }
    }

    @Override
    public int getSlotLimit(int slot)
    {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack)
    {
        return isValidInput(stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
    {
        if (!isValidInput(stack))
        {
            return stack;
        }
        final ThermosContents contents = contents();
        if (!contents.get(slot).isEmpty())
        {
            return stack;
        }

        if (!simulate)
        {
            setContents(contents.with(slot, new ThermosSlot(
                stack.copyWithCount(1),
                HeatCapability.getTemperature(stack),
                Calendars.get().getTicks()
            )));
        }

        return stack.getCount() <= 1 ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - 1);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate)
    {
        if (amount <= 0)
        {
            return ItemStack.EMPTY;
        }
        final ThermosContents refreshed = ThermosHeat.refreshContents(contents());
        final ThermosSlot slotData = refreshed.get(slot);
        if (slotData.isEmpty())
        {
            return ItemStack.EMPTY;
        }

        final ItemStack result = slotData.stack().copyWithCount(1);
        if (!simulate)
        {
            setContents(refreshed.with(slot, ThermosSlot.EMPTY));
        }
        return result;
    }

    public ItemStack insertAnywhere(ItemStack stack, boolean simulate)
    {
        return ItemHandlerHelper.insertItem(this, stack, simulate);
    }
}
