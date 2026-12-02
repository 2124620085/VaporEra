package com.vaporeora.vaporeoramod.content.charcoal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.items.Powder;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Logic for the 3x3x2 charcoal kiln.
 *
 * 9 input slots x 8 logs = 72 logs. The batch burns in parallel; burn time is
 * scaled from the 72-log baseline. Products go straight into three output
 * slots (charcoal / small charcoal / wood ash) so the player can take them
 * from the GUI while the kiln runs.
 *
 * Tar and products leave through output ports placed in the 17 wall positions.
 * Each port exposes the three product slots and the internal tar buffer. If the
 * buffer reaches its capacity, the kiln is blocked and each converted log only
 * has a 50% chance to produce an item; tar never spills into the world by
 * itself.
 */
public class CharcoalKilnBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int INPUT_SLOTS = 9;
    public static final int OUTPUT_SLOTS = 3;
    public static final int TOTAL_SLOTS = INPUT_SLOTS + OUTPUT_SLOTS;

    public static final int INPUT_LIMIT = 8;
    public static final int OUTPUT_LIMIT = 64;
    public static final int CAPACITY = INPUT_SLOTS * INPUT_LIMIT;

    public static final int SLOT_CHARCOAL = INPUT_SLOTS;
    public static final int SLOT_SMALL_CHARCOAL = INPUT_SLOTS + 1;
    public static final int SLOT_ASH = INPUT_SLOTS + 2;

    private static final int STRUCTURE_CHECK_INTERVAL = 20;

    private final ItemStackHandler inventory = new ItemStackHandler(TOTAL_SLOTS)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            // Inserting the first log of a new batch clears the previous
            // "finished" state so the GUI switches back to idle/progress 0.
            if (slot < INPUT_SLOTS && !lit && done && getLogCount() > 0)
            {
                done = false;
                progress = 0;
                burnTicks = 0;
                logsAtStart = 0;
                converted = 0;
            }
            else if (slot >= INPUT_SLOTS && !lit && done && !hasOutputItems())
            {
                // The player took the last product; go back to an empty idle
                // state instead of leaving a full progress bar behind.
                done = false;
                progress = 0;
                burnTicks = 0;
                logsAtStart = 0;
                converted = 0;
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot < INPUT_SLOTS ? INPUT_LIMIT : OUTPUT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            if (slot < INPUT_SLOTS)
            {
                return !stack.isEmpty() && stack.is(TFCTags.Items.LOG_PILE_LOGS);
            }
            // Output slots accept items from the kiln itself; the menu blocks
            // players from putting anything into them.
            return true;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
        {
            if (slot >= INPUT_SLOTS)
            {
                return super.insertItem(slot, stack, simulate);
            }
            if (stack.isEmpty() || !isItemValid(slot, stack))
            {
                return stack;
            }
            final int room = capacity() - getLogCount();
            if (room <= 0)
            {
                return stack;
            }
            final ItemStack toInsert = stack.copy();
            toInsert.setCount(Math.min(toInsert.getCount(), room));
            final ItemStack leftover = super.insertItem(slot, toInsert, simulate);
            final int inserted = toInsert.getCount() - leftover.getCount();
            if (inserted <= 0)
            {
                return stack;
            }
            final ItemStack remainder = stack.copy();
            remainder.shrink(inserted);
            return remainder;
        }
    };

    private int progress;
    private int burnTicks;
    private int logsAtStart;
    private int converted;
    private int tarBuffer;
    private int structureMissing;
    private boolean lit;
    private boolean done;

    public CharcoalKilnBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.CHARCOAL_KILN.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (level.getGameTime() % STRUCTURE_CHECK_INTERVAL == 0)
        {
            structureMissing = CharcoalKilnStructure.missing(level, worldPosition, getFacing());
            updateShellState();
            linkOutputPorts();
            updateLitState();
            setChanged();
        }

        if (!lit || structureMissing > 0)
        {
            return;
        }

        progress++;
        final int target = burnTicks <= 0
            ? logsAtStart
            : (int) ((long) logsAtStart * progress / burnTicks);
        while (converted < target)
        {
            if (!convertLog())
            {
                break;
            }
            converted++;
        }

        if (progress >= burnTicks)
        {
            progress = burnTicks;
            lit = false;
            done = true;
            updateLitState();
            setChanged();
        }
    }

    private boolean convertLog()
    {
        if (!consumeOneLog())
        {
            return false;
        }

        // The blockage check is made before this log's tar is added, so the
        // GUI warning and the product penalty always line up.
        final boolean wasBlocked = isBlocked();
        if (!wasBlocked || level.random.nextBoolean())
        {
            addProduct();
        }

        if (tarBuffer < getTarCapacity())
        {
            tarBuffer = Math.min(getTarCapacity(),
                tarBuffer + Config.CHARCOAL_KILN_TAR_PER_LOG.get());
            setChanged();
        }
        return true;
    }

    private void addProduct()
    {
        final double configuredCharcoal = Config.CHARCOAL_KILN_CHARCOAL_CHANCE.get();
        final double configuredSmall = Config.CHARCOAL_KILN_SMALL_CHARCOAL_CHANCE.get();
        final double configuredAsh = Config.CHARCOAL_KILN_ASH_CHANCE.get();
        final double total = configuredCharcoal + configuredSmall + configuredAsh;
        if (total <= 0.0)
        {
            // All product chances disabled: the log converts but yields nothing.
            return;
        }
        final double charcoalChance = configuredCharcoal / total;
        final double smallChance = Math.min(1.0 - charcoalChance, configuredSmall / total);

        final double roll = level.random.nextDouble();
        final Item item;
        final int slot;
        if (roll < charcoalChance)
        {
            item = Items.CHARCOAL;
            slot = SLOT_CHARCOAL;
        }
        else if (roll < charcoalChance + smallChance)
        {
            item = ModItems.SMALL_CHARCOAL.get();
            slot = SLOT_SMALL_CHARCOAL;
        }
        else
        {
            item = TFCItems.POWDERS.get(Powder.WOOD_ASH).get();
            slot = SLOT_ASH;
        }

        final ItemStack remainder = inventory.insertItem(slot, new ItemStack(item, 1), false);
        if (!remainder.isEmpty())
        {
            Block.popResource(level, worldPosition, remainder);
        }
    }

    private boolean consumeOneLog()
    {
        for (int i = 0; i < INPUT_SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty())
            {
                stack.shrink(1);
                inventory.setStackInSlot(i, stack.isEmpty() ? ItemStack.EMPTY : stack);
                return true;
            }
        }
        return false;
    }

    /**
     * Tells every output port in the 17 wall positions which core controls it.
     * Called from the 20-tick structure check; the port can also find the core
     * by itself, this just keeps the link fresh.
     */
    private void linkOutputPorts()
    {
        if (level == null)
        {
            return;
        }
        for (BlockPos pos : CharcoalKilnStructure.positions(worldPosition, getFacing()))
        {
            if (level.getBlockEntity(pos) instanceof KilnOutputPortBlockEntity port)
            {
                port.setController(worldPosition);
            }
        }
    }

    /**
     * Drain the internal tar buffer. Used by output ports.
     */
    public int drainTar(int amount)
    {
        if (amount <= 0)
        {
            return 0;
        }
        final int drained = Math.min(amount, tarBuffer);
        if (drained > 0)
        {
            tarBuffer -= drained;
            setChanged();
        }
        return drained;
    }

    public boolean ignite(Player player)
    {
        if (lit)
        {
            message(player, "message.vaporeora.charcoal_kiln.burning");
            return false;
        }
        if (level == null || level.isClientSide)
        {
            return false;
        }

        final int logs = getLogCount();
        if (logs <= 0)
        {
            message(player, "message.vaporeora.charcoal_kiln.no_logs");
            return false;
        }

        structureMissing = CharcoalKilnStructure.missing(level, worldPosition, getFacing());
        if (structureMissing > 0)
        {
            message(player, "message.vaporeora.charcoal_kiln.structure_incomplete", structureMissing);
            return false;
        }

        final CharcoalKilnStructure.Shell shell = CharcoalKilnStructure.shell(level, worldPosition, getFacing());
        final double speed = shell == CharcoalKilnStructure.Shell.FIRE_BRICKS
            ? Config.CHARCOAL_KILN_FIRE_BRICK_SPEED_MULTIPLIER.get()
            : 1.0;

        logsAtStart = logs;
        burnTicks = Math.max(200, (int) Math.round(
            Config.CHARCOAL_KILN_BURN_TICKS.get() * (logs / (double) capacity()) / speed));
        progress = 0;
        converted = 0;
        done = false;
        lit = true;
        updateLitState();
        setChanged();
        if (speed > 1.0)
        {
            message(player, "message.vaporeora.charcoal_kiln.ignited_fire_bricks",
                (int) Math.round((speed - 1.0) * 100.0));
        }
        else
        {
            message(player, "message.vaporeora.charcoal_kiln.ignited");
        }
        return true;
    }

    public void dropContents()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        for (int i = 0; i < TOTAL_SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty())
            {
                Block.popResource(level, worldPosition, stack.copy());
            }
        }
        for (int i = 0; i < TOTAL_SLOTS; i++)
        {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        tarBuffer = 0;
        setChanged();
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public int getProgress()
    {
        return progress;
    }

    public int getProgressMax()
    {
        return Math.max(1, burnTicks);
    }

    public int getLogCount()
    {
        int count = 0;
        for (int i = 0; i < INPUT_SLOTS; i++)
        {
            count += inventory.getStackInSlot(i).getCount();
        }
        return count;
    }

    private boolean hasOutputItems()
    {
        for (int i = INPUT_SLOTS; i < TOTAL_SLOTS; i++)
        {
            if (!inventory.getStackInSlot(i).isEmpty())
            {
                return true;
            }
        }
        return false;
    }

    public int getCapacity()
    {
        return Math.min(CAPACITY, Config.CHARCOAL_KILN_CAPACITY.get());
    }

    public int getTarBuffer()
    {
        return tarBuffer;
    }

    public int getTarCapacity()
    {
        return Math.max(1, Config.CHARCOAL_KILN_TAR_BUFFER.get());
    }

    public boolean isBlocked()
    {
        return tarBuffer >= getTarCapacity();
    }

    public int getStructureMissing()
    {
        return structureMissing;
    }

    public boolean isLit()
    {
        return lit;
    }

    public boolean isDone()
    {
        return done;
    }

    private int capacity()
    {
        return getCapacity();
    }

    private Direction getFacing()
    {
        final BlockState state = getBlockState();
        return state.hasProperty(CharcoalKilnBlock.FACING)
            ? state.getValue(CharcoalKilnBlock.FACING)
            : Direction.NORTH;
    }

    private void updateLitState()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (!(state.getBlock() instanceof CharcoalKilnBlock))
        {
            return;
        }
        if (state.getValue(CharcoalKilnBlock.LIT) != lit)
        {
            level.setBlock(worldPosition, state.setValue(CharcoalKilnBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    /**
     * Mirrors the shell's dominant material onto the core block so the front
     * face matches the wall. Only writes when the value actually changes.
     */
    private void updateShellState()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (!(state.getBlock() instanceof CharcoalKilnBlock))
        {
            return;
        }
        final CharcoalKilnStructure.Shell shell = CharcoalKilnStructure.shell(level, worldPosition, getFacing());
        if (state.getValue(CharcoalKilnBlock.SHELL) != shell)
        {
            level.setBlock(worldPosition, state.setValue(CharcoalKilnBlock.SHELL, shell), Block.UPDATE_ALL);
        }
    }

    private void message(Player player, String key, Object... args)
    {
        if (player != null)
        {
            player.displayClientMessage(Component.translatable(key, args), true);
        }
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.charcoal_kiln");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new CharcoalKilnMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("Inventory", inventory.serializeNBT(registries));
        tag.putInt("Progress", progress);
        tag.putInt("BurnTicks", burnTicks);
        tag.putInt("LogsAtStart", logsAtStart);
        tag.putInt("Converted", converted);
        tag.putInt("TarBuffer", tarBuffer);
        tag.putBoolean("Lit", lit);
        tag.putBoolean("Done", done);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);

        if (tag.contains("Inventory"))
        {
            // Read into a temporary handler so an old 9-slot inventory (or any
            // other size) can never resize the live 12-slot handler.
            final CompoundTag inventoryTag = tag.getCompound("Inventory");
            final ItemStackHandler loaded = new ItemStackHandler(
                Math.max(1, Math.min(TOTAL_SLOTS, inventoryTag.getInt("Size"))));
            loaded.deserializeNBT(registries, inventoryTag);
            final int count = Math.min(TOTAL_SLOTS, loaded.getSlots());
            for (int i = 0; i < count; i++)
            {
                inventory.setStackInSlot(i, loaded.getStackInSlot(i));
            }
        }

        // Migrate old product counters into the three output slots.
        final int oldCharcoal = Math.max(0, tag.getInt("Charcoal"));
        final int oldSmall = Math.max(0, tag.getInt("Small"));
        final int oldAsh = Math.max(0, tag.getInt("Ash"));
        if (oldCharcoal > 0)
        {
            inventory.setStackInSlot(SLOT_CHARCOAL, new ItemStack(Items.CHARCOAL, oldCharcoal));
        }
        if (oldSmall > 0)
        {
            inventory.setStackInSlot(SLOT_SMALL_CHARCOAL, new ItemStack(ModItems.SMALL_CHARCOAL.get(), oldSmall));
        }
        if (oldAsh > 0)
        {
            inventory.setStackInSlot(SLOT_ASH,
                new ItemStack(TFCItems.POWDERS.get(Powder.WOOD_ASH).get(), oldAsh));
        }

        progress = Math.max(0, tag.getInt("Progress"));
        burnTicks = Math.max(0, tag.getInt("BurnTicks"));
        logsAtStart = Math.max(0, tag.getInt("LogsAtStart"));
        converted = Math.max(0, tag.getInt("Converted"));
        tarBuffer = Math.max(0, tag.getInt("TarBuffer"));
        lit = tag.getBoolean("Lit");
        done = tag.getBoolean("Done");

        if (level != null)
        {
            structureMissing = CharcoalKilnStructure.missing(level, worldPosition, getFacing());
        }
    }
}
