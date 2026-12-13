package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

final class CompostOutput
{
    private static final int ALGAE_TYPES = CompostRaw.ALGAE.bit() | CompostRaw.PHOSPHORUS_ALGAE.bit()
        | CompostRaw.POTASSIUM_ALGAE.bit() | CompostRaw.PHOSPHORUS_MAT.bit() | CompostRaw.POTASSIUM_MAT.bit();

    private CompostOutput() {}

    static int winners(ItemStackHandler inventory)
    {
        final int[] counts = new int[CompostRaw.values().length];
        int most = 0;
        for (int slot = CompostTowerBlockEntity.RAW_START; slot < CompostTowerBlockEntity.OUTPUT_START; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            final CompostRaw raw = CompostRaw.fromStack(stack);
            if (raw == CompostRaw.HARMFUL_ALGAE) return raw.bit();
            if (raw != null)
            {
                counts[raw.ordinal()] += stack.getCount();
                most = Math.max(most, counts[raw.ordinal()]);
            }
        }
        int winners = 0;
        if (most > 0)
        {
            for (int index = 0; index < counts.length; index++)
            {
                if (counts[index] == most) winners |= 1 << index;
            }
        }
        return winners;
    }

    static boolean hasAlgaeBonus(int winners)
    {
        return (winners & ALGAE_TYPES) != 0;
    }

    static List<ItemStack> split(int winners, int total)
    {
        if (total <= 0) return List.of();
        if (winners == 0) return List.of(new ItemStack(ModItems.CURED_COMPOST.get(), total));

        final int types = Integer.bitCount(winners);
        final List<ItemStack> output = new ArrayList<>(types);
        int extras = total % types;
        for (CompostRaw raw : CompostRaw.values())
        {
            if ((winners & raw.bit()) != 0)
            {
                final int count = total / types + (extras > 0 ? 1 : 0);
                if (extras > 0) extras--;
                if (count > 0) output.add(new ItemStack(raw.output(), count));
            }
        }
        return output;
    }

    static boolean tryStore(ItemStackHandler inventory, List<ItemStack> output)
    {
        final int start = CompostTowerBlockEntity.OUTPUT_START;
        final ItemStack[] slots = new ItemStack[CompostTowerBlockEntity.FUEL_SLOT - start];
        for (int index = 0; index < slots.length; index++)
        {
            slots[index] = inventory.getStackInSlot(start + index).copy();
        }
        for (ItemStack product : output)
        {
            int remaining = product.getCount();
            for (int pass = 0; pass < 2 && remaining > 0; pass++)
            {
                for (int index = 0; index < slots.length && remaining > 0; index++)
                {
                    final ItemStack stored = slots[index];
                    if (pass == 0 ? !ItemStack.isSameItemSameComponents(stored, product) : !stored.isEmpty())
                    {
                        continue;
                    }
                    final int capacity = Math.min(product.getMaxStackSize(), inventory.getSlotLimit(start + index));
                    final int insert = Math.min(remaining, Math.max(0, capacity - stored.getCount()));
                    if (insert > 0)
                    {
                        slots[index] = product.copyWithCount(stored.getCount() + insert);
                        remaining -= insert;
                    }
                }
            }
            if (remaining > 0) return false;
        }
        for (int index = 0; index < slots.length; index++)
        {
            if (!ItemStack.matches(inventory.getStackInSlot(start + index), slots[index]))
            {
                inventory.setStackInSlot(start + index, slots[index]);
            }
        }
        return true;
    }
}
