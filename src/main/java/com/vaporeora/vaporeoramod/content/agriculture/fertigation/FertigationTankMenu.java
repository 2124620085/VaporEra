package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * Display-only menu for the fertigation tank. The tank is filled and drained
 * by right-clicking the block with a fluid container, so there are no slots;
 * the menu only syncs the fluid permille and connection status.
 */
public class FertigationTankMenu extends AbstractContainerMenu
{
    private final FertigationTankBlockEntity tank;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[2];

    public FertigationTankMenu(int containerId, Inventory playerInventory, FertigationTankBlockEntity tank)
    {
        super(ModMenus.FERTIGATION_TANK.get(), containerId);
        this.tank = tank;
        this.pos = tank.getBlockPos();

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (tank.getLevel() != null && !tank.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> tank.getFluidPermille();
                        case 1 -> tank.getStatus().ordinal();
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
                return 2;
            }
        };
        addDataSlots(data);
    }

    public FertigationTankMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (FertigationTankBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public int getFluidPermille()
    {
        return Math.max(0, Math.min(1000, data.get(0)));
    }

    public int getFluidAmount()
    {
        return getFluidPermille() * getCapacity() / 1000;
    }

    public int getCapacity()
    {
        return tank.getCapacity();
    }

    public FertigationTankBlockEntity.Status getStatus()
    {
        final int ordinal = Math.max(0, Math.min(2, data.get(1)));
        return FertigationTankBlockEntity.Status.values()[ordinal];
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0
            && tank.getLevel() != null
            && tank.getLevel().getBlockEntity(pos) == tank;
    }
}
