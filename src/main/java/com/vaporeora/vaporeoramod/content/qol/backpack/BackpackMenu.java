package com.vaporeora.vaporeoramod.content.qol.backpack;

import java.util.EnumSet;
import java.util.Set;
import com.vaporeora.vaporeoramod.content.qol.container.BackpackContents;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

/**
 * 9-slot backpack GUI: one unique tool slot, one unique fluid slot, and seven
 * general slots. The menu is backed by either the backpack stack equipped in
 * the Curios back slot (opened with B) or the backpack stack held in a hand
 * (opened with right-click). If that stack is removed, {@link #stillValid(Player)}
 * closes the menu.
 */
public class BackpackMenu extends AbstractContainerMenu
{
    private static final Set<ClickType> ILLEGAL_HELD_STACK_CLICKS =
        EnumSet.of(ClickType.QUICK_MOVE, ClickType.PICKUP, ClickType.THROW, ClickType.SWAP);

    private final BackpackItemHandler handler;
    private final int protectedSlot;

    public BackpackMenu(int id, Inventory playerInventory, String slotId, int curioIndex)
    {
        this(id, playerInventory, new BackpackItemHandler(curiosStacks(playerInventory, slotId), curioIndex), -1);
    }

    public BackpackMenu(int id, Inventory playerInventory, InteractionHand hand)
    {
        this(id, playerInventory, new BackpackItemHandler(playerInventory.player, hand),
            hand == InteractionHand.MAIN_HAND ? 36 + playerInventory.selected : -1);
    }

    private BackpackMenu(int id, Inventory playerInventory, BackpackItemHandler handler, int protectedSlot)
    {
        super(ModMenus.BACKPACK.get(), id);
        this.handler = handler;
        this.protectedSlot = protectedSlot;

        // 3x3 grid: tool, fluid, general / 3 general / 3 general.
        addSlot(new SlotItemHandler(handler, 0, 26, 20));
        addSlot(new SlotItemHandler(handler, 1, 44, 20));
        addSlot(new SlotItemHandler(handler, 2, 62, 20));
        addSlot(new SlotItemHandler(handler, 3, 26, 38));
        addSlot(new SlotItemHandler(handler, 4, 44, 38));
        addSlot(new SlotItemHandler(handler, 5, 62, 38));
        addSlot(new SlotItemHandler(handler, 6, 26, 56));
        addSlot(new SlotItemHandler(handler, 7, 44, 56));
        addSlot(new SlotItemHandler(handler, 8, 62, 56));

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 142));
        }
    }

    private static @Nullable IDynamicStackHandler curiosStacks(Inventory playerInventory, String slotId)
    {
        return CuriosApi.getCuriosInventory(playerInventory.player)
            .flatMap(handler -> handler.getStacksHandler(slotId))
            .map(ICurioStacksHandler::getStacks)
            .orElse(null);
    }

    public static BackpackMenu create(int id, Inventory playerInventory, FriendlyByteBuf data)
    {
        if (data.readBoolean())
        {
            return new BackpackMenu(id, playerInventory, InteractionHand.values()[data.readVarInt()]);
        }
        return new BackpackMenu(id, playerInventory, data.readUtf(), data.readVarInt());
    }

    public int getGeneralWeight()
    {
        return handler.getGeneralWeight();
    }

    public int getGeneralCapacity()
    {
        return handler.getGeneralCapacity();
    }

    public ItemStack getFluidSlotStack()
    {
        return handler.getStackInSlot(BackpackContents.FLUID_SLOT);
    }

    @Override
    public boolean stillValid(Player player)
    {
        return handler.backpack().getItem() instanceof WovenBackpackItem;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player)
    {
        // While opened from a hand, never let the backpack stack itself leave that
        // hand slot through the menu (pickup, throw, shift-click, or hotbar swap).
        if (protectedSlot >= 0 && (
            (slotId == protectedSlot && ILLEGAL_HELD_STACK_CLICKS.contains(clickType)) ||
            (button == protectedSlot && clickType == ClickType.SWAP) ||
            clickType == ClickType.PICKUP_ALL))
        {
            return;
        }
        super.clicked(slotId, button, clickType, player);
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

        if (index < 9)
        {
            if (!moveItemStackTo(stack, 9, 45, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (!moveItemStackTo(stack, 0, 9, false))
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
