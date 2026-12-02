package com.vaporeora.vaporeoramod.content.casting;

import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Metal condenser GUI: nine molds, nine output buffers, one substrate slot,
 * and a start/stop button.
 */
public class MetalCondenserMenu extends AbstractContainerMenu
{
    public static final int MOLD_X = 20;
    public static final int MOLD_Y = 18;
    public static final int OUTPUT_X = 20;
    public static final int OUTPUT_Y = 82;
    public static final int SUBSTRATE_X = 96;
    public static final int SUBSTRATE_Y = 36;

    private final MetalCondenserBlockEntity condenser;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[11];

    public MetalCondenserMenu(int containerId, Inventory playerInventory, MetalCondenserBlockEntity condenser)
    {
        super(ModMenus.METAL_CONDENSER.get(), containerId);
        this.condenser = condenser;
        this.pos = condenser.getBlockPos();

        for (int i = 0; i < MetalCondenserBlockEntity.MOLD_SLOTS; i++)
        {
            final int col = i % 3;
            final int row = i / 3;
            addSlot(new SlotItemHandler(condenser.getInventory(), i,
                MOLD_X + col * 18, MOLD_Y + row * 18)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return stack.is(TFCTags.Items.USABLE_IN_MOLD_TABLE);
                }
            });
        }

        for (int i = 0; i < MetalCondenserBlockEntity.OUTPUT_SLOTS; i++)
        {
            final int col = i % 3;
            final int row = i / 3;
            addSlot(new SlotItemHandler(condenser.getInventory(), MetalCondenserBlockEntity.OUTPUT_START + i,
                OUTPUT_X + col * 18, OUTPUT_Y + row * 18)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return false;
                }
            });
        }

        addSlot(new SlotItemHandler(condenser.getInventory(), MetalCondenserBlockEntity.SUBSTRATE_SLOT,
            SUBSTRATE_X, SUBSTRATE_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return stack.getItem() instanceof ThermalPlateItem;
            }
        });

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 8 + col * 18, 168 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 8 + col * 18, 226));
        }

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (condenser.getLevel() != null && !condenser.getLevel().isClientSide())
                {
                    return switch (index)
                    {
                        case 0 -> condenser.getStatus().ordinal();
                        case 1 -> condenser.isPouring() ? 1 : 0;
                        case 2 -> condenser.getMoldMask();
                        case 3 -> condenser.getSubstrateTemperature();
                        case 4 -> condenser.getSubstrateMaxTemperature();
                        case 5 -> Math.round(condenser.getSubstrateMultiplier() * 100);
                        case 6 -> condenser.getCoolantInput().getFluidAmount();
                        case 7 -> condenser.getCoolantInput().getCapacity();
                        case 8 -> condenser.getCoolantOutput().getFluidAmount();
                        case 9 -> condenser.getCoolantOutput().getCapacity();
                        case 10 -> condenser.getCoolantKind();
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

    public MetalCondenserMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (MetalCondenserBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    public MetalCondenserStatus getStatus()
    {
        final int ordinal = data.get(0);
        final MetalCondenserStatus[] values = MetalCondenserStatus.values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : MetalCondenserStatus.IDLE;
    }

    public boolean isPouring()
    {
        return data.get(1) != 0;
    }

    public int getMoldMask()
    {
        return data.get(2);
    }

    public int getSubstrateTemperature()
    {
        return data.get(3);
    }

    public int getSubstrateMaxTemperature()
    {
        return Math.max(1, data.get(4));
    }

    public int getSubstrateMultiplierPercent()
    {
        return data.get(5);
    }

    public FluidStack getCoolantInputFluid()
    {
        final int amount = data.get(6);
        if (amount <= 0)
        {
            return FluidStack.EMPTY;
        }
        final Fluid fluid = switch (data.get(10))
        {
            case 1 -> Fluids.WATER;
            case 2 -> ModFluids.COLD_WATER_SOURCE.get();
            case 3 -> ModFluids.ICE_WATER_SOURCE.get();
            default -> Fluids.EMPTY;
        };
        return fluid == Fluids.EMPTY ? FluidStack.EMPTY : new FluidStack(fluid, amount);
    }

    public int getCoolantInputCapacity()
    {
        return Math.max(1, data.get(7));
    }

    public FluidStack getCoolantOutputFluid()
    {
        final int amount = data.get(8);
        return amount <= 0 ? FluidStack.EMPTY : new FluidStack(Fluids.WATER, amount);
    }

    public int getCoolantOutputCapacity()
    {
        return Math.max(1, data.get(9));
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (id == 0)
        {
            condenser.togglePouring(player);
            return true;
        }
        return false;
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

        if (index < MetalCondenserBlockEntity.MACHINE_SLOTS)
        {
            if (!moveItemStackTo(stack, MetalCondenserBlockEntity.MACHINE_SLOTS, slots.size(), true))
            {
                return ItemStack.EMPTY;
            }
        }
        else
        {
            if (stack.getItem() instanceof ThermalPlateItem)
            {
                if (!moveItemStackTo(stack, MetalCondenserBlockEntity.SUBSTRATE_SLOT,
                        MetalCondenserBlockEntity.SUBSTRATE_SLOT + 1, false)
                    && !moveItemStackTo(stack, 0, MetalCondenserBlockEntity.MOLD_SLOTS, false))
                {
                    return ItemStack.EMPTY;
                }
            }
            else if (!moveItemStackTo(stack, 0, MetalCondenserBlockEntity.MOLD_SLOTS, false))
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
        return player.level().getBlockEntity(pos) == condenser;
    }
}
