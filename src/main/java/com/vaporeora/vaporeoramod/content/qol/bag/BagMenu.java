package com.vaporeora.vaporeoramod.content.qol.bag;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.dries007.tfc.common.container.ItemStackContainer;
import net.dries007.tfc.common.container.ItemStackContainerProvider;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * 16-slot GUI for the filtered bags. The player inventory is shifted down to
 * make room for a 4x4 grid, so the screen is 176x186.
 */
public class BagMenu extends ItemStackContainer
{
    private final BagItem bagItem;
    private final BagItemHandler handler;

    private BagMenu(int id, Inventory playerInventory, ItemStack stack, InteractionHand hand, int slot)
    {
        super(ModMenus.BAG.get(), id, playerInventory, stack, hand, slot);
        this.bagItem = (BagItem) stack.getItem();
        this.handler = new BagItemHandler(stack, bagItem);
    }

    public static BagMenu create(ItemStack stack, InteractionHand hand, int slot, Inventory inventory, int id)
    {
        return new BagMenu(id, inventory, stack, hand, slot).init(inventory, 20);
    }

    public static BagMenu create(int id, Inventory inventory, FriendlyByteBuf data)
    {
        final ItemStackContainerProvider.Info info = ItemStackContainerProvider.read(data, inventory);
        return create(info.stack(), info.hand(), info.slot(), inventory, id);
    }

    public int getWeight()
    {
        return bagItem.getContents(getTargetStack()).totalWeight();
    }

    public int getCapacity()
    {
        return com.vaporeora.vaporeoramod.Config.BAG_CAPACITY_WEIGHT.get();
    }

    @Override
    protected void addContainerSlots()
    {
        for (int row = 0; row < 4; row++)
        {
            for (int col = 0; col < 4; col++)
            {
                addSlot(new SlotItemHandler(handler, row * 4 + col, 17 + col * 18, 17 + row * 18));
            }
        }
    }

    @Override
    public boolean stillValid(Player player)
    {
        return super.stillValid(player) && getTargetStack().getItem() == bagItem;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        final Slot slot = slots.get(index);
        if (!slot.hasItem())
        {
            return ItemStack.EMPTY;
        }

        final ItemStack stack = slot.getItem();
        final ItemStack copy = stack.copy();

        if (index < 16)
        {
            if (!moveItemStackTo(stack, 16, 52, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (!moveItemStackTo(stack, 0, 16, false))
            {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty())
        {
            slot.setByPlayer(ItemStack.EMPTY);
        }
        else
        {
            slot.setChanged();
        }

        return copy;
    }
}
