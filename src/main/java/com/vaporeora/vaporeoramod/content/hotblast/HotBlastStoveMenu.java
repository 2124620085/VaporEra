package com.vaporeora.vaporeoramod.content.hotblast;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Hot blast stove GUI: fuel slot, melting trough slot, and a 20-position valve.
 * Deliberately no precise temperature is exposed; the metal in the melting
 * trough shows its own TFC heat state when hovered.
 */
public class HotBlastStoveMenu extends AbstractContainerMenu
{
    public static final int MACHINE_SLOTS = 2;
    public static final int PLAYER_START = MACHINE_SLOTS;
    public static final int PLAYER_END = MACHINE_SLOTS + 36;

    private final HotBlastStoveBlockEntity stove;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[10];

    public HotBlastStoveMenu(int containerId, Inventory playerInventory, HotBlastStoveBlockEntity stove)
    {
        super(ModMenus.HOT_BLAST_STOVE.get(), containerId);
        this.stove = stove;
        this.pos = stove.getBlockPos();

        addSlot(new SlotItemHandler(stove.getInventory(), HotBlastStoveBlockEntity.SLOT_FUEL, 26, 20));
        addSlot(new SlotItemHandler(stove.getInventory(), HotBlastStoveBlockEntity.SLOT_MELT, 62, 20));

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

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (stove.getLevel() != null && !stove.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> stove.getValve();
                        case 1 -> stove.isLit() ? 1 : 0;
                        case 2 -> stove.getBurnPermille();
                        case 3 -> stove.getMeltProgress();
                        case 4 -> stove.getMeltHeatOrdinal();
                        case 5 -> stove.getMeltTime();
                        case 6 -> stove.getAirTicks();
                        case 7 -> stove.getValve();
                        case 8 -> HotBlastStoveBlockEntity.VALVE_MAX;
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

    public HotBlastStoveMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (HotBlastStoveBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getValve()
    {
        return data.get(0);
    }

    public boolean isLit()
    {
        return data.get(1) != 0;
    }

    public int getBurnPermille()
    {
        return Math.max(0, Math.min(1000, data.get(2)));
    }

    public int getMeltProgress()
    {
        return Math.max(0, data.get(3));
    }

    public int getMeltHeatOrdinal()
    {
        return data.get(4);
    }

    public int getMeltTime()
    {
        return Math.max(1, data.get(5));
    }

    public int getAirTicks()
    {
        return Math.max(0, data.get(6));
    }

    public int getValveMax()
    {
        return Math.max(1, data.get(8));
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        final int delta = switch (id)
        {
            case 0 -> -1;
            case 1 -> 1;
            case 2 -> -stove.getValve();
            case 3 -> HotBlastStoveBlockEntity.VALVE_MAX - stove.getValve();
            default -> 0;
        };
        if (delta == 0)
        {
            return false;
        }
        stove.adjustValve(delta);
        return true;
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

        if (index < MACHINE_SLOTS)
        {
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_END, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (HotBlastStoveBlockEntity.isFuel(stack))
            {
                if (!moveItemStackTo(stack, HotBlastStoveBlockEntity.SLOT_FUEL,
                    HotBlastStoveBlockEntity.SLOT_FUEL + 1, false))
                {
                    return ItemStack.EMPTY;
                }
            }
            else if (HotBlastStoveBlockEntity.isMeltable(stack))
            {
                if (!moveItemStackTo(stack, HotBlastStoveBlockEntity.SLOT_MELT,
                    HotBlastStoveBlockEntity.SLOT_MELT + 1, false))
                {
                    return ItemStack.EMPTY;
                }
            }
            else
            {
                return ItemStack.EMPTY;
            }
        }

        if (stack.isEmpty())
        {
            slot.set(ItemStack.EMPTY);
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
        return stillValid(ContainerLevelAccess.create(stove.getLevel(), pos), player, stove.getBlockState().getBlock());
    }
}
