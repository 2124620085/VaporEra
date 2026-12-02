package com.vaporeora.vaporeoramod.content.casting;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.dries007.tfc.common.blockentities.MoldTableBlockEntity;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.common.component.mold.IMold;
import net.dries007.tfc.common.recipes.CastingRecipe;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.data.FluidHeat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Metal condenser: a 9-mold casting table that pulls molten metal directly
 * from an adjacent TFC crucible. P0 implements the core casting loop; the
 * thermal substrate and coolant loop are added in later phases.
 */
public class MetalCondenserBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int MOLD_SLOTS = 9;
    public static final int OUTPUT_SLOTS = 9;
    public static final int OUTPUT_START = MOLD_SLOTS;
    public static final int SUBSTRATE_SLOT = MOLD_SLOTS + OUTPUT_SLOTS;
    public static final int SLOT_COUNT = SUBSTRATE_SLOT + 1;
    public static final int MACHINE_SLOTS = SLOT_COUNT;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot >= OUTPUT_START && slot < SUBSTRATE_SLOT ? 64 : 1;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            if (slot < MOLD_SLOTS)
            {
                return stack.is(TFCTags.Items.USABLE_IN_MOLD_TABLE);
            }
            if (slot == SUBSTRATE_SLOT)
            {
                return stack.getItem() instanceof ThermalPlateItem;
            }
            return false;
        }
    };

    private final FluidTank coolantInput = new FluidTank(Config.METAL_CONDENSER_COOLANT_TANK.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return isCoolantFluid(stack.getFluid());
        }
    };

    private final FluidTank coolantOutput = new FluidTank(Config.METAL_CONDENSER_COOLANT_TANK.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().isSame(Fluids.WATER);
        }
    };

    private final IFluidHandler inputOnlyHandler = new IFluidHandler()
    {
        @Override
        public int getTanks()
        {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank)
        {
            return coolantInput.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank)
        {
            return coolantInput.getTankCapacity(0);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack)
        {
            return coolantInput.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action)
        {
            return coolantInput.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action)
        {
            return FluidStack.EMPTY;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action)
        {
            return FluidStack.EMPTY;
        }
    };

    private final IFluidHandler outputOnlyHandler = new IFluidHandler()
    {
        @Override
        public int getTanks()
        {
            return 1;
        }

        @Override
        public FluidStack getFluidInTank(int tank)
        {
            return coolantOutput.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank)
        {
            return coolantOutput.getTankCapacity(0);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack)
        {
            return coolantOutput.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action)
        {
            return 0;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action)
        {
            return coolantOutput.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action)
        {
            return coolantOutput.drain(maxDrain, action);
        }
    };

    private final IFluidHandler combinedHandler = new IFluidHandler()
    {
        @Override
        public int getTanks()
        {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank)
        {
            return tank == 0 ? coolantInput.getFluidInTank(0) : coolantOutput.getFluidInTank(0);
        }

        @Override
        public int getTankCapacity(int tank)
        {
            return tank == 0 ? coolantInput.getTankCapacity(0) : coolantOutput.getTankCapacity(0);
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack)
        {
            return tank == 0 ? coolantInput.isFluidValid(0, stack) : coolantOutput.isFluidValid(0, stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action)
        {
            return coolantInput.fill(resource, action);
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action)
        {
            return coolantOutput.drain(resource, action);
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action)
        {
            return coolantOutput.drain(maxDrain, action);
        }
    };

    private boolean pouring;
    private int pourCooldown;
    private int finishCooldown;
    private int outputCooldown;
    private MetalCondenserStatus status = MetalCondenserStatus.IDLE;

    public MetalCondenserBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.METAL_CONDENSER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MetalCondenserBlockEntity condenser)
    {
        if (level.isClientSide)
        {
            return;
        }
        condenser.tick();
    }

    private void tick()
    {
        if (pouring)
        {
            if (pourCooldown > 0)
            {
                pourCooldown--;
            }
            if (pourCooldown == 0)
            {
                pourBatch();
                pourCooldown = Math.max(1, Config.METAL_CONDENSER_POUR_TICKS_PER_MB.get());
            }
        }

        applyCoolantCooling();
        applySubstrateCooling();
        updateSubstrate();

        if (finishCooldown > 0)
        {
            finishCooldown--;
        }
        if (finishCooldown == 0)
        {
            finishMolds();
            finishCooldown = 10;
        }

        if (outputCooldown > 0)
        {
            outputCooldown--;
        }
        if (outputCooldown == 0)
        {
            autoOutput();
            outputCooldown = Math.max(1, Config.METAL_CONDENSER_AUTO_OUTPUT_TICKS.get());
        }

        updateStatus();
    }

    /**
     * Pour a parallel batch from the adjacent crucible. The number of molds
     * opened at once is limited by how many full molds the remaining metal
     * could fill, so a small remainder (for example 56 mB) is concentrated
     * into one mold instead of being split across many.
     */
    private void pourBatch()
    {
        if (hasBlockedOutput())
        {
            blockPouring(MetalCondenserStatus.OUTPUT_FULL);
            return;
        }

        final CrucibleBlockEntity crucible = findCrucible();
        if (crucible == null)
        {
            blockPouring(MetalCondenserStatus.NO_CRUCIBLE);
            return;
        }

        final Optional<IFluidHandler> handlerOpt = MoldTableBlockEntity.getFluidHandlerIfAppropriate(crucible, Optional.empty());
        if (handlerOpt.isEmpty())
        {
            blockPouring(crucible.getAlloy().isEmpty()
                ? MetalCondenserStatus.NO_FLUID
                : MetalCondenserStatus.CRUCIBLE_NOT_MOLTEN);
            return;
        }
        final IFluidHandler handler = handlerOpt.get();

        final FluidStack sample = handler.drain(1, IFluidHandler.FluidAction.SIMULATE);
        if (sample.isEmpty())
        {
            blockPouring(MetalCondenserStatus.NO_FLUID);
            return;
        }

        final int fluidAmount = handler.getFluidInTank(0).getAmount();
        final List<MoldCandidate> candidates = collectMoldCandidates(sample);
        if (candidates.isEmpty())
        {
            if (hasMoltenMold())
            {
                blockPouring(MetalCondenserStatus.COOLING);
            }
            else if (hasIncompleteMold())
            {
                blockPouring(MetalCondenserStatus.MOLD_INCOMPLETE);
            }
            else
            {
                blockPouring(MetalCondenserStatus.NO_MOLD);
            }
            return;
        }

        // Fill nearly-complete molds first, then empty ones.
        candidates.sort(Comparator.comparingInt(MoldCandidate::remaining));

        int maxRemaining = 0;
        for (MoldCandidate candidate : candidates)
        {
            maxRemaining = Math.max(maxRemaining, candidate.remaining());
        }
        final int parallel = Math.max(1,
            Math.min(candidates.size(), fluidAmount / Math.max(1, maxRemaining)));

        boolean poured = false;
        for (int i = 0; i < parallel; i++)
        {
            final FluidStack drained = handler.drain(1, IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty())
            {
                break;
            }
            Helpers.mergeOutputFluidIntoSlot(inventory, drained, crucible.getTemperature(),
                candidates.get(i).slot());
            addSubstrateHeat(crucible.getTemperature(), drained);
            poured = true;
        }

        if (!poured)
        {
            blockPouring(MetalCondenserStatus.NO_FLUID);
            return;
        }
        setStatus(MetalCondenserStatus.POURING);
        setChanged();
    }

    private List<MoldCandidate> collectMoldCandidates(FluidStack fluid)
    {
        final List<MoldCandidate> candidates = new ArrayList<>();
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final IMold mold = IMold.get(stack);
            if (mold == null || mold.fill(fluid.copyWithAmount(1), IFluidHandler.FluidAction.SIMULATE) <= 0)
            {
                continue;
            }
            final int remaining = mold.getTankCapacity(0) - mold.getFluidInTank(0).getAmount();
            if (remaining > 0)
            {
                candidates.add(new MoldCandidate(slot, remaining));
            }
        }
        return candidates;
    }

    private record MoldCandidate(int slot, int remaining) {}

    /**
     * Add the heat of one poured mB to the installed thermal plate. The plate
     * temperature is stored by TFC's item heat component, so it also cools
     * naturally when removed from the machine.
     */
    private void addSubstrateHeat(float metalTemperature, FluidStack fluid)
    {
        final ItemStack plateStack = inventory.getStackInSlot(SUBSTRATE_SLOT);
        if (plateStack.isEmpty())
        {
            return;
        }
        final IHeat substrateHeat = HeatCapability.get(plateStack);
        if (substrateHeat == null)
        {
            return;
        }
        final FluidHeat metal = FluidHeat.get(fluid.getFluid());
        if (metal == null)
        {
            return;
        }
        // The crucible is usually hotter than the metal's melting point to
        // keep it liquid. Heating the plate toward that superheated value
        // makes copper plates melt on copper batches, which contradicts the
        // design table; use the metal's melting point instead, plus a
        // configurable margin for harsher packs.
        final float sourceTemperature = Math.min(metalTemperature,
            metal.meltTemperature()
                + Config.METAL_CONDENSER_SUBSTRATE_HEAT_MARGIN.get().floatValue());
        substrateHeat.addTemperatureFromSourceWithHeatCapacity(sourceTemperature,
            metal.heatCapacity(fluid.getAmount()));
    }

    /**
     * The plate only accelerates mold cooling; the metal's heat is already
     * accounted for when it is poured, so this does not re-add heat.
     */
    private void applySubstrateCooling()
    {
        final ThermalPlateItem plate = getSubstratePlate();
        if (plate == null || plate.multiplier() <= 1.0f)
        {
            return;
        }
        final float extraPerTick = (plate.multiplier() - 1.0f)
            * TFCConfig.SERVER.itemCoolingModifier.get().floatValue();

        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final IMold mold = IMold.get(stack);
            if (mold == null || mold.getFluidInTank(0).isEmpty() || !mold.isMolten())
            {
                continue;
            }
            final IHeat heat = HeatCapability.get(stack);
            if (heat == null)
            {
                continue;
            }
            final float before = heat.getTemperature();
            if (before <= 0)
            {
                continue;
            }
            final float after = Math.max(0, before - extraPerTick / heat.getHeatCapacity());
            if (after < before)
            {
                heat.setTemperature(after);
            }
        }
    }

    private void applyCoolantCooling()
    {
        final ItemStack plateStack = inventory.getStackInSlot(SUBSTRATE_SLOT);
        if (plateStack.isEmpty())
        {
            return;
        }
        final IHeat heat = HeatCapability.get(plateStack);
        if (heat == null || coolantInput.getFluidAmount() <= 0)
        {
            return;
        }

        final FluidStack coolant = coolantInput.getFluid();
        final float coolantTemperature = coolantTemperature(coolant.getFluid());
        final float minPlateTemperature = Config.METAL_CONDENSER_COOLANT_MIN_PLATE_TEMPERATURE.get()
            .floatValue();
        if (heat.getTemperature() <= minPlateTemperature
            || heat.getTemperature() <= coolantTemperature + 1.0f)
        {
            return;
        }

        int amount = Math.min(Config.METAL_CONDENSER_COOLANT_FLOW_PER_TICK.get(),
            coolantInput.getFluidAmount());
        amount = Math.min(amount, coolantOutput.getCapacity() - coolantOutput.getFluidAmount());
        if (amount <= 0)
        {
            return;
        }
        final int accepted = coolantOutput.fill(new FluidStack(Fluids.WATER, amount),
            IFluidHandler.FluidAction.SIMULATE);
        amount = Math.min(amount, accepted);
        if (amount <= 0)
        {
            return;
        }

        final FluidStack drained = coolantInput.drain(amount, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty())
        {
            return;
        }
        coolantOutput.fill(new FluidStack(Fluids.WATER, drained.getAmount()),
            IFluidHandler.FluidAction.EXECUTE);
        final float cooling = coolingStrength(drained.getFluid()) * drained.getAmount();
        if (cooling > 0.0f)
        {
            heat.addTemperatureFromSourceWithHeatCapacity(coolantTemperature, cooling);
        }
        setChanged();
    }

    private static float coolantTemperature(Fluid fluid)
    {
        final int kelvin = fluid.getFluidType().getTemperature();
        final float temperature = kelvin > 0 ? kelvin - 273.15f : 20.0f;
        // TFC item temperatures clamp at 0°C. Ice water at -23°C would
        // otherwise keep "cooling" a plate that is already at the floor and
        // drain the tank forever.
        return Math.max(0.0f, temperature);
    }

    private static float coolingStrength(Fluid fluid)
    {
        if (fluid.isSame(Fluids.WATER))
        {
            return Config.METAL_CONDENSER_WATER_COOLING.get().floatValue();
        }
        if (fluid.isSame(ModFluids.COLD_WATER_SOURCE.get()))
        {
            return Config.METAL_CONDENSER_COLD_WATER_COOLING.get().floatValue();
        }
        if (fluid.isSame(ModFluids.ICE_WATER_SOURCE.get()))
        {
            return Config.METAL_CONDENSER_ICE_WATER_COOLING.get().floatValue();
        }
        return 0.0f;
    }

    private static boolean isCoolantFluid(Fluid fluid)
    {
        return fluid.isSame(Fluids.WATER)
            || fluid.isSame(ModFluids.COLD_WATER_SOURCE.get())
            || fluid.isSame(ModFluids.ICE_WATER_SOURCE.get());
    }

    public int getCoolantKind()
    {
        final Fluid fluid = coolantInput.getFluid().getFluid();
        if (fluid.isSame(Fluids.WATER))
        {
            return 1;
        }
        if (fluid.isSame(ModFluids.COLD_WATER_SOURCE.get()))
        {
            return 2;
        }
        if (fluid.isSame(ModFluids.ICE_WATER_SOURCE.get()))
        {
            return 3;
        }
        return 0;
    }

    public FluidTank getCoolantInput()
    {
        return coolantInput;
    }

    public FluidTank getCoolantOutput()
    {
        return coolantOutput;
    }

    public IFluidHandler getFluidHandler(@Nullable Direction side)
    {
        if (side == Direction.UP)
        {
            return inputOnlyHandler;
        }
        if (side == Direction.DOWN)
        {
            return outputOnlyHandler;
        }
        return combinedHandler;
    }

    private boolean needsCoolant()
    {
        final ThermalPlateItem plate = getSubstratePlate();
        return plate != null && !plate.isIndestructible();
    }

    private boolean isCoolantOutputFull()
    {
        return coolantOutput.getFluidAmount() >= coolantOutput.getCapacity();
    }

    private void updateSubstrate()
    {
        final ItemStack plateStack = inventory.getStackInSlot(SUBSTRATE_SLOT);
        if (plateStack.isEmpty() || !(plateStack.getItem() instanceof ThermalPlateItem plate))
        {
            return;
        }
        final IHeat heat = HeatCapability.get(plateStack);
        if (heat == null)
        {
            return;
        }
        final float temperature = heat.getTemperature();

        if (plate.isIndestructible())
        {
            final int cap = Config.METAL_CONDENSER_GRAPHITE_MAX_TEMPERATURE.get();
            if (temperature > cap)
            {
                heat.setTemperature(cap);
            }
            return;
        }

        final float melt = plate.meltTemperature();
        final float warning = melt
            * Config.METAL_CONDENSER_SUBSTRATE_WARNING_FRACTION.get().floatValue();
        if (temperature >= warning && level != null && level.getGameTime() % 20 == 0)
        {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                SoundSource.BLOCKS, 0.3f, 1.4f);
            if (level instanceof ServerLevel serverLevel)
            {
                serverLevel.sendParticles(ParticleTypes.SMOKE,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                    4, 0.25, 0.1, 0.25, 0.01);
            }
        }

        if (temperature >= melt)
        {
            inventory.setStackInSlot(SUBSTRATE_SLOT, ItemStack.EMPTY);
            pouring = false;
            status = MetalCondenserStatus.SUBSTRATE_MELTED;
            if (level != null)
            {
                level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH,
                    SoundSource.BLOCKS, 1.0f, 0.7f);
                if (level instanceof ServerLevel serverLevel)
                {
                    serverLevel.sendParticles(ParticleTypes.LARGE_SMOKE,
                        worldPosition.getX() + 0.5, worldPosition.getY() + 1.0, worldPosition.getZ() + 0.5,
                        16, 0.4, 0.2, 0.4, 0.02);
                }
            }
            setChanged();
        }
    }

    @Nullable
    private ThermalPlateItem getSubstratePlate()
    {
        final ItemStack stack = inventory.getStackInSlot(SUBSTRATE_SLOT);
        return stack.getItem() instanceof ThermalPlateItem plate ? plate : null;
    }

    public int getSubstrateTemperature()
    {
        final IHeat heat = HeatCapability.get(inventory.getStackInSlot(SUBSTRATE_SLOT));
        return heat == null ? 0 : Math.round(heat.getTemperature());
    }

    public int getSubstrateMaxTemperature()
    {
        final ThermalPlateItem plate = getSubstratePlate();
        if (plate == null)
        {
            return 1;
        }
        if (plate.isIndestructible())
        {
            return Config.METAL_CONDENSER_GRAPHITE_MAX_TEMPERATURE.get();
        }
        return Math.max(1, Math.round(plate.meltTemperature()));
    }

    public float getSubstrateMultiplier()
    {
        final ThermalPlateItem plate = getSubstratePlate();
        return plate == null ? 1.0f : plate.multiplier();
    }

    private boolean isSubstrateHot()
    {
        final ThermalPlateItem plate = getSubstratePlate();
        if (plate == null || plate.isIndestructible())
        {
            return false;
        }
        final IHeat heat = HeatCapability.get(inventory.getStackInSlot(SUBSTRATE_SLOT));
        if (heat == null)
        {
            return false;
        }
        final float warning = plate.meltTemperature()
            * Config.METAL_CONDENSER_SUBSTRATE_WARNING_FRACTION.get().floatValue();
        return heat.getTemperature() >= warning;
    }

    /**
     * Quick-insert a thermal plate into the substrate slot.
     */
    public boolean insertSubstrate(ItemStack stack)
    {
        if (!(stack.getItem() instanceof ThermalPlateItem))
        {
            return false;
        }
        if (!inventory.getStackInSlot(SUBSTRATE_SLOT).isEmpty())
        {
            return false;
        }
        inventory.setStackInSlot(SUBSTRATE_SLOT, stack.split(1));
        if (status == MetalCondenserStatus.SUBSTRATE_MELTED)
        {
            status = MetalCondenserStatus.IDLE;
        }
        setChanged();
        return true;
    }

    /**
     * Move finished castings from cooled molds into the shared 9-slot output
     * buffer. The buffer is not tied to individual molds, so any mold can use
     * any free output slot.
     */
    private void finishMolds()
    {
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final IMold mold = IMold.get(stack);
            if (mold == null || mold.getFluidInTank(0).isEmpty() || mold.isMolten())
            {
                continue;
            }

            final CastingRecipe recipe = CastingRecipe.get(mold);
            if (recipe == null)
            {
                continue;
            }
            final ItemStack result = recipe.assemble(mold);
            if (result.isEmpty() || !canInsertOutput(result))
            {
                continue;
            }
            if (!insertOutput(result))
            {
                continue;
            }

            mold.drainIgnoringTemperature(Integer.MAX_VALUE, IFluidHandler.FluidAction.EXECUTE);
            inventory.setStackInSlot(slot, stack);
            setChanged();
        }
    }

    private boolean canInsertOutput(ItemStack result)
    {
        int remaining = result.getCount();
        for (int slot = OUTPUT_START; slot < SUBSTRATE_SLOT && remaining > 0; slot++)
        {
            final ItemStack output = inventory.getStackInSlot(slot);
            if (output.isEmpty())
            {
                remaining -= Math.min(remaining, result.getMaxStackSize());
            }
            else if (ItemStack.isSameItemSameComponents(output, result))
            {
                remaining -= Math.min(remaining, output.getMaxStackSize() - output.getCount());
            }
        }
        return remaining <= 0;
    }

    private boolean insertOutput(ItemStack result)
    {
        final ItemStack remaining = result.copy();

        // First pass: merge into existing matching stacks.
        for (int slot = OUTPUT_START; slot < SUBSTRATE_SLOT && !remaining.isEmpty(); slot++)
        {
            final ItemStack output = inventory.getStackInSlot(slot);
            if (!output.isEmpty() && ItemStack.isSameItemSameComponents(output, remaining))
            {
                final int moved = Math.min(output.getMaxStackSize() - output.getCount(),
                    remaining.getCount());
                if (moved > 0)
                {
                    output.grow(moved);
                    remaining.shrink(moved);
                    inventory.setStackInSlot(slot, output);
                }
            }
        }

        // Second pass: fill empty slots.
        for (int slot = OUTPUT_START; slot < SUBSTRATE_SLOT && !remaining.isEmpty(); slot++)
        {
            if (inventory.getStackInSlot(slot).isEmpty())
            {
                final int moved = Math.min(remaining.getMaxStackSize(), remaining.getCount());
                final ItemStack placed = remaining.copy();
                placed.setCount(moved);
                inventory.setStackInSlot(slot, placed);
                remaining.shrink(moved);
            }
        }
        return remaining.isEmpty();
    }

    private void autoOutput()
    {
        if (level == null)
        {
            return;
        }
        final IItemHandler target = level.getCapability(
            Capabilities.ItemHandler.BLOCK, worldPosition.below(), Direction.UP);
        if (target == null)
        {
            return;
        }

        boolean changed = false;
        for (int slot = OUTPUT_START; slot < SUBSTRATE_SLOT; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final ItemStack remainder = ItemHandlerHelper.insertItemStacked(target, stack, false);
            if (remainder.getCount() != stack.getCount())
            {
                inventory.setStackInSlot(slot, remainder);
                changed = true;
            }
        }
        if (changed)
        {
            setChanged();
        }
    }

    private void updateStatus()
    {
        if (pouring)
        {
            // Keep the blocking reason set by pourBatch. If we are actively
            // pouring, show coolant/overheat warnings instead.
            if (status == MetalCondenserStatus.POURING
                || status == MetalCondenserStatus.SUBSTRATE_HOT
                || status == MetalCondenserStatus.NO_COOLANT
                || status == MetalCondenserStatus.COOLANT_OUTPUT_FULL)
            {
                if (isCoolantOutputFull())
                {
                    status = MetalCondenserStatus.COOLANT_OUTPUT_FULL;
                }
                else if (needsCoolant() && coolantInput.getFluidAmount() <= 0)
                {
                    status = MetalCondenserStatus.NO_COOLANT;
                }
                else if (isSubstrateHot())
                {
                    status = MetalCondenserStatus.SUBSTRATE_HOT;
                }
                else
                {
                    status = MetalCondenserStatus.POURING;
                }
            }
            return;
        }
        if (status == MetalCondenserStatus.SUBSTRATE_MELTED)
        {
            return;
        }
        if (isSubstrateHot())
        {
            status = MetalCondenserStatus.SUBSTRATE_HOT;
            return;
        }
        if (hasMoltenMold())
        {
            status = MetalCondenserStatus.COOLING;
            return;
        }
        if (hasBlockedOutput())
        {
            status = MetalCondenserStatus.OUTPUT_FULL;
            return;
        }
        if (hasIncompleteMold())
        {
            status = MetalCondenserStatus.MOLD_INCOMPLETE;
            return;
        }
        status = MetalCondenserStatus.IDLE;
    }

    private boolean hasMoltenMold()
    {
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final IMold mold = IMold.get(stack);
            if (mold != null && !mold.getFluidInTank(0).isEmpty() && mold.isMolten())
            {
                return true;
            }
        }
        return false;
    }

    private boolean hasIncompleteMold()
    {
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final IMold mold = IMold.get(stack);
            if (mold == null || mold.getFluidInTank(0).isEmpty() || mold.isMolten())
            {
                continue;
            }
            if (CastingRecipe.get(mold) == null)
            {
                return true;
            }
        }
        return false;
    }

    private boolean hasBlockedOutput()
    {
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (stack.isEmpty())
            {
                continue;
            }
            final IMold mold = IMold.get(stack);
            if (mold == null || mold.getFluidInTank(0).isEmpty() || mold.isMolten())
            {
                continue;
            }
            final CastingRecipe recipe = CastingRecipe.get(mold);
            if (recipe == null)
            {
                continue;
            }
            final ItemStack result = recipe.assemble(mold);
            if (!result.isEmpty() && !canInsertOutput(result))
            {
                return true;
            }
        }
        return false;
    }

    @Nullable
    private CrucibleBlockEntity findCrucible()
    {
        if (level == null)
        {
            return null;
        }
        final Direction facing = getBlockState().getValue(MetalCondenserBlock.FACING);
        final Direction[] order = {
            facing.getOpposite(), facing.getClockWise(), facing.getCounterClockWise(), facing
        };
        for (Direction direction : order)
        {
            final BlockEntity entity = level.getBlockEntity(worldPosition.relative(direction));
            if (entity instanceof CrucibleBlockEntity crucible)
            {
                return crucible;
            }
        }
        return null;
    }

    public void togglePouring(Player player)
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (pouring)
        {
            pouring = false;
            status = MetalCondenserStatus.IDLE;
            player.displayClientMessage(
                Component.translatable("message.vaporeora.metal_condenser.stopped"), true);
            setChanged();
            return;
        }

        // The toggle only controls the input desire. Temporary blockers such
        // as an empty crucible, no mold, or a full output do not turn it off;
        // pourBatch reports the reason and retries every cycle.
        pouring = true;
        status = MetalCondenserStatus.POURING;
        pourCooldown = 0;
        player.displayClientMessage(
            Component.translatable("message.vaporeora.metal_condenser.started"), true);
        setChanged();
    }

    private void blockPouring(MetalCondenserStatus newStatus)
    {
        setStatus(newStatus);
    }

    private void setStatus(MetalCondenserStatus newStatus)
    {
        if (status != newStatus)
        {
            status = newStatus;
            setChanged();
        }
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }
        pouring = false;
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty())
            {
                Block.popResource(level, worldPosition, stack);
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        dropFluidTank(coolantInput, getCoolantKind());
        dropFluidTank(coolantOutput, 1);
    }

    private void dropFluidTank(FluidTank tank, int kind)
    {
        if (level == null)
        {
            return;
        }
        int amount = tank.getFluidAmount();
        while (amount >= 1000)
        {
            final ItemStack bucket = switch (kind)
            {
                case 2 -> new ItemStack(ModItems.COLD_WATER_BUCKET.get());
                case 3 -> new ItemStack(ModItems.ICE_WATER_BUCKET.get());
                default -> new ItemStack(Items.WATER_BUCKET);
            };
            Block.popResource(level, worldPosition, bucket);
            amount -= 1000;
        }
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    /**
     * Quick-insert a mold into the first empty mold slot.
     */
    public boolean insertMold(ItemStack stack)
    {
        if (stack.isEmpty() || !stack.is(TFCTags.Items.USABLE_IN_MOLD_TABLE))
        {
            return false;
        }
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            if (inventory.getStackInSlot(slot).isEmpty())
            {
                inventory.setStackInSlot(slot, stack.split(1));
                return true;
            }
        }
        return false;
    }

    public MetalCondenserStatus getStatus()
    {
        return status;
    }

    public boolean isPouring()
    {
        return pouring;
    }

    public int getMoldMask()
    {
        int mask = 0;
        for (int slot = 0; slot < MOLD_SLOTS; slot++)
        {
            if (!inventory.getStackInSlot(slot).isEmpty())
            {
                mask |= 1 << slot;
            }
        }
        return mask;
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.metal_condenser");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new MetalCondenserMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, net.minecraft.network.RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.put("CoolantInput", coolantInput.writeToNBT(registries, new CompoundTag()));
        tag.put("CoolantOutput", coolantOutput.writeToNBT(registries, new CompoundTag()));
        tag.putBoolean("pouring", pouring);
        tag.putInt("pourCooldown", pourCooldown);
        tag.putInt("finishCooldown", finishCooldown);
        tag.putInt("outputCooldown", outputCooldown);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        coolantInput.readFromNBT(registries, tag.getCompound("CoolantInput"));
        coolantOutput.readFromNBT(registries, tag.getCompound("CoolantOutput"));
        pouring = tag.getBoolean("pouring");
        pourCooldown = tag.getInt("pourCooldown");
        finishCooldown = tag.getInt("finishCooldown");
        outputCooldown = tag.getInt("outputCooldown");
        status = pouring ? MetalCondenserStatus.POURING : MetalCondenserStatus.IDLE;
    }
}
