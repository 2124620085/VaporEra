package com.vaporeora.vaporeoramod.content.agriculture.compost;

import com.vaporeora.vaporeoramod.Config;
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
 * Eight machine slots (fuel, green, brown, four additives, output) plus the
 * player inventory. Progress, temperature, water and status use ContainerData;
 * progress is scaled to 0-1000 so it always fits the synced short range.
 */
public class CompostTowerMenu extends AbstractContainerMenu
{
    public static final int MACHINE_SLOTS = CompostTowerBlockEntity.SLOT_COUNT;
    public static final int PLAYER_START = MACHINE_SLOTS;
    public static final int PLAYER_END = MACHINE_SLOTS + 36;

    private final CompostTowerBlockEntity tower;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[8];

    public CompostTowerMenu(int containerId, Inventory playerInventory, CompostTowerBlockEntity tower)
    {
        super(ModMenus.COMPOST_TOWER.get(), containerId);
        this.tower = tower;
        this.pos = tower.getBlockPos();

        // Visual order: green, brown, fuel (fuel is the third/bottom slot).
        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_FUEL, 26, 56));
        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_GREEN, 26, 20));
        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_BROWN, 26, 38));

        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_ADDITIVE_1, 70, 20));
        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_ADDITIVE_2, 88, 20));
        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_ADDITIVE_3, 70, 38));
        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_ADDITIVE_4, 88, 38));

        addSlot(new SlotItemHandler(tower.getInventory(), CompostTowerBlockEntity.SLOT_OUTPUT, 134, 38)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        });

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
                if (tower.getLevel() != null && !tower.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> tower.getProgressPermille();
                        case 1 -> tower.getTemperature();
                        case 2 -> tower.getWaterPermille();
                        case 3 -> tower.getStatus().ordinal();
                        case 4 -> tower.isLit() ? 1 : 0;
                        case 5 -> tower.isTurned() ? 1 : 0;
                        case 6 -> tower.getBurnPermille();
                        case 7 -> tower.getRatRiskPermille();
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
                return 8;
            }
        };
        addDataSlots(data);
    }

    public CompostTowerMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (CompostTowerBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgressPermille()
    {
        return Math.max(0, Math.min(1000, data.get(0)));
    }

    public int getTemperature()
    {
        return Math.max(0, data.get(1));
    }

    public int getWaterPermille()
    {
        return Math.max(0, Math.min(1000, data.get(2)));
    }

    public int getWaterCapacity()
    {
        return Math.max(1, Config.COMPOST_TOWER_WATER_CAPACITY.get());
    }

    public int getWaterAmount()
    {
        return getWaterPermille() * getWaterCapacity() / 1000;
    }

    public CompostTowerStatus getStatus()
    {
        final int ordinal = Math.max(0, Math.min(data.get(3), CompostTowerStatus.values().length - 1));
        return CompostTowerStatus.values()[ordinal];
    }

    public boolean isLit()
    {
        return data.get(4) != 0;
    }

    public boolean isTurned()
    {
        return data.get(5) != 0;
    }

    public int getBurnPermille()
    {
        return Math.max(0, Math.min(1000, data.get(6)));
    }

    public int getRatRiskPermille()
    {
        return Math.max(0, Math.min(1000, data.get(7)));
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
        else if (!moveItemStackTo(stack, 0, CompostTowerBlockEntity.SLOT_OUTPUT, false))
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
        return player.level().getBlockEntity(pos) == tower
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }
}
