package com.vaporeora.vaporeoramod.content.roasting;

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
 * Leaching vat GUI: input, iron slag, arsenic slag, zinc bloom (degradation),
 * a progress bar and water / molten zinc tank gauges.
 */
public class LeachingVatMenu extends AbstractContainerMenu
{
    private final LeachingVatBlockEntity vat;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[6];

    public LeachingVatMenu(int containerId, Inventory playerInventory, LeachingVatBlockEntity vat)
    {
        super(ModMenus.LEACHING_VAT.get(), containerId);
        this.vat = vat;
        this.pos = vat.getBlockPos();

        addSlot(new SlotItemHandler(vat.getInventory(), LeachingVatBlockEntity.SLOT_INPUT, 38, 26)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return stack.is(com.vaporeora.vaporeoramod.registry.ModItems.DEARSENIZED_DUST.get());
            }
        });
        addSlot(new SlotItemHandler(vat.getInventory(), LeachingVatBlockEntity.SLOT_IRON_SLAG, 96, 26)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        });
        addSlot(new SlotItemHandler(vat.getInventory(), LeachingVatBlockEntity.SLOT_ARSENIC_SLAG, 116, 26)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        });
        addSlot(new SlotItemHandler(vat.getInventory(), LeachingVatBlockEntity.SLOT_ZINC_BLOOM, 136, 26)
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
                if (vat.getLevel() != null && !vat.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> vat.getProgress();
                        case 1 -> vat.getProcessTime();
                        case 2 -> vat.getWaterTank().getFluidAmount();
                        case 3 -> vat.getWaterTank().getCapacity();
                        case 4 -> vat.getZincTank().getFluidAmount();
                        case 5 -> vat.getZincTank().getCapacity();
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
                return 6;
            }
        };
        addDataSlots(data);
    }

    public LeachingVatMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (LeachingVatBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getProgress()
    {
        return data.get(0);
    }

    public int getProcessTime()
    {
        return Math.max(1, data.get(1));
    }

    public int getWater()
    {
        return data.get(2);
    }

    public int getWaterCapacity()
    {
        return Math.max(1, data.get(3));
    }

    public int getZinc()
    {
        return data.get(4);
    }

    public int getZincCapacity()
    {
        return Math.max(1, data.get(5));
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

        if (index < 4)
        {
            if (!moveItemStackTo(stack, 4, 40, true))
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
        return player.level().getBlockEntity(pos) == vat;
    }
}
