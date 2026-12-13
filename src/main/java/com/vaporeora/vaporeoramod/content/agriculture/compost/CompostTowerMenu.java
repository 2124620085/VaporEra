package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.List;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;

public final class CompostTowerMenu extends AbstractContainerMenu
{
    public static final int PANEL_WIDTH = 240;
    public static final int PANEL_HEIGHT = 236;
    public static final int PLAYER_X = 40;
    public static final int PLAYER_LABEL_Y = 147;
    private static final int PLAYER_START = CompostTowerBlockEntity.SLOT_COUNT;
    private static final int PLAYER_END = PLAYER_START + 36;

    private final CompostTowerBlockEntity tower;
    public static final int START = 0;
    public static final int FIREBOX = 1;
    public static final int SPRAY = 2;
    private static final int TOLERANCE_PERCENT = 26;
    private static final int FERMENTATION_SPEED = 27;
    private static final int DATA_COUNT = 28;
    private final int[] data = new int[DATA_COUNT];

    public CompostTowerMenu(int id, Inventory playerInventory, FriendlyByteBuf buffer)
    {
        this(id, playerInventory,
            (CompostTowerBlockEntity) playerInventory.player.level().getBlockEntity(buffer.readBlockPos()));
    }

    CompostTowerMenu(int id, Inventory playerInventory, CompostTowerBlockEntity tower)
    {
        super(ModMenus.COMPOST_TOWER.get(), id);
        this.tower = tower;
        for (int slot = 0; slot < CompostTowerBlockEntity.BED_SLOTS; slot++)
        {
            machineSlot(slot, 14 + slot * 18, 32);
        }
        for (int col = 0; col < 4; col++)
        {
            machineSlot(CompostTowerBlockEntity.RAW_START + col, 14 + col * 18, 63);
        }
        for (int col = 0; col < 4; col++)
        {
            machineSlot(CompostTowerBlockEntity.OUTPUT_START + col, 88 + col * 18, 63);
        }
        machineSlot(CompostTowerBlockEntity.FUEL_SLOT, 14, 85);
        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(playerInventory, 9 + row * 9 + col, PLAYER_X + col * 18, 158 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(playerInventory, col, PLAYER_X + col * 18, 214));
        }
        addDataSlots(new ContainerData()
        {
            @Override
            public int get(int index)
            {
                if (tower.getLevel().isClientSide)
                {
                    return data[index];
                }
                final CompostCrisisState crisis = (index >= 11 && index <= 16) || index == TOLERANCE_PERCENT
                    ? tower.visibleCrisis() : null;
                return switch (index)
                {
                    case 0 -> tower.waterAmount();
                    case 1 -> tower.waterCapacity();
                    case 2 -> tower.status().ordinal();
                    case 3 -> tower.progressPercent();
                    case 4 -> tower.temperatureDisplay();
                    case 5 -> tower.moistureDisplay();
                    case 6 -> tower.compactionDisplay();
                    case 7 -> tower.trendDisplay();
                    case 8 -> (tower.fireboxEnabled() ? 1 : 0) | (tower.sprayEnabled() ? 2 : 0)
                        | (tower.isPowered() ? 4 : 0) | (tower.canStart() ? 8 : 0);
                    case 9 -> tower.bedCount(true);
                    case 10 -> tower.bedCount(false);
                    case 11 -> crisis == null ? 0 : crisis.type().ordinal() + 1;
                    case 12 -> crisis == null ? 0 : (crisis.warningTicks() + 19) / 20;
                    case 13 -> crisis == null || !crisis.influencing() ? 0 : (crisis.remaining() + 19) / 20;
                    case 14 -> crisis == null ? 0 : crisis.type().lower();
                    case 15 -> crisis == null ? 0 : crisis.type().upper();
                    case 16 -> tower.crisisRangeFlag();
                    case 17 -> tower.currentOutput();
                    case 18 -> tower.previewOutputTypes();
                    case 19 -> Config.COMPOST_TOWER_POWERED_RATIO_MIN.get();
                    case 20 -> Config.COMPOST_TOWER_POWERED_RATIO_MAX.get();
                    case 21 -> tower.poweredTurnIntervalSeconds() % 1000;
                    case 22 -> tower.poweredTurnIntervalSeconds() / 1000;
                    case 23 -> tower.turnSequence();
                    case 24 -> Config.COMPOST_TOWER_TEMPERATURE_BAND_MIN.get();
                    case 25 -> Math.max(Config.COMPOST_TOWER_TEMPERATURE_BAND_MIN.get(), Config.COMPOST_TOWER_TEMPERATURE_BAND_MAX.get());
                    case TOLERANCE_PERCENT -> crisis == null || !crisis.influencing() ? 0 : crisis.remainingPercent();
                    case FERMENTATION_SPEED -> tower.fermentationSpeedPercent();
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value)
            {
                data[index] = value;
            }

            @Override
            public int getCount()
            {
                return DATA_COUNT;
            }
        });
    }

