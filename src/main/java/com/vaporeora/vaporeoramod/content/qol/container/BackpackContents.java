package com.vaporeora.vaporeoramod.content.qol.container;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.mojang.serialization.Codec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Contents of the woven backpack. The first two slots are unique (single-item)
 * slots: {@link #TOOL_SLOT} accepts one tool/weapon, {@link #FLUID_SLOT} accepts
 * one fluid container of any fluid. The remaining seven are general storage.
 */
public record BackpackContents(List<ItemStack> items)
{
    public static final int SLOTS = 9;
    public static final int TOOL_SLOT = 0;
    public static final int FLUID_SLOT = 1;
    public static final int GENERAL_START = 2;
    public static final int GENERAL_SLOTS = 7;

    public static boolean isUniqueSlot(int slot)
    {
        return slot == TOOL_SLOT || slot == FLUID_SLOT;
    }

    public static final BackpackContents EMPTY =
        new BackpackContents(Collections.nCopies(SLOTS, ItemStack.EMPTY));

    public static final Codec<BackpackContents> CODEC =
        ItemStack.OPTIONAL_CODEC.listOf(SLOTS, SLOTS).xmap(BackpackContents::new, BackpackContents::items);

    public static final StreamCodec<RegistryFriendlyByteBuf, BackpackContents> STREAM_CODEC =
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS))
            .map(BackpackContents::new, BackpackContents::items);

    public BackpackContents
    {
        items = List.copyOf(items);
    }

    public ItemStack get(int slot)
    {
        return items.get(slot);
    }

    public BackpackContents with(int slot, ItemStack stack)
    {
        final List<ItemStack> copy = new ArrayList<>(items);
        copy.set(slot, stack);
        return new BackpackContents(copy);
    }

    public int totalGeneralWeight()
    {
        int total = 0;
        for (int i = GENERAL_START; i < SLOTS; i++)
        {
            total += BagContents.weightOf(items.get(i)) * items.get(i).getCount();
        }
        return total;
    }

    public boolean isEmpty()
    {
        for (ItemStack stack : items)
        {
            if (!stack.isEmpty())
            {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj == this)
        {
            return true;
        }
        if (!(obj instanceof BackpackContents that))
        {
            return false;
        }
        for (int i = 0; i < SLOTS; i++)
        {
            if (!ItemStack.matches(items.get(i), that.items.get(i)))
            {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode()
    {
        int hash = 1;
        for (ItemStack stack : items)
        {
            hash = 31 * hash + ItemStack.hashItemAndComponents(stack);
        }
        return hash;
    }
}
