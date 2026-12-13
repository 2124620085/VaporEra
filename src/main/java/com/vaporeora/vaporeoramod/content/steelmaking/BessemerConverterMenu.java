package com.vaporeora.vaporeoramod.content.steelmaking;

import com.vaporeora.vaporeoramod.network.BessemerTrailPacket;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;

public class BessemerConverterMenu extends AbstractContainerMenu
{
    public static final int[] ADDITIVE_SLOT_X = {150, 168, 186, 204};
    public static final int SLAG_SLOT_X = 222;
    public static final int TOP_SLOT_Y = 20;
    public static final int LINING_SLOT_X = 15;
    public static final int LINING_SLOT_Y = 148;
    public static final int CARBURIZER_SLOT_X = 226;
    public static final int CARBURIZER_SLOT_Y = 148;
    public static final int ALLOY_PRIMARY_SLOT_X = 256;
    public static final int ALLOY_PRIMARY_SLOT_Y = 38;
    public static final int ALLOY_SECONDARY_SLOT_X = 276;
    public static final int ALLOY_SECONDARY_SLOT_Y = ALLOY_PRIMARY_SLOT_Y;
    public static final int ALLOY_TERTIARY_SLOT_X = 296;
    public static final int ALLOY_TERTIARY_SLOT_Y = ALLOY_PRIMARY_SLOT_Y;

    public static final int MACHINE_SLOTS = BessemerConverterBlockEntity.SLOT_COUNT;
    public static final int MASTER_SLOT_X = 15;
    public static final int BLUEPRINT_SLOT_Y = 193;
    private static final int DATA_COUNT = 48;

    private final BessemerConverterBlockEntity converter;
    private final BlockPos pos;
    private final ContainerData data;
    private final int[] syncedData = new int[DATA_COUNT];

