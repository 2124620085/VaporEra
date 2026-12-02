package com.vaporeora.vaporeoramod.content.food.smoking;

import com.vaporeora.vaporeoramod.registry.ModItems;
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

public class SmokingOvenMenu extends AbstractContainerMenu
{
    private static final int DATA_COUNT = 5;
    private static final int PLAYER_INVENTORY_START = SmokingOvenBlockEntity.SLOT_COUNT;

    private final SmokingOvenBlockEntity oven;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[DATA_COUNT];

    public SmokingOvenMenu(int containerId, Inventory playerInventory, SmokingOvenBlockEntity oven)
    {
        super(ModMenus.SMOKING_OVEN.get(), containerId);
        this.oven = oven;
        this.pos = oven.getBlockPos();

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 3; col++)
            {
                final int slot = row * 3 + col;
                addSlot(new SlotItemHandler(oven.getInventory(), slot, 26 + col * 18, 18 + row * 18)
                {
                    @Override
                    public boolean mayPlace(ItemStack stack)
                    {
                        return SmokingOvenBlockEntity.isInputValid(stack);
                    }
                });
            }
        }

        addSlot(new SlotItemHandler(oven.getInventory(), SmokingOvenBlockEntity.FUEL_SLOT, 116, 36)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return stack.is(ModItems.WOOD_CHIPS.get());
            }
        });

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
                if (oven.getLevel() != null && !oven.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> oven.getProgress();
                        case 1 -> oven.getMaxProgress();
                        case 2 -> oven.getBurnTime();
                        case 3 -> oven.getBurnDuration();
                        case 4 -> oven.getStatus().ordinal();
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
                return DATA_COUNT;
            }
        };
        addDataSlots(data);
    }

    public SmokingOvenMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (SmokingOvenBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgress()
    {
        return Math.max(0, data.get(0));
    }

    public int getMaxProgress()
    {
        return Math.max(1, data.get(1));
    }

    public int getBurnTime()
    {
        return Math.max(0, data.get(2));
    }

    public int getBurnDuration()
    {
        return Math.max(1, data.get(3));
    }

    public SmokingOvenStatus getStatus()
    {
        final int ordinal = data.get(4);
        final SmokingOvenStatus[] values = SmokingOvenStatus.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : SmokingOvenStatus.IDLE;
    }

    public BlockPos getPos()
    {
        return pos;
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
        final ItemStack result = stack.copy();

        if (index < SmokingOvenBlockEntity.SLOT_COUNT)
        {
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, slots.size(), true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (stack.is(ModItems.WOOD_CHIPS.get()))
            {
                if (!moveItemStackTo(stack, SmokingOvenBlockEntity.FUEL_SLOT, SmokingOvenBlockEntity.FUEL_SLOT + 1, false))
                {
                    return ItemStack.EMPTY;
                }
            }
            else if (SmokingOvenBlockEntity.isInputValid(stack))
            {
                if (!moveItemStackTo(stack, 0, SmokingOvenBlockEntity.INPUT_SLOTS, false))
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
            slot.setByPlayer(ItemStack.EMPTY);
        }
        else
        {
            slot.setChanged();
        }
        if (stack.getCount() == result.getCount())
        {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return result;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return stillValid(net.minecraft.world.inventory.ContainerLevelAccess.create(oven.getLevel(), pos), player, oven.getBlockState().getBlock());
    }
}
