package com.vaporeora.vaporeoramod.content.hammer;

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
 * Three supply slots (hammer, fuel, flux) and the player inventory. All
 * machine state is exposed through ContainerData; the screen renders it as
 * icons and bars without text.
 */
public class MechanicalHammerMenu extends AbstractContainerMenu
{
    public static final int MACHINE_SLOTS = 3;
    public static final int PLAYER_START = MACHINE_SLOTS;
    public static final int PLAYER_END = MACHINE_SLOTS + 36;

    private final MechanicalHammerBlockEntity machine;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[7];

    public MechanicalHammerMenu(int containerId, Inventory playerInventory, MechanicalHammerBlockEntity machine)
    {
        super(ModMenus.MECHANICAL_HAMMER.get(), containerId);
        this.machine = machine;
        this.pos = machine.getBlockPos();

        addSlot(new SlotItemHandler(machine.getInventory(), 0, 26, 20));
        addSlot(new SlotItemHandler(machine.getFuelInventory(), 0, 62, 20));
        addSlot(new SlotItemHandler(machine.getFluxInventory(), 0, 98, 20));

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
                if (machine.getLevel() != null && !machine.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> machine.getTemperature();
                        case 1 -> machine.getBurnTicks();
                        case 2 -> machine.getBurnDuration();
                        case 3 -> machine.getProgress();
                        case 4 -> machine.getTotalStrikes();
                        case 5 -> machine.getStatus().ordinal();
                        case 6 -> machine.isLit() ? 1 : 0;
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
                return 7;
            }
        };
        addDataSlots(data);
    }

    public MechanicalHammerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (MechanicalHammerBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getTemperature()
    {
        return Math.max(0, data.get(0));
    }

    public int getBurnTicks()
    {
        return Math.max(0, data.get(1));
    }

    public int getBurnDuration()
    {
        return Math.max(1, data.get(2));
    }

    public int getProgress()
    {
        return Math.max(0, data.get(3));
    }

    public int getProgressMax()
    {
        return Math.max(1, data.get(4));
    }

    public MechanicalHammerStatus getStatus()
    {
        final int ordinal = Math.max(0, Math.min(data.get(5), MechanicalHammerStatus.values().length - 1));
        return MechanicalHammerStatus.values()[ordinal];
    }

    public boolean isLit()
    {
        return data.get(6) != 0;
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
        return player.level().getBlockEntity(pos) == machine
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
