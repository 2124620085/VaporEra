package com.vaporeora.vaporeoramod.content.smelting;

import com.vaporeora.vaporeoramod.content.FurnaceFootprint;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.recipe.SlagRecyclingRecipe;
import com.vaporeora.vaporeoramod.recipe.SmeltingRecipe;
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
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Controller of the 3x3x4 smelting furnace.
 *
 * Reduces oxides/calcines/blooms into solid sponge metals, mattes or fumes with
 * charcoal powder and flux. Only slag recycling pushes molten metal; sponge
 * metals are melted later in a TFC crucible. The block still provides waste heat
 * to adjacent crucibles.
 */
public class SmeltingFurnaceBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_REDUCTANT = 1;
    public static final int SLOT_FLUX = 2;
    public static final int SLOT_RESULT = 3;
    public static final int SLOT_SLAG = 4;
    public static final int SLOT_COUNT = 5;

    public static final int INPUT_LIMIT = 64;
    public static final int AUX_LIMIT = 64;
    public static final int OUTPUT_LIMIT = 64;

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
                case SLOT_INPUT -> SmeltingRecipe.find(level, stack) != null
                    || SlagRecyclingRecipe.find(level, stack) != null;
                case SLOT_REDUCTANT -> stack.is(ModTags.Items.SMELTER_REDUCTANT);
                case SLOT_FLUX -> stack.is(ModTags.Items.SMELTER_FLUX);
                default -> false;
            };
        }
    };

    private ItemStack batchInput = ItemStack.EMPTY;
    private int batchSize;
    private net.minecraft.world.item.crafting.Recipe<?> batchRecipe;
    private String pendingMetal = "";
    private int pendingMb;
    private int progress;
    private float temperature;
    private SmeltingFurnaceStatus status = SmeltingFurnaceStatus.IDLE;

    public SmeltingFurnaceBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.SMELTING_FURNACE.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (level.getGameTime() % 20 == 0) ensureTopMarker();
        if (!FurnaceFootprint.SMELTING.isComplete(level, worldPosition))
        {
            status = SmeltingFurnaceStatus.INCOMPLETE;
            setActiveState(false);
            temperature = Math.max(0f, temperature - Config.SMELTING_COOL_RATE.get().floatValue());
            if (level.getGameTime() % 20 == 0) setChanged();
            return;
        }
        // Finish the paid batch before accepting more work, even after a reload.
        if (pendingMb > 0)
        {
            pendingMb -= pushMetalToCrucible(pendingMetal, pendingMb);
            status = SmeltingFurnaceStatus.NO_CRUCIBLE;
            updateTemperature(getAirTier(), false);
            setActiveState(temperature > 200f);
            provideHeatToCrucibles();
            setChanged();
            return;
        }
        final int airTier = getAirTier();
        final ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        final SlagRecyclingRecipe slagRecipe = SlagRecyclingRecipe.find(level, input);
        if (slagRecipe != null)
        {
            trackBatch(input, slagRecipe, slagRecipe.getInputCount());
            tickSlagRecycling(airTier, input, slagRecipe);
            return;
        }
        final SmeltingRecipe recipe = SmeltingRecipe.find(level, input);
        trackBatch(input, recipe, recipe == null ? 0 : recipe.getInputCount());

        final boolean airOk = recipe != null && airTier >= recipe.getMinAirTier();
        final boolean hasMaterials = recipe != null
            && input.getCount() >= recipe.getInputCount()
            && hasIngredient(SLOT_REDUCTANT, recipe.getReductant(), recipe.getReductantCount())
            && hasIngredient(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount());
        final boolean canOutput = recipe != null && canAcceptResults(recipe);
        final boolean wantsToRun = airOk && hasMaterials && canOutput;

        updateTemperature(airTier, wantsToRun);

        final boolean hotEnough = recipe != null && temperature >= recipe.getTemperature();
        final boolean active = wantsToRun && hotEnough;

        setActiveState(active || temperature > 200f);

        if (active)
        {
            progress++;
            if (progress >= recipe.getTime())
            {
                finish(recipe);
            }
        }
        else if (recipe == null || input.isEmpty() || input.getCount() < recipe.getInputCount())
        {
            // A changed or exhausted input starts the next batch from zero.
            // Missing fuel/flux or a cold furnace only pauses the current batch.
            progress = 0;
        }

        status = computeStatus(recipe, airTier, hasMaterials, canOutput, hotEnough);

        provideHeatToCrucibles();

        if (level.getGameTime() % 20 == 0)
        {
            setChanged();
        }
    }

    /**
     * Slag recycling is a separate mode that keeps the smelting furnace's item
     * recipes untouched. It consumes a batch of identical slag and pushes the
     * metal stored in the slag's custom data into an adjacent TFC crucible.
     */
    private void tickSlagRecycling(int airTier, ItemStack input, SlagRecyclingRecipe recipe)
    {
        final boolean airOk = airTier >= recipe.getMinAirTier();
        final boolean hasMaterials = input.getCount() >= recipe.getInputCount()
            && hasIngredient(SLOT_REDUCTANT, recipe.getReductant(), recipe.getReductantCount())
            && hasIngredient(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount());
        final int metalMb = Math.max(0, SmelterSlagItem.metalMb(input)) * recipe.getInputCount();
        final boolean canOutput = metalMb > 0 && canPushMetal(input, metalMb);
        final boolean wantsToRun = airOk && hasMaterials && canOutput;

        updateTemperature(airTier, wantsToRun);

        final boolean hotEnough = temperature >= recipe.getTemperature();
        final boolean active = wantsToRun && hotEnough;

        setActiveState(active || temperature > 200f);

        if (active)
        {
            progress++;
            if (progress >= recipe.getTime())
            {
                finishSlagRecycling(recipe, input, metalMb);
            }
        }
        else if (input.isEmpty() || input.getCount() < recipe.getInputCount())
        {
            progress = 0;
        }

        status = computeSlagStatus(input, airTier, recipe, hasMaterials, canOutput, hotEnough);

        provideHeatToCrucibles();

        if (level.getGameTime() % 20 == 0)
        {
            setChanged();
        }
    }

    private SmeltingFurnaceStatus computeSlagStatus(ItemStack input, int airTier, SlagRecyclingRecipe recipe,
                                                    boolean hasMaterials, boolean canOutput, boolean hotEnough)
    {
        if (input.isEmpty())
        {
            return SmeltingFurnaceStatus.IDLE;
        }
        if (airTier < recipe.getMinAirTier())
        {
            return SmeltingFurnaceStatus.NO_AIR;
        }
        if (!hasMaterials)
        {
            return SmeltingFurnaceStatus.MISSING_MATERIAL;
        }
        if (!canOutput)
        {
            return SmeltingFurnaceStatus.NO_CRUCIBLE;
        }
        if (!hotEnough)
        {
            return SmeltingFurnaceStatus.TOO_COLD;
        }
        return progress > 0 ? SmeltingFurnaceStatus.RUNNING : SmeltingFurnaceStatus.READY;
    }

    private void finishSlagRecycling(SlagRecyclingRecipe recipe, ItemStack input, int metalMb)
    {
        final String metal = SmelterSlagItem.metal(input);
        final int filled = pushMetalToCrucible(metal, metalMb);
        if (filled == 0) return;
        pendingMetal = metal;
        pendingMb = metalMb - filled;
        inventory.extractItem(SLOT_INPUT, recipe.getInputCount(), false);
        consume(SLOT_REDUCTANT, recipe.getReductant(), recipe.getReductantCount());
        consume(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount());
        progress = 0;
        setChanged();
    }

    private boolean canPushMetal(ItemStack input, int amount)
    {
        final Fluid fluid = SlagMetals.fluid(SmelterSlagItem.metal(input));
        if (fluid == null || amount <= 0)
        {
            return false;
        }
        for (Direction direction : Direction.values())
        {
            if (!(level.getBlockEntity(FurnaceFootprint.adjacentPort(level, worldPosition, direction, direction == Direction.UP ? 1 : 0)) instanceof CrucibleBlockEntity crucible))
            {
                continue;
            }
            final IFluidHandler handler = crucible.getSidedFluidInventory(Direction.UP);
            if (handler != null
                && handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.SIMULATE) >= amount)
            {
                return true;
            }
        }
        return false;
    }

    private int pushMetalToCrucible(String metal, int amount)
    {
        final Fluid fluid = SlagMetals.fluid(metal);
        if (fluid == null || amount <= 0)
        {
            return 0;
        }
        for (Direction direction : Direction.values())
        {
            if (!(level.getBlockEntity(FurnaceFootprint.adjacentPort(level, worldPosition, direction, direction == Direction.UP ? 1 : 0)) instanceof CrucibleBlockEntity crucible))
            {
                continue;
            }
            final IFluidHandler handler = crucible.getSidedFluidInventory(Direction.UP);
            if (handler == null)
            {
                continue;
            }
            final int accepted = handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.SIMULATE);
            if (accepted < amount)
            {
                continue;
            }
            final int filled = handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
            if (filled > 0)
            {
                return Math.min(filled, amount);
            }
        }
        return 0;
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
            // The furnace cannot be colder than the air being blown into it.
            target = Math.max(tierTarget, sourceTemperature);
        }
        else
        {
            // Idle: follow the attached hot blast stove's real-time temperature.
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

    private SmeltingFurnaceStatus computeStatus(SmeltingRecipe recipe, int airTier,
                                                boolean hasMaterials, boolean canOutput, boolean hotEnough)
    {
        if (inventory.getStackInSlot(SLOT_INPUT).isEmpty())
        {
            return SmeltingFurnaceStatus.IDLE;
        }
        if (recipe == null)
        {
            return SmeltingFurnaceStatus.INVALID_INPUT;
        }
        if (airTier < recipe.getMinAirTier())
        {
            return SmeltingFurnaceStatus.NO_AIR;
        }
        if (!hasMaterials)
        {
            return SmeltingFurnaceStatus.MISSING_MATERIAL;
        }
        if (!canOutput)
        {
            return SmeltingFurnaceStatus.OUTPUT_FULL;
        }
        if (!hotEnough)
        {
            return SmeltingFurnaceStatus.TOO_COLD;
        }
        return progress > 0 ? SmeltingFurnaceStatus.RUNNING : SmeltingFurnaceStatus.READY;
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

    private boolean canAcceptResults(SmeltingRecipe recipe)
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

    private void finish(SmeltingRecipe recipe)
    {
        inventory.extractItem(SLOT_INPUT, recipe.getInputCount(), false);
        consume(SLOT_REDUCTANT, recipe.getReductant(), recipe.getReductantCount());
        consume(SLOT_FLUX, recipe.getFlux(), recipe.getFluxCount());
        addToOutput(SLOT_RESULT, recipe.getResultItem());
        if (recipe.getResultTemperature() > 0f)
        {
            final ItemStack result = inventory.getStackInSlot(SLOT_RESULT);
            if (!result.isEmpty())
            {
                HeatCapability.setTemperature(result, recipe.getResultTemperature());
            }
        }
        addToOutput(SLOT_SLAG, recipe.getSlagStack());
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

    /**
     * Real-time temperature of the hottest attached hot air source. Used by
     * the idle temperature model so the furnace cools/heats with the stove
     * instead of always falling back to a fixed tier target.
     */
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

    private void ensureTopMarker()
    {
        if (level != null)
        {
            FurnaceFootprint.SMELTING.fillFreeCells(level, worldPosition, getBlockState());
        }
        if (level != null && level.getBlockState(worldPosition.above()).isAir())
        {
            level.setBlock(worldPosition.above(), ModBlocks.SMELTING_FURNACE_TOP.get().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    private void setActiveState(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(SmeltingFurnaceBlock.LIT) && state.getValue(SmeltingFurnaceBlock.LIT) != active)
        {
            level.setBlock(worldPosition, state.setValue(SmeltingFurnaceBlock.LIT, active), Block.UPDATE_ALL);
        }
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public boolean isInputValid(ItemStack stack)
    {
        return SmeltingRecipe.find(level, stack) != null
            || SlagRecyclingRecipe.find(level, stack) != null;
    }

    public boolean isAuxValid(int slot, ItemStack stack)
    {
        if (slot == SLOT_REDUCTANT)
        {
            return stack.is(ModTags.Items.SMELTER_REDUCTANT);
        }
        if (slot == SLOT_FLUX)
        {
            return stack.is(ModTags.Items.SMELTER_FLUX);
        }
        return false;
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
        final ItemStack input = inventory.getStackInSlot(SLOT_INPUT);
        final SlagRecyclingRecipe slagRecipe = SlagRecyclingRecipe.find(level, input);
        if (slagRecipe != null)
        {
            return slagRecipe.getTime();
        }
        final SmeltingRecipe recipe = SmeltingRecipe.find(level, input);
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

    public SmeltingFurnaceStatus getStatus()
    {
        return status;
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }
        if (pendingMb > 0)
        {
            Block.popResource(level, worldPosition, SmelterSlagItem.create(pendingMetal, pendingMb, "remainder"));
            pendingMb = 0;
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
        return Component.translatable("block.vaporeora.smelting_furnace");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new SmeltingFurnaceMenu(containerId, playerInventory, this);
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
        tag.putString("PendingMetal", pendingMetal);
        tag.putInt("PendingMb", pendingMb);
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
        pendingMetal = tag.getString("PendingMetal");
        pendingMb = Math.max(0, tag.getInt("PendingMb"));
        batchRecipe = null;
    }
}
