package com.vaporeora.vaporeoramod.content.steelmaking;

import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

final class RegrowthCrucibleTransfer
{
    private RegrowthCrucibleTransfer() {}

    static boolean move(CrucibleBlockEntity crucible, boolean simulate, ItemStack... products)
    {
        IItemHandlerModifiable inventory = crucible.getInventory();
        ItemStack[] planned = new ItemStack[CrucibleBlockEntity.SLOT_INPUT_END + 1];
        for (int slot = CrucibleBlockEntity.SLOT_INPUT_START; slot < planned.length; slot++)
        {
            planned[slot] = inventory.getStackInSlot(slot).copy();
        }
        for (ItemStack product : products)
        {
            if (product.isEmpty()) continue;
            int remaining = product.getCount();
            for (int pass = 0; pass < 2 && remaining > 0; pass++)
            {
                for (int slot = CrucibleBlockEntity.SLOT_INPUT_START; slot < planned.length && remaining > 0; slot++)
                {
                    ItemStack current = planned[slot];
                    if (pass == 0 ? current.isEmpty() || !ItemStack.isSameItemSameComponents(current, product) : !current.isEmpty()) continue;
                    int limit = Math.min(product.getMaxStackSize(), crucible.getSlotStackLimit(slot));
                    int moved = Math.min(remaining, Math.max(0, limit - current.getCount()));
                    if (moved == 0) continue;
                    planned[slot] = product.copyWithCount(current.getCount() + moved);
                    remaining -= moved;
                }
            }
            if (remaining > 0) return false;
        }
        if (!simulate)
        {
            for (int slot = CrucibleBlockEntity.SLOT_INPUT_START; slot < planned.length; slot++)
            {
                if (!ItemStack.matches(inventory.getStackInSlot(slot), planned[slot])) inventory.setStackInSlot(slot, planned[slot]);
            }
            crucible.setChanged();
        }
        return true;
    }
}