    public BessemerConverterMenu(int containerId, Inventory playerInventory, BessemerConverterBlockEntity converter)
    {
        super(ModMenus.BESSEMER_CONVERTER.get(), containerId);
        this.converter = converter;
        this.pos = converter.getBlockPos();

        for (int i = 0; i < ADDITIVE_SLOT_X.length; i++)
        {
            final int slotIndex = i;
            addSlot(new SlotItemHandler(converter.getInventory(), slotIndex, ADDITIVE_SLOT_X[i], TOP_SLOT_Y)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return !converter.isTapping() && !converter.isAlloying()
                        && converter.getInventory().isItemValid(slotIndex, stack);
                }

                @Override
                public boolean mayPickup(Player player)
                {
                    return !converter.isTapping() && !converter.isAlloying();
                }
            });
        }

        addSlot(new SlotItemHandler(converter.getInventory(), BessemerConverterBlockEntity.SLOT_SLAG,
            SLAG_SLOT_X, TOP_SLOT_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return false;
            }
        });

        addSlot(new SlotItemHandler(converter.getInventory(), BessemerConverterBlockEntity.SLOT_LINING,
            LINING_SLOT_X, LINING_SLOT_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_LINING, stack);
            }

            @Override
            public boolean mayPickup(Player player)
            {
                return converter.canChangeLining();
            }
        });

        addSlot(new SlotItemHandler(converter.getInventory(), BessemerConverterBlockEntity.SLOT_CARBURIZER,
            CARBURIZER_SLOT_X, CARBURIZER_SLOT_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return !converter.isAlloying()
                    && converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_CARBURIZER, stack);
            }

            @Override
            public boolean mayPickup(Player player)
            {
                return !converter.isAlloying();
            }
        });

        addAlloySlot(BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY,
            ALLOY_PRIMARY_SLOT_X, ALLOY_PRIMARY_SLOT_Y);
        addAlloySlot(BessemerConverterBlockEntity.SLOT_ALLOY_SECONDARY,
            ALLOY_SECONDARY_SLOT_X, ALLOY_SECONDARY_SLOT_Y);
        addAlloySlot(BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY,
            ALLOY_TERTIARY_SLOT_X, ALLOY_TERTIARY_SLOT_Y);
        addSlot(new SlotItemHandler(converter.getInventory(), BessemerConverterBlockEntity.SLOT_BLUEPRINT, MASTER_SLOT_X, BLUEPRINT_SLOT_Y) {
            @Override
            public boolean mayPickup(Player player) { return !converter.isAlloying() && !converter.isTapping(); }
        });

        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, 47 + col * 18, 144 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, 47 + col * 18, 199));
        }

        this.data = new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (converter.getLevel() != null && !converter.getLevel().isClientSide())
                {
                    if (index == 44) return converter.isMasterModeSelected() ? 1 : 0;
                    if (index == 45) return converter.isRegrowthSelected() ? 1 : 0;
                    if (index == 46) return converter.regrowthStatus().ordinal();
                    if (index == 47) return converter.regrowthBatches();
                    if (index >= 37 && index < 44) {
                        var plan = converter.masterAlloyPlan();
                        if (plan == null) return 0;
                        if (index == 37) return plan.ironMb();
                        int material = (index - 38) / 2;
                        return index % 2 == 0 ? net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(plan.item(material)) : plan.count(material);
                    }
                    return switch (index)
                    {
                        case 0 -> Math.round(converter.getCarbon() * 1000f);
                        case 1 -> converter.getTemperatureInt();
                        case 2 -> converter.getStatus().ordinal();
                        case 3 -> converter.getBlowProgress();
                        case 4 -> converter.getInputAmount();
                        case 5 -> converter.getOutputAmount();
                        case 6 -> converter.getYieldPercent();
                        case 7 -> converter.getAirTier();
                        case 8 -> converter.isFormed() ? 1 : 0;
                        case 9 -> converter.isBlowing() ? 1 : 0;
                        case 10 -> converter.getOutputFluidId();
                        case 11 -> converter.getTankCapacity();
                        case 12 -> Math.round(converter.getPhosphorus() * 1000f);
                        case 13 -> Math.round(converter.getSulfur() * 1000f);
                        case 14 -> converter.getDephosphorizerPercent();
                        case 15 -> converter.getDephosphorizerStatus().ordinal();
                        case 16 -> converter.getAirTicks();
                        case 17 -> converter.getAirSource();
                        case 18 -> converter.hasComposition() ? 1 : 0;
                        case 19 -> Math.round(converter.getSilicon() * 1000f);
                        case 20 -> Math.round(converter.getManganese() * 1000f);
                        case 21 -> converter.getLiningTierId();
                        case 22 -> converter.getLiningRemainingUses();
                        case 23 -> converter.getLiningMaxUses();
                        case 24 -> converter.isAlloying() ? 1 : 0;
                        case 25 -> converter.getAlloyProgress();
                        case 26 -> converter.isAlloyed() ? 1 : 0;
                        case 27 -> converter.canStartAlloying() ? 1 : 0;
                        case 28 -> converter.alloyStatus().ordinal();
                        case 29 -> converter.getSteelPercent();
                        case 30 -> converter.getPrimaryPercent();
                        case 31 -> converter.getSecondaryPercent();
                        case 32 -> converter.isHighCarbonBand() ? 1 : 0;
                        case 33 -> converter.getProjectedCarbonMilli();
                        case 34 -> converter.getTertiaryPercent();
                        case 35 -> converter.getAlloyMode().ordinal();
                        case 36 -> converter.canCycleAlloyMode() ? 1 : 0;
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

        if (!playerInventory.player.level().isClientSide
            && playerInventory.player instanceof ServerPlayer serverPlayer)
        {
            PacketDistributor.sendToPlayer(serverPlayer,
                new BessemerTrailPacket(this.pos, converter.getTrailData()));
        }
    }

    public BessemerConverterMenu(int containerId, Inventory playerInventory, FriendlyByteBuf data)
    {
        this(containerId, playerInventory,
            (BessemerConverterBlockEntity) playerInventory.player.level().getBlockEntity(data.readBlockPos()));
    }

    private void addAlloySlot(int slotIndex, int x, int y)
    {
        addSlot(new SlotItemHandler(converter.getInventory(), slotIndex, x, y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return !converter.isTapping() && !converter.isAlloying() && !converter.isAlloyed()
                    && converter.getInventory().isItemValid(slotIndex, stack);
            }

            @Override
            public boolean mayPickup(Player player)
            {
                return !converter.isTapping() && !converter.isAlloying();
            }

            @Override
            public int getMaxStackSize()
            {
                return BessemerConverterBlockEntity.ALLOY_SLOT_STACK_LIMIT;
            }

            @Override
            public int getMaxStackSize(ItemStack stack)
            {
                return BessemerConverterBlockEntity.ALLOY_SLOT_STACK_LIMIT;
            }
        });
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        return switch (id)
        {
            case 0 -> converter.startBlow();
            case 1 ->
            {
                converter.stopBlow();
                yield true;
            }
            case 2 -> converter.tap();
            case 3 -> converter.recarburize();
            case 4 -> converter.startAlloying();
            case 5 -> converter.cycleAlloyMode();
            default -> false;
        };
    }

    public boolean canTap()
    {
        // A molten charge can still be tapped without enough air or heat to start a blow.
        return isFormed() && !isBlowing() && !isAlloying() && getStatus() != BessemerConverterStatus.TAPPING
            && hasComposition() && getLiningTierId() != ConverterLiningTier.NONE.id()
            && getInputAmount() >= BessemerConverterBlockEntity.minBatchMb(isRegrowthSelected()) && getOutputAmount() == 0;
    }

    public int getCarbonMilli()
    {
        return Math.max(0, data.get(0));
    }

    public int getTemperature()
    {
        return Math.max(0, data.get(1));
    }

    public BessemerConverterStatus getStatus()
    {
        return BessemerConverterStatus.byOrdinal(data.get(2));
    }

    public int getBlowProgress()
    {
        return Mth.clamp(data.get(3), 0, 1000);
    }

    public int getInputAmount()
    {
        return Math.max(0, data.get(4));
    }

    public int getOutputAmount()
    {
        return Math.max(0, data.get(5));
    }

    public int getYieldPercent()
    {
        return Math.max(0, data.get(6));
    }

    public int getAirTier()
    {
        return data.get(7);
    }

    public boolean isFormed()
    {
        return data.get(8) != 0;
    }

    public boolean isBlowing()
    {
        return data.get(9) != 0;
    }

    public int getOutputFluidId()
    {
        return data.get(10);
    }

    public int getTankCapacity()
    {
        return Math.max(1, data.get(11));
    }

    public int getPhosphorusMilli()
    {
        return Math.max(0, data.get(12));
    }

    public int getSulfurMilli()
    {
        return Math.max(0, data.get(13));
    }

    public int getDephosphorizerPercent()
    {
        return Math.max(0, data.get(14));
    }

    public DephosphorizerStatus getDephosphorizerStatus()
    {
        return DephosphorizerStatus.byOrdinal(data.get(15));
    }

    public int getAirTicks()
    {
        return Math.max(0, data.get(16));
    }

    public int getAirSource()
    {
        return data.get(17);
    }

    public boolean hasComposition()
    {
        return data.get(18) != 0;
    }

    public int getSiliconMilli()
    {
        return Math.max(0, data.get(19));
    }

    public int getManganeseMilli()
    {
        return Math.max(0, data.get(20));
    }

    public int getLiningTierId()
    {
        return data.get(21);
    }

    public int getLiningRemainingUses()
    {
        return Math.max(0, data.get(22));
    }

    public int getLiningMaxUses()
    {
        return Math.max(0, data.get(23));
    }

    public boolean isAlloying()
    {
        return data.get(24) != 0;
    }

    public int getAlloyProgress()
    {
        return Mth.clamp(data.get(25), 0, 1000);
    }

    public boolean isAlloyed()
    {
        return data.get(26) != 0;
    }

    public boolean canStartAlloying()
    {
        return data.get(27) != 0;
    }

    public ConverterAlloyStatus getAlloyStatus()
    {
        return ConverterAlloyStatus.byOrdinal(data.get(28));
    }

    public int getSteelPercent()
    {
        return Mth.clamp(data.get(29), 0, 100);
    }

    public int getPrimaryPercent()
    {
        return Mth.clamp(data.get(30), 0, 100);
    }

    public int getSecondaryPercent()
    {
        return Mth.clamp(data.get(31), 0, 100);
    }

    public int getTertiaryPercent()
    {
        return Mth.clamp(data.get(34), 0, 100);
    }

    public ConverterAlloyMode getAlloyMode()
    {
        return ConverterAlloyMode.byOrdinal(data.get(35));
    }

    public boolean canCycleAlloyMode()
    {
        return data.get(36) != 0;
    }

    public boolean isHighCarbonBand()
    {
        return data.get(32) != 0;
    }

    public int getProjectedCarbonMilli()
    {
        return Math.max(0, data.get(33));
    }

    public int[] getTrailData()
    {
        return converter.getTrailData();
    }

    public int getTrailVersion()
    {
        return converter.getClientTrailVersion();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        final Slot slot = slots.get(index);
        if (!slot.hasItem() || !slot.mayPickup(player))
        {
            return ItemStack.EMPTY;
        }

        final ItemStack stack = slot.getItem();
        final ItemStack copy = stack.copy();

        if (index < MACHINE_SLOTS)
        {
            if (!moveItemStackTo(stack, MACHINE_SLOTS, MACHINE_SLOTS + 36, true))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_BLUEPRINT, stack))
        {
            if (!moveItemStackTo(stack, BessemerConverterBlockEntity.SLOT_BLUEPRINT, BessemerConverterBlockEntity.SLOT_BLUEPRINT + 1, false)) return ItemStack.EMPTY;
        }
        else if (converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_LINING, stack))
        {
            if (!moveItemStackTo(stack, BessemerConverterBlockEntity.SLOT_LINING,
                BessemerConverterBlockEntity.SLOT_LINING + 1, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_CARBURIZER, stack))
        {
            if (!moveItemStackTo(stack, BessemerConverterBlockEntity.SLOT_CARBURIZER,
                BessemerConverterBlockEntity.SLOT_CARBURIZER + 1, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY, stack))
        {
            if (!moveItemStackTo(stack, BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY,
                BessemerConverterBlockEntity.SLOT_ALLOY_PRIMARY + 1, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_ALLOY_SECONDARY, stack))
        {
            if (!moveItemStackTo(stack, BessemerConverterBlockEntity.SLOT_ALLOY_SECONDARY,
                BessemerConverterBlockEntity.SLOT_ALLOY_SECONDARY + 1, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (converter.getInventory().isItemValid(BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY, stack))
        {
            if (!moveItemStackTo(stack, BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY,
                BessemerConverterBlockEntity.SLOT_ALLOY_TERTIARY + 1, false))
            {
                return ItemStack.EMPTY;
            }
        }
        else if (!moveItemStackTo(stack, 0, BessemerConverterBlockEntity.SLOT_SLAG, false))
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
        return player.level().getBlockEntity(pos) == converter;
    }

    public int masterIronMb() { return data.get(37); }

    public boolean isMasterModeSelected() { return data.get(44) != 0; }

    public boolean isRegrowthSelected() { return data.get(45) != 0; }

    public FragmentRegrowth.Status getRegrowthStatus() { return FragmentRegrowth.Status.values()[data.get(46)]; }

    public int getRegrowthBatches() { return data.get(47); }

    public ItemStack masterIngredient(int index) {
        return new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.byId(data.get(38 + index * 2)), data.get(39 + index * 2));
    }
}
