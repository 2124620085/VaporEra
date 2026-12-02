package com.vaporeora.vaporeoramod.content.qol.container;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import com.mojang.serialization.Codec;
import net.dries007.tfc.common.component.size.ItemSizeManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * Contents of the 16-slot filtered bags. This is stored directly on the bag
 * item stack, so the bag keeps its contents when moved around the inventory.
 *
 * <p>The 16 slots are for organization; the real capacity limit is expressed
 * in TFC weight units and enforced by {@link BagItemHandler}.</p>
 */
public record BagContents(List<ItemStack> items)
{
    public static final int SLOTS = 16;
    public static final BagContents EMPTY = new BagContents(Collections.nCopies(SLOTS, ItemStack.EMPTY));

    public static final Codec<BagContents> CODEC =
        ItemStack.OPTIONAL_CODEC.listOf(SLOTS, SLOTS).xmap(BagContents::new, BagContents::items);

    public static final StreamCodec<RegistryFriendlyByteBuf, BagContents> STREAM_CODEC =
        ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(SLOTS))
            .map(BagContents::new, BagContents::items);

    public BagContents
    {
        items = List.copyOf(items);
    }

    public ItemStack get(int slot)
    {
        return items.get(slot);
    }

    public BagContents with(int slot, ItemStack stack)
    {
        final List<ItemStack> copy = new ArrayList<>(items);
        copy.set(slot, stack);
        return new BagContents(copy);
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

    /**
     * TFC weight of one item: 64 / max stack size. Seeds are 1, ore blocks 2,
     * ingots 4, tools 64. Everything in a bag costs weight, including the
     * contents of a stack.
     */
    public static int weightOf(ItemStack stack)
    {
        if (stack.isEmpty())
        {
            return 0;
        }
        final int stackSize = ItemSizeManager.get(stack).getWeight(stack).stackSize;
        return Math.max(1, 64 / stackSize);
    }

    public static int totalWeight(List<ItemStack> items)
    {
        int total = 0;
        for (ItemStack stack : items)
        {
            total += weightOf(stack) * stack.getCount();
        }
        return total;
    }

    public int totalWeight()
    {
        return totalWeight(items);
    }

    @Override
    public boolean equals(Object obj)
    {
        if (obj == this)
        {
            return true;
        }
        if (!(obj instanceof BagContents that))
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

    @Override
    public String toString()
    {
        return "BagContents" + items;
    }
}
