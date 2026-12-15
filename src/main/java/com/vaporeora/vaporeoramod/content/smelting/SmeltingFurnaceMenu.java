package com.vaporeora.vaporeoramod.content.smelting;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import com.vaporeora.vaporeoramod.recipe.SlagRecyclingRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public class SmeltingFurnaceMenu extends AbstractContainerMenu
{
    private static final int DATA_COUNT = 6;

    private final SmeltingFurnaceBlockEntity furnace;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[DATA_COUNT];

    public SmeltingFurnaceMenu(int containerId, Inventory playerInventory, SmeltingFurnaceBlockEntity furnace)
    {
        super(ModMenus.SMELTING_FURNACE.get(), containerId);
        this.furnace = furnace;
        this.pos = furnace.getBlockPos();

        addSlot(new SlotItemHandler(furnace.getInventory(), SmeltingFurnaceBlockEntity.SLOT_INPUT, 47, 31)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return furnace.isInputValid(stack);
            }
        });
        addSlot(new SlotItemHandler(furnace.getInventory(), SmeltingFurnaceBlockEntity.SLOT_REDUCTANT, 47, 57)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return furnace.isAuxValid(SmeltingFurnaceBlockEntity.SLOT_REDUCTANT, stack);
            }
        });
        addSlot(new SlotItemHandler(furnace.getInventory(), SmeltingFurnaceBlockEntity.SLOT_FLUX, 47, 83)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return furnace.isAuxValid(SmeltingFurnaceBlockEntity.SLOT_FLUX, stack);
            }
        });
        addSlot(new SlotItemHandler(furnace.getInventory(), SmeltingFurnaceBlockEntity.SLOT_RESULT, 225, 40)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        });
        addSlot(new SlotItemHandler(furnace.getInventory(), SmeltingFurnaceBlockEntity.SLOT_SLAG, 225, 74)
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
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 64 + col * 18, 150 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 64 + col * 18, 208));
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
                        case 1 -> furnace.getCurrentRecipeTime();
                        case 2 -> furnace.getTemperatureInt();
                        case 3 -> furnace.getAirTier();
                        case 4 -> furnace.getStatus().ordinal();
                        case 5 -> SlagRecyclingRecipe.find(furnace.getLevel(), furnace.getInventory().getStackInSlot(0)) != null ? 1 : 0;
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

    public SmeltingFurnaceMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (SmeltingFurnaceBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public boolean isRecycling()
    {
        return data.get(5) != 0;
    }

    public int getProgress()
    {
        return Math.max(0, data.get(0));
    }

    public int getRecipeTime()
    {
        return Math.max(1, data.get(1));
    }

    public int getTemperature()
    {
        return Math.max(0, data.get(2));
    }

    public int getAirTier()
    {
        return data.get(3);
    }

    public SmeltingFurnaceStatus getStatus()
    {
        return SmeltingFurnaceStatus.byOrdinal(data.get(4));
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

        if (index < 5)
        {
            if (!moveItemStackTo(stack, 5, 41, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (!moveItemStackTo(stack, 0, 3, false))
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
        return player.level() == furnace.getLevel() && !furnace.isRemoved()
            && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0
            && player.level().getBlockEntity(pos) == furnace;
    }
}
