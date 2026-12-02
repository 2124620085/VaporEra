package com.vaporeora.vaporeoramod.content.food.canning;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Retort GUI: nine can slots, a water tank gauge, a coarse heat state, a
 * progress bar, and pressure/start/extract controls. No precise temperature
 * is shown.
 */
public class RetortMenu extends AbstractContainerMenu
{
    public static final int MACHINE_SLOTS = 10;
    public static final int PLAYER_START = MACHINE_SLOTS;
    public static final int PLAYER_END = MACHINE_SLOTS + 36;

    private final RetortBlockEntity retort;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[11];

    public RetortMenu(int containerId, Inventory playerInventory, RetortBlockEntity retort)
    {
        super(ModMenus.RETORT.get(), containerId);
        this.retort = retort;
        this.pos = retort.getBlockPos();

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 3; col++)
            {
                addSlot(new CanSlot(col + row * 3,
                    26 + col * 18, 17 + row * 18));
            }
        }
        addSlot(new SlotItemHandler(retort.getInventory(), RetortBlockEntity.VALVE_SLOT, 150, 58));

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 112 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 170));
        }

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (retort.getLevel() != null && !retort.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> retort.getProgress();
                        case 1 -> retort.getMaxProgress();
                        case 2 -> retort.isPressure() ? 1 : 0;
                        case 3 -> retort.getWaterTank().getFluidAmount();
                        case 4 -> retort.getWaterTank().getCapacity();
                        case 5 -> retort.isRunning() ? 1 : 0;
                        case 6 -> retort.isFinished() ? 1 : 0;
                        case 7 -> retort.getDisplayTemperature();
                        case 8 -> retort.getStatus().ordinal();
                        case 9 -> retort.countCans();
                        case 10 -> retort.getPressureValue();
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
                return 11;
            }
        };
        addDataSlots(data);
    }

    public RetortMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (RetortBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgress()
    {
        return Math.max(0, data.get(0));
    }

    public int getMaxProgress()
    {
        return Math.max(1, data.get(1));
    }

    public boolean isPressure()
    {
        return data.get(2) != 0;
    }

    public int getWaterAmount()
    {
        return Math.max(0, data.get(3));
    }

    public int getWaterCapacity()
    {
        return Math.max(1, data.get(4));
    }

    public boolean isRunning()
    {
        return data.get(5) != 0;
    }

    public boolean isFinished()
    {
        return data.get(6) != 0;
    }

    /** 0–200°C, used only to scale the GUI heat bar. */
    public int getTemperatureValue()
    {
        return Math.max(0, Math.min(200, data.get(7)));
    }

    public RetortBlockEntity.RetortStatus getStatus()
    {
        final int ordinal = Math.max(0, Math.min(data.get(8), RetortBlockEntity.RetortStatus.values().length - 1));
        return RetortBlockEntity.RetortStatus.values()[ordinal];
    }

    public int getCanCount()
    {
        return Math.max(0, data.get(9));
    }

    /** 0–100, used only to scale the GUI pressure bar. */
    public int getPressure()
    {
        return Math.max(0, Math.min(100, data.get(10)));
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        return switch (id)
        {
            case 0 ->
            {
                retort.togglePressure(player);
                yield true;
            }
            case 1 -> retort.startBatch(player);
            case 2 ->
            {
                retort.extract(player);
                yield true;
            }
            default -> false;
        };
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player)
    {
        // Mirrors TFC's sealed large vessel: while the batch is running (or
        // finished but not yet taken out) the nine can slots reject all clicks.
        if (slotId >= 0 && slotId < RetortBlockEntity.CAN_SLOTS && cansLocked())
        {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    private boolean cansLocked()
    {
        return isRunning() || isFinished();
    }

    private final class CanSlot extends SlotItemHandler
    {
        CanSlot(int index, int x, int y)
        {
            super(retort.getInventory(), index, x, y);
        }

        @Override
        public boolean mayPickup(Player player)
        {
            return !cansLocked();
        }

        @Override
        public boolean mayPlace(ItemStack stack)
        {
            return !cansLocked() && super.mayPlace(stack);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        final Slot slot = slots.get(index);
        if (cansLocked()
            && (index < RetortBlockEntity.CAN_SLOTS || RetortBlockEntity.isValidCan(slot.getItem())))
        {
            return ItemStack.EMPTY;
        }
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
        else if (RetortBlockEntity.isReliefValve(stack))
        {
            if (!moveItemStackTo(stack, RetortBlockEntity.VALVE_SLOT,
                RetortBlockEntity.VALVE_SLOT + 1, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (RetortBlockEntity.isValidCan(stack))
        {
            if (!moveItemStackTo(stack, 0, RetortBlockEntity.CAN_SLOTS, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            return ItemStack.EMPTY;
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
        return stillValid(ContainerLevelAccess.create(retort.getLevel(), pos), player,
            retort.getBlockState().getBlock());
    }
}
