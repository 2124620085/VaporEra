package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Cold tank GUI: input cold/ice water, recovered normal water, target
 * temperature and status. There are no machine item slots.
 */
public class ColdTankMenu extends AbstractContainerMenu
{
    public static final int PLAYER_START = 0;
    public static final int PLAYER_END = 36;

    private final ColdTankBlockEntity tank;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[11];

    public ColdTankMenu(int containerId, Inventory playerInventory, ColdTankBlockEntity tank)
    {
        super(ModMenus.COLD_TANK.get(), containerId);
        this.tank = tank;
        this.pos = tank.getBlockPos();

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
                if (tank.getLevel() != null && !tank.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> tank.getInputTank().getFluidAmount();
                        case 1 -> tank.getInputTank().getCapacity();
                        case 2 -> tank.getOutputTank().getFluidAmount();
                        case 3 -> tank.getOutputTank().getCapacity();
                        case 4 -> Math.round(tank.getTargetTemperature());
                        case 5 -> tank.getStatus().ordinal();
                        case 6 -> tank.isActive() ? 1 : 0;
                        case 7 -> tank.isConnected() ? 1 : 0;
                        case 8 -> tank.inputKind();
                        case 9 -> Math.round(tank.getCurrentGreenhouseTemperature() * 100f);
                        case 10 -> tank.getColdBufferPermille();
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

    public ColdTankMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (ColdTankBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getInputAmount()
    {
        return Math.max(0, data.get(0));
    }

    public int getInputCapacity()
    {
        return Math.max(1, data.get(1));
    }

    public int getOutputAmount()
    {
        return Math.max(0, data.get(2));
    }

    public int getOutputCapacity()
    {
        return Math.max(1, data.get(3));
    }

    public int getTargetTemperature()
    {
        return data.get(4);
    }

    public ColdTankStatus getStatus()
    {
        final int ordinal = Math.max(0, Math.min(data.get(5), ColdTankStatus.values().length - 1));
        return ColdTankStatus.values()[ordinal];
    }

    public boolean isActive()
    {
        return data.get(6) != 0;
    }

    public boolean isConnected()
    {
        return data.get(7) != 0;
    }

    public int getInputKind()
    {
        return data.get(8);
    }

    public float getCurrentGreenhouseTemperature()
    {
        return data.get(9) / 100f;
    }

    public int getColdBufferPermille()
    {
        return Math.max(0, Math.min(1000, data.get(10)));
    }

    public FluidStack getInputFluid()
    {
        final int amount = getInputAmount();
        if (amount <= 0)
        {
            return FluidStack.EMPTY;
        }
        return switch (getInputKind())
        {
            case 2 -> new FluidStack(ModFluids.ICE_WATER_SOURCE.get(), amount);
            case 1 -> new FluidStack(ModFluids.COLD_WATER_SOURCE.get(), amount);
            default -> FluidStack.EMPTY;
        };
    }

    public FluidStack getOutputFluid()
    {
        final int amount = getOutputAmount();
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, amount);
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
        tank.adjustTarget(delta);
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
        if (index < 27)
        {
            if (!moveItemStackTo(stack, 27, 36, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (!moveItemStackTo(stack, 0, 27, false))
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
            tank.getLevel(), pos), player, tank.getBlockState().getBlock());
    }
}
