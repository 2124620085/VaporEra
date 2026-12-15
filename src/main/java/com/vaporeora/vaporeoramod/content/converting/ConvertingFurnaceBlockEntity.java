package com.vaporeora.vaporeoramod.content.converting;

import com.vaporeora.vaporeoramod.content.FurnaceFootprint;
import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.content.smoke.SmokeDustChamberBlockEntity;
import com.vaporeora.vaporeoramod.content.smoke.SmokeNetwork;
import com.vaporeora.vaporeoramod.content.smoke.SmokeVentBlockEntity;
import com.vaporeora.vaporeoramod.content.toxic.ToxinExposureManager;
import com.vaporeora.vaporeoramod.recipe.ConvertingRecipe;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.dries007.tfc.common.component.heat.HeatCapability;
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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Controller of the 3x3x3 converting furnace.
 *
 * Oxidizes copper matte into sponge copper and dead-roasts nickel matte into
 * nickel oxide. The batch carries its own toxic gas and flue dust data; the
 * furnace injects it into the nearest smoke network, or keeps a local sulfur
 * dioxide cloud when the exhaust is incomplete.
 */
public class ConvertingFurnaceBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_FLUX = 1;
    public static final int SLOT_RESULT = 2;
    public static final int SLOT_SLAG = 3;
    public static final int SLOT_COUNT = 4;

    public static final int INPUT_LIMIT = 64;
    public static final int AUX_LIMIT = 64;
    public static final int OUTPUT_LIMIT = 64;

    private static final int EXHAUST_CHECK_INTERVAL = 20;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot == SLOT_INPUT)
            {
                ItemStack input = getStackInSlot(slot);
                if (input.getCount() < batchSize || !ItemStack.isSameItemSameComponents(input, batchInput))
                {
                    progress = 0;
                }
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == SLOT_INPUT ? INPUT_LIMIT : slot <= SLOT_FLUX ? AUX_LIMIT : OUTPUT_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return switch (slot)
            {
                case SLOT_INPUT -> ConvertingRecipe.find(level, stack) != null;
                case SLOT_FLUX -> stack.is(ModTags.Items.SMELTER_FLUX);
                default -> false;
            };
        }
    };

    private ItemStack batchInput = ItemStack.EMPTY;
    private int batchSize;
    private net.minecraft.world.item.crafting.Recipe<?> batchRecipe;
    private int progress;
    private float temperature;
    private ConvertingFurnaceStatus status = ConvertingFurnaceStatus.IDLE;

    private BlockPos cachedVent;
    private BlockPos cachedChamber;
    private long lastExhaustCheck = -EXHAUST_CHECK_INTERVAL;

    public ConvertingFurnaceBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.CONVERTING_FURNACE.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (level.getGameTime() % 20 == 0) ensureTopMarker();
        if (!FurnaceFootprint.CONVERTING.isComplete(level, worldPosition))
        {
            status = ConvertingFurnaceStatus.INCOMPLETE;
            setActiveState(false);
            temperature = Math.max(0f, temperature - Config.SMELTING_COOL_RATE.get().floatValue());
            if (level.getGameTime() % 20 == 0) setChanged();
            return;
        }
        final int airTier = getAirTier();
        final ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        final ConvertingRecipe recipe = ConvertingRecipe.find(level, input);
        trackBatch(input, recipe, recipe == null ? 0 : recipe.getInputCount());

        final boolean airOk = recipe != null && airTier >= recipe.getMinAirTier();
        final boolean hasMaterials = recipe != null
            && input.getCount() >= recipe.getInputCount()
            && hasIngredient(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount());
        final boolean canOutput = recipe != null && canAcceptResults(recipe);
        final boolean wantsToRun = airOk && hasMaterials && canOutput;

        updateTemperature(airTier, wantsToRun);

        final boolean hotEnough = recipe != null && temperature >= recipe.getTemperature();
        final boolean active = wantsToRun && hotEnough;

        setActiveState(active || temperature > 200f);

        if (active)
        {
            // A full settling chamber blocks the flue; the furnace keeps
            // running at half speed until it is cleaned out.
            if (!isChamberFull() || (level.getGameTime() & 1L) == 0L)
            {
                progress++;
            }
            if (progress >= recipe.getTime())
            {
                finish(recipe);
            }
        }
        else if (recipe == null || input.isEmpty() || input.getCount() < recipe.getInputCount())
        {
            progress = 0;
        }

        status = computeStatus(recipe, airTier, hasMaterials, canOutput, hotEnough);

        provideHeatToCrucibles();

        if (level.getGameTime() % EXHAUST_CHECK_INTERVAL == 0)
        {
            if (active && recipe != null && recipe.getHazard() != RoastingHazard.NONE
                && !hasCompleteExhaustNetwork())
            {
                updateHazard(recipe.getHazard());
            }
            setChanged();
        }
    }

    private void trackBatch(ItemStack input, net.minecraft.world.item.crafting.Recipe<?> recipe, int count)
    {
        if (batchRecipe != null && batchRecipe != recipe || !ItemStack.isSameItemSameComponents(input, batchInput))
        {
            progress = 0;
            batchInput = input.copyWithCount(1);
        }
        batchRecipe = recipe;
        batchSize = count;
    }

    private void updateTemperature(int airTier, boolean wantsToRun)
    {
        final float sourceTemperature = getHotAirTemperature();
        final float target;
        if (wantsToRun)
        {
            final float tierTarget = airTier >= HotAirSource.AIR_TIER_HIGH
                ? Config.SMELTING_HIGH_TARGET_TEMPERATURE.get().floatValue()
                : Config.SMELTING_HOT_TARGET_TEMPERATURE.get().floatValue();
            target = Math.max(tierTarget, sourceTemperature);
        }
        else
        {
            target = sourceTemperature;
        }

        final float heatRate = Config.SMELTING_HEAT_RATE.get().floatValue();
        final float coolRate = Config.SMELTING_COOL_RATE.get().floatValue();
        if (temperature < target)
        {
            temperature = Math.min(target, temperature + heatRate);
        }
        else if (temperature > target)
        {
            temperature = Math.max(target, temperature - coolRate);
        }
    }

    private ConvertingFurnaceStatus computeStatus(ConvertingRecipe recipe, int airTier,
                                                  boolean hasMaterials, boolean canOutput, boolean hotEnough)
    {
        if (inventory.getStackInSlot(SLOT_INPUT).isEmpty())
        {
            return ConvertingFurnaceStatus.IDLE;
        }
        if (recipe == null)
        {
            return ConvertingFurnaceStatus.INVALID_INPUT;
        }
        if (airTier < recipe.getMinAirTier())
        {
            return ConvertingFurnaceStatus.NO_AIR;
        }
        if (inventory.getStackInSlot(SLOT_INPUT).getCount() < recipe.getInputCount())
        {
            return ConvertingFurnaceStatus.MISSING_INPUT;
        }
        if (!hasIngredient(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount()))
        {
            return ConvertingFurnaceStatus.MISSING_FLUX;
        }
        if (!canOutput)
        {
            return ConvertingFurnaceStatus.OUTPUT_FULL;
        }
        if (!hotEnough)
        {
            return ConvertingFurnaceStatus.TOO_COLD;
        }
        return progress > 0 ? ConvertingFurnaceStatus.RUNNING : ConvertingFurnaceStatus.READY;
    }

    private boolean hasIngredient(int slot, Ingredient ingredient, int count)
    {
        if (ingredient == null || ingredient.isEmpty() || count <= 0)
        {
            return true;
        }
        final ItemStack stack = inventory.getStackInSlot(slot);
        return ingredient.test(stack) && stack.getCount() >= count;
    }

    private boolean canAcceptResults(ConvertingRecipe recipe)
    {
        return canAcceptItem(SLOT_RESULT, recipe.getResultItem())
            && canAcceptItem(SLOT_SLAG, recipe.getSlagStack());
    }

    private boolean canAcceptItem(int slot, ItemStack result)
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

    private void finish(ConvertingRecipe recipe)
    {
        inventory.extractItem(SLOT_INPUT, recipe.getInputCount(), false);
        consume(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount());
        addToOutput(SLOT_RESULT, recipe.getResultItem());
        addToOutput(SLOT_SLAG, recipe.getSlagStack());
        ventGas(recipe);
        progress = 0;
        setChanged();
    }

    private void consume(int slot, Ingredient ingredient, int count)
    {
        if (ingredient != null && !ingredient.isEmpty() && count > 0)
        {
            inventory.extractItem(slot, count, false);
        }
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

    private void provideHeatToCrucibles()
    {
        final float heat = temperature * Config.SMELTING_WASTE_HEAT_FRACTION.get().floatValue();
        if (heat <= 0f || level == null)
        {
            return;
        }

        for (Direction direction : Direction.values())
        {
            if (direction == Direction.UP)
            {
                continue;
            }
            provideHeat(FurnaceFootprint.adjacentPort(level, worldPosition, direction, 0), direction.getOpposite(), heat);
        }
        for (Direction direction : Direction.Plane.HORIZONTAL)
        {
            provideHeat(FurnaceFootprint.adjacentPort(level, worldPosition, direction, 1), direction.getOpposite(), heat);
        }
    }

    private void provideHeat(BlockPos pos, Direction to, float heat)
    {
        if (level != null && level.getBlockEntity(pos) instanceof CrucibleBlockEntity)
        {
            HeatCapability.provideHeatTo(level, pos, to, heat);
        }
    }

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
            if (level.getBlockEntity(FurnaceFootprint.adjacentPort(level, worldPosition, direction, 0)) instanceof HotAirSource source
                && source.canOutputTo(direction.getOpposite()))
            {
                best = Math.max(best, source.getAirTier());
            }
        }
        return best;
    }

    public float getHotAirTemperature()
    {
        if (level == null)
        {
            return 0f;
        }

        float best = 0f;
        for (Direction direction : Direction.values())
        {
            if (direction == Direction.UP)
            {
                continue;
            }
            if (level.getBlockEntity(FurnaceFootprint.adjacentPort(level, worldPosition, direction, 0)) instanceof HotAirSource source
                && source.canOutputTo(direction.getOpposite()))
            {
                best = Math.max(best, source.getAirTemperature());
            }
        }
        return best;
    }

    private void ventGas(ConvertingRecipe recipe)
    {
        if (level == null || recipe.getHazard() == RoastingHazard.NONE || recipe.getGas() <= 0)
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
            vent.inject(recipe.getHazard(), recipe.getGas());
        }

        final BlockPos chamberPos = network.chamber();
        if (recipe.hasDust() && chamberPos != null
            && level.getBlockEntity(chamberPos) instanceof SmokeDustChamberBlockEntity chamber)
        {
            chamber.receiveDust(recipe.getDustKind(), recipe.getDustCount());
        }
    }

    private List<BlockPos> exhaustConnections()
    {
        final List<BlockPos> connections = new ArrayList<>(9);
        for (Direction direction : Direction.Plane.HORIZONTAL)
        {
            connections.add(FurnaceFootprint.adjacentPort(level, worldPosition, direction, 0));
            connections.add(FurnaceFootprint.adjacentPort(level, worldPosition, direction, 1));
        }
        // Existing chimneys stay connected if they occupy the old outlet.
        connections.add(FurnaceFootprint.adjacentPort(level, worldPosition, Direction.UP, 1));
        return connections;
    }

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

    private boolean hasCompleteExhaustNetwork()
    {
        final SmokeNetwork.Network network = findCachedNetwork();
        return network.hasVent()
            && (!Config.SMOKE_NETWORK_REQUIRES_CHAMBER.get() || network.hasChamber());
    }

    boolean isChamberFull()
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

    private void updateHazard(RoastingHazard hazard)
    {
        final double radius = Config.CONVERTING_FURNACE_HAZARD_RADIUS.get();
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

    private void ensureTopMarker()
    {
        if (level != null)
        {
            FurnaceFootprint.CONVERTING.fillFreeCells(level, worldPosition, getBlockState());
        }
        if (level != null && level.getBlockState(worldPosition.above()).isAir())
        {
            level.setBlock(worldPosition.above(), ModBlocks.CONVERTING_FURNACE_TOP.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void setActiveState(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(ConvertingFurnaceBlock.LIT) && state.getValue(ConvertingFurnaceBlock.LIT) != active)
        {
            level.setBlock(worldPosition, state.setValue(ConvertingFurnaceBlock.LIT, active), Block.UPDATE_ALL);
        }
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public boolean isInputValid(ItemStack stack)
    {
        return ConvertingRecipe.find(level, stack) != null;
    }

    public boolean isFluxValid(ItemStack stack)
    {
        return stack.is(ModTags.Items.SMELTER_FLUX);
    }

    public int getProgress()
    {
        return progress;
    }

    public int getCurrentRecipeTime()
    {
        if (level == null)
        {
            return 200;
        }
        final ConvertingRecipe recipe = ConvertingRecipe.find(level, inventory.getStackInSlot(SLOT_INPUT));
        return recipe != null ? recipe.getTime() : 200;
    }

    public float getTemperature()
    {
        return temperature;
    }

    public int getTemperatureInt()
    {
        return Math.round(temperature);
    }

    public ConvertingFurnaceStatus getStatus()
    {
        return status;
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
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.converting_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new ConvertingFurnaceMenu(containerId, playerInventory, this);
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
        tag.putInt("Progress", progress);
        tag.putInt("BatchSize", batchSize);
        tag.putFloat("Temperature", temperature);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        progress = Math.max(0, tag.getInt("Progress"));
        temperature = Math.max(0f, tag.getFloat("Temperature"));
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        batchInput = inventory.getStackInSlot(SLOT_INPUT).copyWithCount(1);
        batchSize = tag.getInt("BatchSize");
        batchRecipe = null;
    }
}