    private void machineSlot(int index, int x, int y)
    {
        addSlot(new SlotItemHandler(tower.inventory(), index, x, y)
        {
            @Override
            public int getMaxStackSize(ItemStack stack)
            {
                return Math.min(stack.getMaxStackSize(), tower.inventory().getSlotLimit(index));
            }

            @Override
            public void setChanged()
            {
                super.setChanged();
                tower.setChanged();
            }
        });
    }

    public int waterAmount()
    {
        return data[0];
    }

    public int waterCapacity()
    {
        return Math.max(1, data[1]);
    }

    public CompostTowerStatus status()
    {
        return CompostTowerStatus.values()[data[2]];
    }

    public int progressPercent()
    {
        return data[3];
    }

    public int temperature()
    {
        return data[4];
    }

    public int moisture()
    {
        return data[5];
    }

    public int compaction()
    {
        return data[6];
    }

    public int temperatureTrend()
    {
        return data[7];
    }

    public int turnSequence() { return data[23]; }
    public int temperatureMinimum() { return data[24]; }
    public int temperatureMaximum() { return data[25]; }

    public boolean fireboxEnabled()
    {
        return (data[8] & 1) != 0;
    }

    public boolean sprayEnabled()
    {
        return (data[8] & 2) != 0;
    }

    public boolean powered()
    {
        return (data[8] & 4) != 0;
    }

    public boolean canStart()
    {
        return (data[8] & 8) != 0;
    }

    public List<Component> powerTooltip()
    {
        final String key = "gui.vaporeora.compost_tower.";
        return List.of(Component.translatable(key + (powered() ? "power_on" : "power_off")),
            Component.translatable(key + "power_speed", data[FERMENTATION_SPEED]),
            Component.translatable(key + "power_ratio", data[19], data[20]),
            powered() ? Component.translatable(key + "power_turn", data[21] + 1000 * data[22])
                : Component.translatable(key + "power_auto"),
            Component.translatable(key + "power_batch", CompostTowerBlockEntity.POWERED_OUTPUT_LIMIT));
    }

    public int greens()
    {
        return data[9];
    }

    public int browns()
    {
        return data[10];
    }

    @Nullable
    public CompostCrisis visibleCrisis()
    {
        return data[11] == 0 ? null : CompostCrisis.values()[data[11] - 1];
    }

    public int warningSeconds()
    {
        return data[12];
    }

    public int toleranceSeconds()
    {
        return data[13];
    }

    public int tolerancePercent()
    {
        return data[TOLERANCE_PERCENT];
    }

    public int crisisLower()
    {
        return data[14];
    }

    public int crisisUpper()
    {
        return data[15];
    }

    public boolean crisisInRange()
    {
        return data[16] > 0;
    }

    public int currentOutput()
    {
        return data[17];
    }

    public List<ItemStack> outputPreview()
    {
        final int total = currentOutput();
        final int types = data[18];
        return CompostOutput.split(types, total > 0 ? total : Math.max(1, Integer.bitCount(types)));
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (player.level().isClientSide || !stillValid(player))
        {
            return false;
        }
        return switch (id)
        {
            case START -> tower.startBatch(player);
            case FIREBOX -> tower.toggleFirebox();
            case SPRAY -> tower.toggleSpray();
            default -> false;
        };
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        if (index < 0 || index >= slots.size() || !slots.get(index).hasItem())
        {
            return ItemStack.EMPTY;
        }
        final Slot source = slots.get(index);
        final ItemStack stack = source.getItem();
        final ItemStack original = stack.copy();
        if (index < PLAYER_START)
        {
            if (!moveItemStackTo(stack, PLAYER_START, PLAYER_END, true))
            {
                return ItemStack.EMPTY;
            }
            if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
            else source.setChanged();
        }
        else
        {
            ItemStack remaining = original;
            // Insert through the handler so merges also obey the machine limits.
            for (int target = 0; target < PLAYER_START && !remaining.isEmpty(); target++)
            {
                remaining = tower.inventory().insertItem(target, remaining, false);
            }
            if (remaining.getCount() == original.getCount()) return ItemStack.EMPTY;
            source.setByPlayer(remaining);
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return player.level().getBlockEntity(tower.getBlockPos()) == tower
            && player.canInteractWithBlock(tower.getBlockPos(), 4);
    }
}
