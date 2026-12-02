package com.vaporeora.vaporeoramod.content.roasting;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.content.smoke.FlueDustItem;
import com.vaporeora.vaporeoramod.content.smoke.SmokeDustChamberBlockEntity;
import com.vaporeora.vaporeoramod.content.smoke.SmokeNetwork;
import com.vaporeora.vaporeoramod.content.smoke.SmokeVentBlockEntity;
import com.vaporeora.vaporeoramod.content.toxic.ToxinExposureManager;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.recipe.RoastingRecipe;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.items.ItemStackHandler;

public class RoastingFurnaceBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_OUTPUT_1 = 1;
    public static final int SLOT_OUTPUT_2 = 2;

    public static final int INPUT_LIMIT = 16;
    public static final int OUTPUT_LIMIT = 16;

    private static final int POISON_CHECK_INTERVAL = 20;
    private static final int EXHAUST_CHECK_INTERVAL = 20;

    private final ItemStackHandler inventory = new ItemStackHandler(3)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot == SLOT_INPUT)
            {
                progress = 0;
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == SLOT_INPUT ? INPUT_LIMIT : OUTPUT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return slot == SLOT_INPUT && isInputValid(stack);
        }
    };

    private int progress;
    private RoastingHazard activeHazard = RoastingHazard.NONE;
    private long lastExhaustCheck = -EXHAUST_CHECK_INTERVAL;
    private BlockPos cachedVent;
    private BlockPos cachedChamber;

    public RoastingFurnaceBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.ROASTING_FURNACE.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        final int airTier = getAirTier();
        final ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        final boolean deArsenic = isDeArsenicInput(input);
        final RoastingRecipe recipe = deArsenic ? null : RoastingRecipe.find(level, input);
        final boolean active = deArsenic
            ? canRunDeArsenic(input, airTier)
            : recipe != null && airTier >= recipe.getMinAirTier() && canAcceptResults(recipe);
        final int processTime = deArsenic ? dearsenicTime() : (recipe != null ? recipe.getTime() : 200);

        setActiveState(active);

        if (active)
        {
            // A clear column of three air blocks above the chimney drives the
            // draft. A full settling chamber blocks the flue just like a blocked
            // chimney. Without a clear draft the furnace still burns, but at
            // half speed.
            final boolean clearDraft = hasClearDraft() && !isChamberFull();
            if (clearDraft || (level.getGameTime() & 1L) == 0L)
            {
                progress++;
            }
            if (progress >= processTime)
            {
                if (deArsenic)
                {
                    finishDeArsenic(input, airTier);
                }
                else if (recipe != null)
                {
                    finishRoasting(recipe);
                }
            }
        }
        else if (input.isEmpty() || (!deArsenic && recipe == null) || (deArsenic && !canRunDeArsenic(input, airTier)))
        {
            progress = 0;
        }

        final RoastingHazard hazard = active
            ? (deArsenic ? RoastingHazard.ARSENIC : (recipe != null ? recipe.getHazard() : RoastingHazard.NONE))
            : RoastingHazard.NONE;
        activeHazard = hazard;

        // Accumulate exposure for as long as the furnace is actively roasting.
        // Do not require progress > 0: progress resets to 0 between items, and
        // clearing the exposure there meant a 15s hazard could never trigger
        // when the recipe itself only takes 10s.
        if (active && hazard != RoastingHazard.NONE && level.getGameTime() % POISON_CHECK_INTERVAL == 0)
        {
            // A complete exhaust network carries the fume to its vent; the
            // furnace itself is clean. Without a vent (or, by default, without
            // a settling chamber), keep the old local cloud.
            if (!hasCompleteExhaustNetwork())
            {
                updateHazard(hazard);
            }
        }

        if (level.getGameTime() % 20 == 0)
        {
            ensureTopMarker();
            updateVentedState();
            setChanged();
        }
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.roasting_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new RoastingFurnaceMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public int getProgress()
    {
        return progress;
    }

    /**
     * Time of the recipe currently in the input slot, or the default. The GUI
     * uses this as the progress-bar maximum instead of a hardcoded value.
     */
    public int getCurrentRecipeTime()
    {
        if (level == null)
        {
            return 200;
        }
        final ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        if (isDeArsenicInput(input))
        {
            return dearsenicTime();
        }
        final RoastingRecipe recipe = RoastingRecipe.find(level, input);
        return recipe != null ? recipe.getTime() : 200;
    }

    public RoastingHazard getActiveHazard()
    {
        return activeHazard;
    }

    /**
     * The lower block accepts hot air through its bottom and four sides. The
     * upper face is occupied by the furnace's own upper block, so it is skipped.
     * A hot blast stove may therefore sit below or beside the furnace.
     */
    public int getAirTier()
    {
        if (level == null)
        {
            return HotAirSource.AIR_TIER_NONE;
        }

        int best = HotAirSource.AIR_TIER_NONE;
        for (Direction direction : Direction.values())
        {
            if (direction == Direction.UP)
            {
                continue;
            }
            if (level.getBlockEntity(worldPosition.relative(direction)) instanceof HotAirSource source
                && source.canOutputTo(direction.getOpposite()))
            {
                best = Math.max(best, source.getAirTier());
            }
        }
        return best;
    }

    /**
     * The model is two blocks tall, so the three blocks above the machine are
     * y + 2, y + 3 and y + 4. Anything solid there blocks the chimney draft.
     */
    public boolean hasClearDraft()
    {
        if (level == null)
        {
            return false;
        }
        final BlockState top = level.getBlockState(worldPosition.above(2));
        // A pipe or vent attached to the chimney mouth is a proper flue, so it
        // does not count as a blocked draft.
        return (top.isAir()
                && level.getBlockState(worldPosition.above(3)).isAir()
                && level.getBlockState(worldPosition.above(4)).isAir())
            || top.is(ModBlocks.SMOKE_PIPE.get())
            || top.is(ModBlocks.SMOKE_VENT.get())
            || top.is(ModBlocks.SMOKE_DUST_CHAMBER.get());
    }

    /**
     * Positions that can start an exhaust network: both furnace halves on all
     * four sides, plus the chimney mouth on top. The furnace is two blocks tall,
     * so a side pipe can attach at either level.
     */
    private List<BlockPos> exhaustConnections()
    {
        final List<BlockPos> connections = new ArrayList<>(9);
        final BlockPos upper = worldPosition.above();
        for (Direction direction : Direction.Plane.HORIZONTAL)
        {
            connections.add(worldPosition.relative(direction));
            connections.add(upper.relative(direction));
        }
        connections.add(worldPosition.above(2));
        return connections;
    }

    /**
     * Cached once per second: scanning the pipe network every tick would be
     * needless work for a furnace that only checks exposure once per second.
     */
    private SmokeNetwork.Network findCachedNetwork()
    {
        if (level == null)
        {
            return SmokeNetwork.Network.EMPTY;
        }
        final long now = level.getGameTime();
        if (now - lastExhaustCheck >= EXHAUST_CHECK_INTERVAL)
        {
            lastExhaustCheck = now;
            final SmokeNetwork.Network network = SmokeNetwork.findNetwork(level, exhaustConnections());
            cachedVent = network.vent();
            cachedChamber = network.chamber();
        }
        return new SmokeNetwork.Network(cachedVent, cachedChamber);
    }

    /**
     * A network is usable when it reaches a vent and, unless the config allows
     * a bare flue, also passes through a dust settling chamber.
     */
    private boolean hasCompleteExhaustNetwork()
    {
        final SmokeNetwork.Network network = findCachedNetwork();
        return network.hasVent()
            && (!Config.SMOKE_NETWORK_REQUIRES_CHAMBER.get() || network.hasChamber());
    }

    private void ventGas(RoastingRecipe recipe)
    {
        if (level == null)
        {
            return;
        }
        final SmokeNetwork.Network network = SmokeNetwork.findNetwork(level, exhaustConnections());
        cachedVent = network.vent();
        cachedChamber = network.chamber();
        lastExhaustCheck = level.getGameTime();

        final BlockPos ventPos = network.vent();
        final boolean complete = ventPos != null
            && (!Config.SMOKE_NETWORK_REQUIRES_CHAMBER.get() || network.hasChamber());
        if (!complete)
        {
            return;
        }

        if (level.getBlockEntity(ventPos) instanceof SmokeVentBlockEntity vent)
        {
            vent.inject(recipe.getHazard(), Config.ROASTING_GAS_PER_ROAST.get());
        }

        // Dust travels with the same draft as the gas. If the chamber is full it
        // accepts nothing and the dust escapes from the vent; the furnace then
        // runs at half speed until the chamber is emptied.
        final BlockPos chamberPos = network.chamber();
        if (recipe.hasDust() && chamberPos != null
            && level.getBlockEntity(chamberPos) instanceof SmokeDustChamberBlockEntity chamber)
        {
            chamber.receiveDust(recipe.getDustKind(), recipe.getDustCount());
        }
    }

    /**
     * Vents an arbitrary hazard amount. Used by the de-arsenic branch, which
     * drives off arsenic without a normal RoastingRecipe.
     */
    private void ventHazard(RoastingHazard hazard, int amount)
    {
        if (level == null || hazard == RoastingHazard.NONE || amount <= 0)
        {
            return;
        }
        final SmokeNetwork.Network network = SmokeNetwork.findNetwork(level, exhaustConnections());
        cachedVent = network.vent();
        cachedChamber = network.chamber();
        lastExhaustCheck = level.getGameTime();

        final BlockPos ventPos = network.vent();
        final boolean complete = ventPos != null
            && (!Config.SMOKE_NETWORK_REQUIRES_CHAMBER.get() || network.hasChamber());
        if (complete && level.getBlockEntity(ventPos) instanceof SmokeVentBlockEntity vent)
        {
            vent.inject(hazard, amount);
        }
    }

    /**
     * The nearest chamber is the one the furnace would fill. A full chamber
     * blocks the flue, which is handled as a half-speed draft penalty.
     */
    private boolean isChamberFull()
    {
        if (level == null)
        {
            return false;
        }
        final BlockPos chamberPos = findCachedNetwork().chamber();
        return chamberPos != null
            && level.getBlockEntity(chamberPos) instanceof SmokeDustChamberBlockEntity chamber
            && chamber.isFull();
    }

    /**
     * Keeps the block state in sync with the exhaust network. The client uses
     * VENTED to stop the furnace's own chimney particles while the vent is the
     * only smoke source.
     */
    private void updateVentedState()
    {
        if (level == null)
        {
            return;
        }
        final boolean vented = hasCompleteExhaustNetwork();
        final BlockState state = getBlockState();
        if (state.hasProperty(RoastingFurnaceBlock.VENTED)
            && state.getValue(RoastingFurnaceBlock.VENTED) != vented)
        {
            level.setBlock(worldPosition, state.setValue(RoastingFurnaceBlock.VENTED, vented), Block.UPDATE_ALL);
        }
    }

    private void ensureTopMarker()
    {
        if (level != null && level.getBlockState(worldPosition.above()).isAir())
        {
            level.setBlock(worldPosition.above(), ModBlocks.ROASTING_FURNACE_TOP.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    public boolean isInputValid(ItemStack stack)
    {
        return isDeArsenicInput(stack) || RoastingRecipe.find(level, stack) != null;
    }

    private boolean isDeArsenicInput(ItemStack stack)
    {
        return stack.is(ModItems.FLUE_DUST.get());
    }

    private int dearsenicTime()
    {
        return Math.max(20, Config.DEARSENIC_TIME_PER_BATCH.get());
    }

    /**
     * The de-arsenic branch runs in the same furnace as normal roasting. It
     * consumes one batch of the NBT dust item and writes a dearsenized residue
     * with the remaining zinc/iron/arsenic counts.
     */
    private boolean canRunDeArsenic(ItemStack input, int airTier)
    {
        if (!isDeArsenicInput(input) || airTier < HotAirSource.AIR_TIER_HOT)
        {
            return false;
        }
        if (FlueDustItem.total(input) <= 0)
        {
            return false;
        }
        return canAcceptResult(SLOT_OUTPUT_1, previewDearsenized(input, airTier));
    }

    private ItemStack previewDearsenized(ItemStack input, int airTier)
    {
        final CompoundTag tag = FlueDustItem.mixture(input);
        final int arsenic = Math.max(0, tag.getInt(FlueDustItem.ARSENIC));
        final int zinc = Math.max(0, tag.getInt(FlueDustItem.ZINC));
        final int iron = Math.max(0, tag.getInt(FlueDustItem.IRON));
        final int total = arsenic + zinc + iron;
        if (total <= 0)
        {
            return ItemStack.EMPTY;
        }

        final int batch = Math.min(Math.max(1, Config.DEARSENIC_BATCH.get()), total);
        final int[] take = takeProportional(arsenic, zinc, iron, batch);
        final double recovery = airTier >= HotAirSource.AIR_TIER_HIGH
            ? Config.DEARSENIC_ARSENIC_RECOVERY_HIGH.get()
            : Config.DEARSENIC_ARSENIC_RECOVERY_HOT.get();
        final int removedArsenic = Math.min(take[0], (int) Math.round(take[0] * recovery));
        final int zincLoss = Math.min(take[1], (int) Math.round(take[1] * Config.DEARSENIC_ZINC_LOSS.get()));
        final int residueZinc = take[1] - zincLoss;
        final int residueIron = take[2];
        final int residueArsenic = take[0] - removedArsenic;
        if (residueZinc + residueIron + residueArsenic <= 0)
        {
            return ItemStack.EMPTY;
        }
        return DearsenizedDustItem.create(residueZinc, residueIron, residueArsenic);
    }

    /**
     * Splits a batch out of the mixed dust, keeping the composition as close to
     * the original proportions as integer arithmetic allows.
     */
    private static int[] takeProportional(int arsenic, int zinc, int iron, int amount)
    {
        final int total = arsenic + zinc + iron;
        if (total <= 0 || amount <= 0)
        {
            return new int[]{0, 0, 0};
        }

        int takeArsenic = (int) ((long) arsenic * amount / total);
        int takeZinc = (int) ((long) zinc * amount / total);
        int takeIron = (int) ((long) iron * amount / total);
        int remaining = amount - takeArsenic - takeZinc - takeIron;
        while (remaining > 0)
        {
            if (takeArsenic < arsenic)
            {
                takeArsenic++;
                remaining--;
            }
            else if (takeZinc < zinc)
            {
                takeZinc++;
                remaining--;
            }
            else if (takeIron < iron)
            {
                takeIron++;
                remaining--;
            }
            else
            {
                break;
            }
        }
        return new int[]{takeArsenic, takeZinc, takeIron};
    }

    private void finishDeArsenic(ItemStack input, int airTier)
    {
        final CompoundTag tag = FlueDustItem.mixture(input);
        final int arsenic = Math.max(0, tag.getInt(FlueDustItem.ARSENIC));
        final int zinc = Math.max(0, tag.getInt(FlueDustItem.ZINC));
        final int iron = Math.max(0, tag.getInt(FlueDustItem.IRON));
        final int total = arsenic + zinc + iron;
        if (total <= 0)
        {
            progress = 0;
            return;
        }

        final int batch = Math.min(Math.max(1, Config.DEARSENIC_BATCH.get()), total);
        final int[] take = takeProportional(arsenic, zinc, iron, batch);
        final double recovery = airTier >= HotAirSource.AIR_TIER_HIGH
            ? Config.DEARSENIC_ARSENIC_RECOVERY_HIGH.get()
            : Config.DEARSENIC_ARSENIC_RECOVERY_HOT.get();
        final int removedArsenic = Math.min(take[0], (int) Math.round(take[0] * recovery));
        final int zincLoss = Math.min(take[1], (int) Math.round(take[1] * Config.DEARSENIC_ZINC_LOSS.get()));
        final int residueZinc = take[1] - zincLoss;
        final int residueIron = take[2];
        final int residueArsenic = take[0] - removedArsenic;

        if (residueZinc + residueIron + residueArsenic > 0)
        {
            addToOutput(SLOT_OUTPUT_1, DearsenizedDustItem.create(residueZinc, residueIron, residueArsenic));
        }

        final int remainingArsenic = arsenic - take[0];
        final int remainingZinc = zinc - take[1];
        final int remainingIron = iron - take[2];
        if (remainingArsenic + remainingZinc + remainingIron <= 0)
        {
            inventory.extractItem(SLOT_INPUT, 1, false);
        }
        else
        {
            FlueDustItem.setMixture(input, remainingArsenic, remainingZinc, remainingIron);
            inventory.setStackInSlot(SLOT_INPUT, input);
        }

        if (removedArsenic > 0)
        {
            final int gas = Math.max(1, removedArsenic * Config.DEARSENIC_GAS_PER_ARSENIC.get());
            ventHazard(RoastingHazard.ARSENIC, gas);
            if (!hasCompleteExhaustNetwork())
            {
                updateHazard(RoastingHazard.ARSENIC);
            }
        }
        progress = 0;
        setChanged();
    }

    private boolean canAcceptResults(RoastingRecipe recipe)
    {
        return canAcceptResult(SLOT_OUTPUT_1, recipe.getResult())
            && (recipe.getSecondaryChance() <= 0f
                || canAcceptResult(SLOT_OUTPUT_2, recipe.getSecondaryResult()));
    }

    private boolean canAcceptResult(int slot, ItemStack result)
    {
        if (result.isEmpty())
        {
            return true;
        }
        final ItemStack output = inventory.getStackInSlot(slot);
        if (output.isEmpty())
        {
            return true;
        }
        if (!ItemStack.isSameItemSameComponents(output, result))
        {
            return false;
        }
        return output.getCount() + result.getCount() <= Math.min(OUTPUT_LIMIT, output.getMaxStackSize());
    }

    private void finishRoasting(RoastingRecipe recipe)
    {
        inventory.extractItem(SLOT_INPUT, 1, false);
        addToOutput(SLOT_OUTPUT_1, recipe.getResult());

        final ItemStack secondary = recipe.getSecondaryResult();
        if (!secondary.isEmpty() && level != null
            && (recipe.getSecondaryChance() >= 1f || level.random.nextFloat() < recipe.getSecondaryChance()))
        {
            addToOutput(SLOT_OUTPUT_2, secondary);
        }

        if (recipe.getHazard() != RoastingHazard.NONE || recipe.hasDust())
        {
            ventGas(recipe);
        }
        progress = 0;
        setChanged();
    }

    private void addToOutput(int slot, ItemStack result)
    {
        if (result.isEmpty())
        {
            return;
        }
        final ItemStack output = inventory.getStackInSlot(slot);
        if (output.isEmpty())
        {
            inventory.setStackInSlot(slot, result.copy());
        }
        else
        {
            output.grow(result.getCount());
        }
    }

    private void setActiveState(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(RoastingFurnaceBlock.LIT) && state.getValue(RoastingFurnaceBlock.LIT) != active)
        {
            level.setBlock(worldPosition, state.setValue(RoastingFurnaceBlock.LIT, active), Block.UPDATE_ALL);
        }
    }

    private void updateHazard(RoastingHazard hazard)
    {
        final double radius = Config.ROASTING_FURNACE_HAZARD_RADIUS.get();
        final AABB area = new AABB(worldPosition).inflate(radius);
        final List<Player> players = level.getEntitiesOfClass(Player.class, area);

        for (Player player : players)
        {
            if (!(player instanceof ServerPlayer serverPlayer)
                || player.isSpectator()
                || (player.isCreative() && !Config.ROASTING_FURNACE_HAZARD_AFFECTS_CREATIVE.get()))
            {
                continue;
            }
            ToxinExposureManager.expose(serverPlayer, hazard);
        }
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }
        for (int i = 0; i < inventory.getSlots(); i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty())
            {
                Block.popResource(level, worldPosition, stack);
            }
        }
        for (int i = 0; i < inventory.getSlots(); i++)
        {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("Progress", progress);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        progress = Math.max(0, tag.getInt("Progress"));
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
    }
}
