package com.vaporeora.vaporeoramod.content.roasting;

import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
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

public class RoastingFurnaceMenu extends AbstractContainerMenu
{
    private final RoastingFurnaceBlockEntity furnace;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[4];

    public RoastingFurnaceMenu(int containerId, Inventory playerInventory, RoastingFurnaceBlockEntity furnace)
    {
        super(ModMenus.ROASTING_FURNACE.get(), containerId);
        this.furnace = furnace;
        this.pos = furnace.getBlockPos();

        // Vertical 3-slot column: input on top, two outputs below.
        addSlot(new SlotItemHandler(furnace.getInventory(), RoastingFurnaceBlockEntity.SLOT_INPUT, 79, 17)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return furnace.isInputValid(stack);
            }
        });
        addSlot(new SlotItemHandler(furnace.getInventory(), RoastingFurnaceBlockEntity.SLOT_OUTPUT_1, 79, 35)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        });
        addSlot(new SlotItemHandler(furnace.getInventory(), RoastingFurnaceBlockEntity.SLOT_OUTPUT_2, 79, 53)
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
                if (furnace.getLevel() != null && !furnace.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> furnace.getProgress();
                        case 1 -> furnace.getAirTier();
                        case 2 -> furnace.getActiveHazard().ordinal();
                        case 3 -> furnace.getCurrentRecipeTime();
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
                return 4;
            }
        };
        addDataSlots(data);
    }

    public RoastingFurnaceMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (RoastingFurnaceBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgress()
    {
        return data.get(0);
    }

    public int getAirTier()
    {
        return data.get(1);
    }

    public RoastingHazard getHazard()
    {
        final int id = data.get(2);
        final RoastingHazard[] values = RoastingHazard.values();
        return id >= 0 && id < values.length ? values[id] : RoastingHazard.NONE;
    }

    public int getRecipeTime()
    {
        return Math.max(1, data.get(3));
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

        if (index < 3)
        {
            if (!moveItemStackTo(stack, 3, 39, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (!moveItemStackTo(stack, 0, 1, false))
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

    @Override
    public boolean stillValid(Player player)
    {
        return player.level().getBlockEntity(pos) == furnace;
    }
}
