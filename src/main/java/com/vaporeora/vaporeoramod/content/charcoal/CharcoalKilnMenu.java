package com.vaporeora.vaporeoramod.content.charcoal;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * 9 log slots on the left, three output slots on the right, and a status area
 * with progress, tar buffer and the blockage warning.
 */
public class CharcoalKilnMenu extends AbstractContainerMenu
{
    public static final int INPUT_SLOTS = CharcoalKilnBlockEntity.INPUT_SLOTS;
    public static final int OUTPUT_SLOTS = CharcoalKilnBlockEntity.OUTPUT_SLOTS;
    public static final int MACHINE_SLOTS = CharcoalKilnBlockEntity.TOTAL_SLOTS;
    public static final int PLAYER_START = MACHINE_SLOTS;
    public static final int PLAYER_END = MACHINE_SLOTS + 36;

    private final CharcoalKilnBlockEntity kiln;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[10];

    public CharcoalKilnMenu(int containerId, Inventory playerInventory, CharcoalKilnBlockEntity kiln)
    {
        super(ModMenus.CHARCOAL_KILN.get(), containerId);
        this.kiln = kiln;
        this.pos = kiln.getBlockPos();

        for (int i = 0; i < INPUT_SLOTS; i++)
        {
            final int col = i % 3;
            final int row = i / 3;
            addSlot(new SlotItemHandler(kiln.getInventory(), i, 44 + col * 18, 18 + row * 18)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return !isLit() && kiln.getInventory().isItemValid(getContainerSlot(), stack);
                }

                @Override
                public boolean mayPickup(Player player)
                {
                    return !isLit();
                }
            });
        }

        for (int i = 0; i < OUTPUT_SLOTS; i++)
        {
            addSlot(new SlotItemHandler(kiln.getInventory(), INPUT_SLOTS + i, 124, 18 + i * 18)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return false;
                }
            });
        }

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 110 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 168));
        }

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (kiln.getLevel() != null && !kiln.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> kiln.getProgress();
                        case 1 -> kiln.getProgressMax();
                        case 2 -> kiln.getTarBuffer();
                        case 3 -> kiln.getTarCapacity();
                        case 4 -> kiln.isBlocked() ? 1 : 0;
                        case 5 -> kiln.getStructureMissing();
                        case 6 -> kiln.isLit() ? 1 : 0;
                        case 7 -> kiln.getLogCount();
                        case 8 -> kiln.isDone() ? 1 : 0;
                        case 9 -> kiln.getCapacity();
                        default -> 0;
                    };
                }
                return index >= 0 && index < syncedData.length ? syncedData[index] : 0;
            }

            @Override
            public void set(int index, int value)
            {
                if (index >= 0 && index < syncedData.length)
                {
                    syncedData[index] = value;
                }
            }

            @Override
            public int getCount()
            {
                return 10;
            }
        };
        addDataSlots(data);
    }

    public CharcoalKilnMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (CharcoalKilnBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgress()
    {
        return data.get(0);
    }

    public int getProgressMax()
    {
        return Math.max(1, data.get(1));
    }

    public int getTarBuffer()
    {
        return data.get(2);
    }

    public int getTarCapacity()
    {
        return Math.max(1, data.get(3));
    }

    public boolean isBlocked()
    {
        return data.get(4) != 0;
    }

    public int getStructureMissing()
    {
        return data.get(5);
    }

    public boolean isLit()
    {
        return data.get(6) != 0;
    }

    public int getLogCount()
    {
        return data.get(7);
    }

    public boolean isDone()
    {
        return data.get(8) != 0;
    }

    public int getCapacity()
    {
        return Math.max(1, data.get(9));
    }

    public int getRemainingSeconds()
    {
        return Math.max(0, (getProgressMax() - getProgress() + 19) / 20);
    }

    /**
     * True when at least one product slot still holds items. Used so the
     * "finished" message disappears once the player has taken everything,
     * even before new logs are inserted.
     */
    public boolean hasProducts()
    {
        for (int i = INPUT_SLOTS; i < MACHINE_SLOTS; i++)
        {
            if (slots.get(i).hasItem())
            {
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        if (index >= 0 && index < INPUT_SLOTS && isLit())
        {
            return ItemStack.EMPTY;
        }

        final Slot slot = slots.get(index);
        if (!slot.hasItem())
        {
            return ItemStack.EMPTY;
        }

        final ItemStack stack = slot.getItem();
        final ItemStack copy = stack.copy();

        if (index < MACHINE_SLOTS)
        {
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_END, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (!moveItemStackTo(stack, 0, INPUT_SLOTS, false))
        {
            return ItemStack.EMPTY;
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

    @Override
    public boolean stillValid(Player player)
    {
        return player.level().getBlockEntity(pos) == kiln
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
