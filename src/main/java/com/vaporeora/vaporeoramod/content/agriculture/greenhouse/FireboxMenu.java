package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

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
 * Firebox GUI: one fuel slot plus synced data for the water tank, heat buffer,
 * target temperature, burn progress and status.
 */
public class FireboxMenu extends AbstractContainerMenu
{
    public static final int MACHINE_SLOTS = 1;
    public static final int PLAYER_START = MACHINE_SLOTS;
    public static final int PLAYER_END = MACHINE_SLOTS + 36;

    private final FireboxBlockEntity firebox;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[9];

    public FireboxMenu(int containerId, Inventory playerInventory, FireboxBlockEntity firebox)
    {
        super(ModMenus.FIREBOX.get(), containerId);
        this.firebox = firebox;
        this.pos = firebox.getBlockPos();

        addSlot(new SlotItemHandler(firebox.getInventory(), FireboxBlockEntity.SLOT_FUEL, 26, 20));

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 104 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 162));
        }

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (firebox.getLevel() != null && !firebox.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> heatPermille();
                        case 1 -> firebox.getWaterTank().getFluidAmount();
                        case 2 -> firebox.getWaterTank().getCapacity();
                        case 3 -> Math.round(firebox.getTargetTemperature());
                        case 4 -> firebox.getBurnPermille();
                        case 5 -> firebox.getStatus().ordinal();
                        case 6 -> firebox.isLit() ? 1 : 0;
                        case 7 -> firebox.isConnected() ? 1 : 0;
                        case 8 -> Math.round(firebox.getCurrentGreenhouseTemperature() * 100f);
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
                return 9;
            }
        };
        addDataSlots(data);
    }

    public FireboxMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (FireboxBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    private int heatPermille()
    {
        final float capacity = com.vaporeora.vaporeoramod.Config.FIREBOX_HEAT_BUFFER_CAPACITY.get();
        return capacity <= 0 ? 0 : Math.round(firebox.getHeatBuffer() * 1000f / capacity);
    }

    public int getHeatPermille()
    {
        return Math.max(0, Math.min(1000, data.get(0)));
    }

    public int getWaterAmount()
    {
        return Math.max(0, data.get(1));
    }

    public int getWaterCapacity()
    {
        return Math.max(1, data.get(2));
    }

    public int getTargetTemperature()
    {
        return data.get(3);
    }

    public int getBurnPermille()
    {
        return Math.max(0, Math.min(1000, data.get(4)));
    }

    public FireboxStatus getStatus()
    {
        final int ordinal = Math.max(0, Math.min(data.get(5), FireboxStatus.values().length - 1));
        return FireboxStatus.values()[ordinal];
    }

    public boolean isLit()
    {
        return data.get(6) != 0;
    }

    public boolean isConnected()
    {
        return data.get(7) != 0;
    }

    public float getCurrentGreenhouseTemperature()
    {
        return data.get(8) / 100f;
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        final int delta = switch (id)
        {
            case 0 -> -10;
            case 1 -> -1;
            case 2 -> 1;
            case 3 -> 10;
            default -> 0;
        };
        if (delta == 0)
        {
            return false;
        }
        firebox.adjustTarget(delta);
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
        else if (!moveItemStackTo(stack, 0, MACHINE_SLOTS, false))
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
        return stillValid(net.minecraft.world.inventory.ContainerLevelAccess.create(
            firebox.getLevel(), pos), player, firebox.getBlockState().getBlock());
    }
}
