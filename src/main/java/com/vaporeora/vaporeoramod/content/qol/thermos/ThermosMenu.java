package com.vaporeora.vaporeoramod.content.qol.thermos;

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
 * 16-slot thermos GUI. The player inventory is shifted down, so the screen is
 * 176x186. Heat is refreshed on open and once per second while the menu is
 * open, so the displayed tooltips do not drift.
 */
public class ThermosMenu extends ItemStackContainer
{
    private final ThermosItemHandler handler;
    private int refreshTimer;

    private ThermosMenu(int id, Inventory playerInventory, ItemStack stack, InteractionHand hand, int slot)
    {
        super(ModMenus.THERMOS.get(), id, playerInventory, stack, hand, slot);
        this.handler = new ThermosItemHandler(stack);
    }

    public static ThermosMenu create(ItemStack stack, InteractionHand hand, int slot, Inventory inventory, int id)
    {
        if (!inventory.player.level().isClientSide())
        {
            ThermosHeat.refreshAll(stack);
        }
        return new ThermosMenu(id, inventory, stack, hand, slot).init(inventory, 20);
    }

    public static ThermosMenu create(int id, Inventory inventory, FriendlyByteBuf data)
    {
        final ItemStackContainerProvider.Info info = ItemStackContainerProvider.read(data, inventory);
        return create(info.stack(), info.hand(), info.slot(), inventory, id);
    }

    public int getInsulationPercent()
    {
        return (int) Math.round(com.vaporeora.vaporeoramod.Config.THERMOS_INSULATION.get() * 100.0);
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
    public void broadcastChanges()
    {
        if (player != null && !player.level().isClientSide() && ++refreshTimer % 20 == 0)
        {
            final ItemStack target = getTargetStack();
            if (target.getItem() instanceof ThermosItem)
            {
                ThermosHeat.refreshAll(target);
            }
        }
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player)
    {
        final ItemStack target = getTargetStack();
        if (!player.level().isClientSide() && target.getItem() instanceof ThermosItem)
        {
            ThermosHeat.refreshAll(target);
        }
        super.removed(player);
    }

    @Override
    public boolean stillValid(Player player)
    {
        return super.stillValid(player) && getTargetStack().getItem() instanceof ThermosItem;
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
