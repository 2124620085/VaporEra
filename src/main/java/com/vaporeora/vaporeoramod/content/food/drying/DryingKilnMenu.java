package com.vaporeora.vaporeoramod.content.food.drying;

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

public class DryingKilnMenu extends AbstractContainerMenu
{
    private static final int DATA_COUNT = 5;
    private static final int PLAYER_INVENTORY_START = DryingKilnBlockEntity.SLOT_COUNT;

    private final DryingKilnBlockEntity kiln;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[DATA_COUNT];

    public DryingKilnMenu(int containerId, Inventory playerInventory, DryingKilnBlockEntity kiln)
    {
        super(ModMenus.DRYING_KILN.get(), containerId);
        this.kiln = kiln;
        this.pos = kiln.getBlockPos();

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 3; col++)
            {
                final int slot = row * 3 + col;
                addSlot(new SlotItemHandler(kiln.getInventory(), slot, 26 + col * 18, 18 + row * 18)
                {
                    @Override
                    public boolean mayPlace(ItemStack stack)
                    {
                        return DryingKilnBlockEntity.isInputValid(stack);
                    }
                });
            }
        }

        addSlot(new SlotItemHandler(kiln.getInventory(), DryingKilnBlockEntity.TEXTILE_SLOT, 116, 36)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return DryingKilnBlockEntity.isTextile(stack);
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
                if (kiln.getLevel() != null && !kiln.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> kiln.getProgress();
                        case 1 -> kiln.getMaxProgress();
                        case 2 -> kiln.getTextileWearScaled();
                        case 3 -> kiln.getTextileDurabilityScaled();
                        case 4 -> kiln.getStatus().ordinal();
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

    public DryingKilnMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (DryingKilnBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgress()
    {
        return Math.max(0, data.get(0));
    }

    public int getMaxProgress()
    {
        return Math.max(1, data.get(1));
    }

    public int getTextileWear()
    {
        return Math.max(0, data.get(2));
    }

    public int getTextileDurability()
    {
        return Math.max(1, data.get(3));
    }

    public DryingKilnStatus getStatus()
    {
        final int ordinal = data.get(4);
        final DryingKilnStatus[] values = DryingKilnStatus.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : DryingKilnStatus.IDLE;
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

        if (index < DryingKilnBlockEntity.SLOT_COUNT)
        {
            if (!moveItemStackTo(stack, PLAYER_INVENTORY_START, slots.size(), true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (DryingKilnBlockEntity.isTextile(stack))
            {
                if (!moveItemStackTo(stack, DryingKilnBlockEntity.TEXTILE_SLOT, DryingKilnBlockEntity.TEXTILE_SLOT + 1, false))
                {
                    return ItemStack.EMPTY;
                }
            }
            else if (DryingKilnBlockEntity.isInputValid(stack))
            {
                if (!moveItemStackTo(stack, 0, DryingKilnBlockEntity.INPUT_SLOTS, false))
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
        return stillValid(ContainerLevelAccess.create(kiln.getLevel(), pos), player, kiln.getBlockState().getBlock());
    }
}
