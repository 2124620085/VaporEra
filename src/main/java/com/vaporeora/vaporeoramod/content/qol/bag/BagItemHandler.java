package com.vaporeora.vaporeoramod.content.qol.bag;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.qol.container.BagContents;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Item handler backed by the {@link BagContents} component on a bag stack.
 * Enforces the bag's item filter and its total TFC weight capacity.
 */
public class BagItemHandler implements IItemHandlerModifiable
{
    private final ItemStack bagStack;
    private final BagItem bagItem;

    public BagItemHandler(ItemStack bagStack, BagItem bagItem)
    {
        this.bagStack = bagStack;
        this.bagItem = bagItem;
    }

    private BagContents contents()
    {
        return bagStack.getOrDefault(ModDataComponents.BAG_CONTENTS, BagContents.EMPTY);
    }

    private void setContents(BagContents contents)
    {
        bagStack.set(ModDataComponents.BAG_CONTENTS, contents);
    }

    @Override
    public int getSlots()
    {
        return BagContents.SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot)
    {
        return contents().get(slot);
    }

    @Override
    public void setStackInSlot(int slot, ItemStack stack)
    {
        setContents(contents().with(slot, stack.isEmpty() ? ItemStack.EMPTY : stack.copy()));
    }

    @Override
    public int getSlotLimit(int slot)
    {
        return 64;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack)
    {
        return bagItem.getType().matches(stack);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
    {
        if (stack.isEmpty() || !isItemValid(slot, stack))
        {
            return stack;
        }

        final BagContents contents = contents();
        final ItemStack existing = contents.get(slot);
        if (!existing.isEmpty() && !ItemStack.isSameItemSameComponents(existing, stack))
        {
            return stack;
        }

        final int perItem = BagContents.weightOf(stack);
        final int capacity = Math.max(0, Config.BAG_CAPACITY_WEIGHT.get());
        final int currentWeight = contents.totalWeight();
        final int maxByWeight = perItem <= 0 ? stack.getCount() : Math.max(0, (capacity - currentWeight) / perItem);
        final int slotLimit = Math.min(stack.getMaxStackSize(), getSlotLimit(slot));
        final int maxInSlot = Math.max(0, slotLimit - existing.getCount());
        final int inserted = Math.min(stack.getCount(), Math.min(maxInSlot, maxByWeight));
        if (inserted <= 0)
        {
            return stack;
        }

        if (!simulate)
        {
            final ItemStack newStack = existing.isEmpty()
                ? stack.copyWithCount(inserted)
                : existing.copyWithCount(existing.getCount() + inserted);
            setContents(contents.with(slot, newStack));
        }

        return inserted >= stack.getCount() ? ItemStack.EMPTY : stack.copyWithCount(stack.getCount() - inserted);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate)
    {
        if (amount <= 0)
        {
            return ItemStack.EMPTY;
        }
        final BagContents contents = contents();
        final ItemStack existing = contents.get(slot);
        if (existing.isEmpty())
        {
            return ItemStack.EMPTY;
        }
        final int extracted = Math.min(amount, existing.getCount());
        final ItemStack result = existing.copyWithCount(extracted);
        if (!simulate)
        {
            setContents(contents.with(slot, existing.getCount() > extracted
                ? existing.copyWithCount(existing.getCount() - extracted)
                : ItemStack.EMPTY));
        }
        return result;
    }

    /**
     * Insert into the first matching slots, used by the active-pickup event.
     */
    public ItemStack insertAnywhere(ItemStack stack, boolean simulate)
    {
        return ItemHandlerHelper.insertItem(this, stack, simulate);
    }
}
