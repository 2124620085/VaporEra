package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.content.smelting.SmelterSlagItem;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import net.minecraft.server.level.ServerLevel;
import com.vaporeora.vaporeoramod.registry.ModTags;
import net.dries007.tfc.common.blockentities.CrucibleBlockEntity;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.dries007.tfc.util.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Bessemer converter (P2 + P3a + P3b + P4 + P5).
 *
 * <p>10-slot layout:
 * <ul>
 *     <li>0: phosphorus additive / flux</li>
 *     <li>1: sulfur additive (soda ash / wood ash / converter desulfurizer)</li>
 *     <li>2: silicon additive (ferrosilicon)</li>
 *     <li>3: manganese additive (ferromanganese)</li>
 *     <li>4: slag output</li>
 *     <li>5: refractory lining (acid silica / basic dolomite / magnesia-carbon)</li>
 *     <li>6: carburizer (charcoal / charcoal powder for optional post-blow carbon recovery)</li>
 *     <li>7: alloy primary slot (nickel for black; black steel for blue/red)</li>
 *     <li>8: alloy secondary slot (black bronze / bismuth bronze / brass)</li>
 *     <li>9: alloy tertiary slot (unused for black; sterling silver / rose gold)</li>
 * </ul></p>
 */
public class BessemerConverterBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int SLOT_PHOSPHORUS = 0;
    public static final int SLOT_SULFUR = 1;
    public static final int SLOT_SILICON = 2;
    public static final int SLOT_MANGANESE = 3;
    public static final int SLOT_FLUX = SLOT_PHOSPHORUS;
    public static final int SLOT_SLAG = 4;
    public static final int SLOT_LINING = 5;
    public static final int SLOT_CARBURIZER = 6;
    public static final int SLOT_ALLOY_PRIMARY = 7;
    public static final int SLOT_ALLOY_SECONDARY = 8;
    public static final int SLOT_ALLOY_TERTIARY = 9;
    public static final int SLOT_BLUEPRINT = 10;
    static final int SLOT_COUNT = 11;
    public static final int[] ADDITIVE_SLOTS = {
        SLOT_PHOSPHORUS, SLOT_SULFUR, SLOT_SILICON, SLOT_MANGANESE
    };

    /** The alloy slots ignore the normal 16-ingot TFC stack cap; 64 = 6400 mB. */
    public static final int ALLOY_SLOT_STACK_LIMIT = 64;

    public static boolean isAlloySlot(int slot)
    {
        return slot == SLOT_ALLOY_PRIMARY || slot == SLOT_ALLOY_SECONDARY || slot == SLOT_ALLOY_TERTIARY;
    }

    private static final int INVENTORY_LAYOUT_VERSION = 6;
    private ItemStack legacyMasterOutput = ItemStack.EMPTY;
    private static final int STRUCTURE_CHECK_INTERVAL = 20;
    private static final int AIR_CHECK_INTERVAL = 10;
    private static final int FLUID_TRANSFER_INTERVAL = 5;
    private static final int TRAIL_INTERVAL = 10;
    private static final int TRAIL_MAX_POINTS = 1200;

    public static final int VISUAL_IDLE = 0;
    public static final int VISUAL_TAP_OUT = 1;
    public static final int VISUAL_TAP_RETURN = 2;
    public static final int TAP_OUT_TICKS = 60;
    public static final int TAP_RETURN_TICKS = 40;
    public static final int TAP_TRANSFER_TICK = 30;

    private record TrailPoint(int carbonMilli, int temperature)
    {
    }

    private record CarbonRange(double min, double max)
    {
    }

    private ConverterAlloyMode alloyMode = ConverterAlloyMode.BLACK;
    private boolean masterModeSelected;
    private boolean regrowthSelected;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot == SLOT_BLUEPRINT && !hasMasterBlueprint())
            {
                masterModeSelected = false;
                regrowthSelected = false;
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == SLOT_LINING || slot == SLOT_BLUEPRINT ? 1 : 64;
        }

        /**
         * TFC metal ingots normally stack to 16. The alloy slots intentionally
         * ignore that cap: blue/red steel need 20-22 black steel ingots in one
         * slot. Only the three alloy slots are affected; the player inventory
         * still uses the item's normal stack size.
         */
        @Override
        protected int getStackLimit(int slot, ItemStack stack)
        {
            if (isAlloySlot(slot))
            {
                return getSlotLimit(slot);
            }
            return super.getStackLimit(slot, stack);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate)
        {
            if (slot == SLOT_LINING && !canChangeLining()) return ItemStack.EMPTY;
            if (slot == SLOT_BLUEPRINT && (isAlloying() || pendingRegrowthBatches > 0)) return ItemStack.EMPTY;
            if (pendingRegrowthBatches > 0 && isAlloySlot(slot)) return ItemStack.EMPTY;
            if (isAlloySlot(slot) && amount > 0)
            {
                final ItemStack existing = getStackInSlot(slot);
                if (existing.isEmpty())
                {
                    return ItemStack.EMPTY;
                }
                final int toExtract = Math.min(amount, existing.getCount());
                if (toExtract <= 0)
                {
                    return ItemStack.EMPTY;
                }
                if (toExtract >= existing.getCount())
                {
                    if (!simulate)
                    {
                        setStackInSlot(slot, ItemStack.EMPTY);
                    }
                    return existing.copy();
                }
                final ItemStack extracted = existing.copyWithCount(toExtract);
                if (!simulate)
                {
                    setStackInSlot(slot, existing.copyWithCount(existing.getCount() - toExtract));
                }
                return extracted;
            }
            return super.extractItem(slot, amount, simulate);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            if (slot == SLOT_LINING && !canChangeLining()) return false;
            if (pendingRegrowthBatches > 0 && isAlloySlot(slot)) return false;
            if (isAlloySlot(slot) && isRegrowthSelected())
            {
                return slot == SLOT_ALLOY_PRIMARY && stack.is(ModItems.WOOTZ_FRAGMENT.get());
            }
            if (isAlloySlot(slot) && isMasterModeSelected())
            {
                var plan = masterAlloyPlan();
                return plan == null || stack.is(plan.item(slot - SLOT_ALLOY_PRIMARY));
            }
            return switch (slot)
            {
                case SLOT_BLUEPRINT -> !isAlloying() && stack.is(ModItems.MASTER_ALLOY_BLUEPRINT.get());
                case SLOT_PHOSPHORUS -> stack.is(ModTags.Items.SMELTER_FLUX)
                    || DephosphorizerTier.fromStack(stack) != DephosphorizerTier.NONE;
                case SLOT_SULFUR -> ConverterAdditives.isSulfurSlotItem(stack);
                case SLOT_SILICON -> ConverterAdditives.isSiliconSlotItem(stack);
                case SLOT_MANGANESE -> ConverterAdditives.isManganeseSlotItem(stack);
                case SLOT_LINING -> ConverterLiningTier.fromStack(stack) != ConverterLiningTier.NONE;
                case SLOT_CARBURIZER -> ConverterAdditives.isCarburizer(stack);
                case SLOT_ALLOY_PRIMARY -> alloyMode.isPrimaryIngot(stack);
                case SLOT_ALLOY_SECONDARY -> alloyMode.isSecondaryIngot(stack);
                case SLOT_ALLOY_TERTIARY -> alloyMode.isTertiaryIngot(stack);
                default -> false;
            };
        }
    };

    private final FluidTank inputTank = new FluidTank(Config.BESSEMER_CONVERTER_TANK_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return isInputFluid(stack.getFluid());
        }
    };

    private final FluidTank outputTank = new FluidTank(Config.BESSEMER_CONVERTER_TANK_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return isOutputFluid(stack.getFluid());
        }
    };

    private final IFluidHandler fluidHandler = new IFluidHandler()
    {
        @Override
        public int getTanks()
        {
            return 2;
        }

        @Override
        public FluidStack getFluidInTank(int tank)
        {
            return tank == 0 ? inputTank.getFluid() : outputTank.getFluid();
        }

        @Override
        public int getTankCapacity(int tank)
        {
            return tank == 0 ? inputTank.getCapacity() : outputTank.getCapacity();
        }

        @Override
        public boolean isFluidValid(int tank, FluidStack stack)
        {
            return tank == 0 && inputTank.isFluidValid(stack);
        }

        @Override
        public int fill(FluidStack resource, FluidAction action)
        {
            if (resource.isEmpty() || operation != Operation.IDLE || hasComposition)
            {
                return 0;
            }
            final int filled = inputTank.fill(resource, action);
            if (filled > 0 && action.execute())
            {
                setChanged();
            }
            return filled;
        }

        @Override
        public FluidStack drain(FluidStack resource, FluidAction action)
        {
            if (isTapping())
            {
                return FluidStack.EMPTY;
            }
            final FluidStack drained = outputTank.drain(resource, action);
            if (!drained.isEmpty() && action.execute())
            {
                setChanged();
            }
            return drained;
        }

        @Override
        public FluidStack drain(int maxDrain, FluidAction action)
        {
            if (isTapping())
            {
                return FluidStack.EMPTY;
            }
            final FluidStack drained = outputTank.drain(maxDrain, action);
            if (!drained.isEmpty() && action.execute())
            {
                setChanged();
            }
            return drained;
        }
    };

    // Only blowing and stirring survive a save. A pour is transient, and its
    // material transfer is attempted only when leaving TILTING.
    private enum Operation { IDLE, BLOWING, ALLOYING, TILTING, POURING, RETURNING }

    private Operation operation = Operation.IDLE;
    private boolean formed;
    private int batchAmount;
    private int blowTicks;
    private int overblowTicks;
    private float temperature = 25f;
    private float carbon;
    private float carbonAtStart;
    private float silicon;
    private float siliconAtStart;
    private float manganese;
    private float manganeseAtStart;
    private float phosphorus;
    private float phosphorusAtStart;
    private float sulfur;
    private float sulfurAtStart;
    private boolean hasComposition;
    private int airTicks;
    private int frozenTicks;
    private float outputTemperature;
    private BessemerConverterStatus status = BessemerConverterStatus.IDLE;

    private final Deque<TrailPoint> trail = new ArrayDeque<>();
    private long lastTrailGameTime = Long.MIN_VALUE;
    private int[] clientTrail = new int[0];
    private int clientTrailVersion;

    private int cachedAirTier;
    private float cachedAirTemperature;
    private int airCheckCooldown;
    private int structureCheckCooldown;
    private int transferCooldown;
    private boolean lastLit;

    // Client-visible animation state. The server sets the phase and its start
    // time; clients extrapolate the tilt with partialTicks instead of receiving
    // a packet every tick.
    private long visualPhaseStart;
    private int pendingRegrowthBatches;
    private FluidStack regrowthPourVisual = FluidStack.EMPTY;
    private boolean visualFrozen;
    private FluidStack visualFluid = FluidStack.EMPTY;
    private int visualAmount;

    // P5 alloying. The ingots stay in their slots until the stir finishes, so
    // breaking the structure or freezing mid-stir never destroys them.
    private boolean alloyed;
    private boolean masterAlloyed;
    private boolean masterAlloying;
    private int alloyTicks;
    private int alloyPrimaryCount;
    private int alloySecondaryCount;
    private int alloyTertiaryCount;
    private int alloyAddedMb;

    public BessemerConverterBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.BESSEMER_CONVERTER.get(), pos, state);
    }

    // ---------------------------------------------------------------------
    // Tick
    // ---------------------------------------------------------------------

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        releaseLegacyMasterOutput();
        if (structureCheckCooldown-- <= 0)
        {
            refreshStructure();
        }

        if (airCheckCooldown-- <= 0)
        {
            airCheckCooldown = AIR_CHECK_INTERVAL;
            refreshAir();
        }

        updateTemperature();
        checkFreeze();
        if (frozenTicks > 0)
        {
            frozenTicks--;
        }

        if (transferCooldown-- <= 0)
        {
            transferCooldown = FLUID_TRANSFER_INTERVAL;
            // While pouring, tickPour controls the output rate.
            if (operation == Operation.IDLE && !hasComposition)
            {
                pullInput();
            }
            if (!isTapping())
            {
                pushOutput();
            }
        }

        if (formed)
        {
            ensureComposition();
        }

        switch (operation)
        {
            case IDLE -> {}
            case BLOWING -> tickBlow();
            case ALLOYING -> tickAlloying();
            case TILTING, POURING, RETURNING -> tickPour();
        }

        tickTrail();
        updateLit();
        status = computeStatus();

        if (isTapping() && level.getGameTime() % 5 == 0)
        {
            syncVisual();
        }

        if (level.getGameTime() % 20 == 0)
        {
            setChanged();
        }
    }

    // Check on the normal timer and immediately before committing materials.
    private void refreshStructure()
    {
        structureCheckCooldown = STRUCTURE_CHECK_INTERVAL;
        final boolean valid = BessemerConverterStructure.isValid(level, worldPosition, facing());
        if (valid == formed) return;

        formed = valid;
        if (!formed)
        {
            if (isAlloying()) cancelAlloying();
            resetOperation();
        }
        BessemerConverterStructure.setFormed(level, worldPosition, facing(), formed);
        setChanged();
        syncVisual();
    }

    private void beginPour(int regrowthBatches)
    {
        pendingRegrowthBatches = regrowthBatches;
        operation = Operation.TILTING;
        visualPhaseStart = level.getGameTime();
        setChanged();
        syncVisual();
    }

    private void tickPour()
    {
        final long elapsed = level.getGameTime() - visualPhaseStart;
        if (operation == Operation.TILTING && elapsed >= TAP_TRANSFER_TICK)
        {
            refreshStructure();
            if (!formed) return;
            // Advance first so a failed transfer cannot retry or change routes.
            operation = Operation.POURING;
            if (pendingRegrowthBatches > 0) finishRegrowthPour();
            else performTap();
        }
        if (operation == Operation.POURING)
        {
            if (pendingRegrowthBatches == 0) pushOutputGradually(false, elapsed);
            if (elapsed >= TAP_OUT_TICKS)
            {
                operation = Operation.RETURNING;
                visualPhaseStart = level.getGameTime();
                syncVisual();
            }
        }
        else if (operation == Operation.RETURNING)
        {
            if (pendingRegrowthBatches == 0) pushOutputGradually(true, elapsed);
            if (elapsed >= TAP_RETURN_TICKS)
            {
                resetOperation();
                syncVisual();
            }
        }
    }

    private void resetOperation()
    {
        operation = Operation.IDLE;
        visualPhaseStart = 0L;
        pendingRegrowthBatches = 0;
        regrowthPourVisual = FluidStack.EMPTY;
    }

    private void refreshAir()
    {
        int bestTier = HotAirSource.AIR_TIER_NONE;
        float bestTemperature = 0f;

        for (BlockPos pos : nearbyPositions())
        {
            if (level.getBlockEntity(pos) instanceof HotAirSource source)
            {
                bestTier = Math.max(bestTier, source.getAirTier());
                bestTemperature = Math.max(bestTemperature, source.getAirTemperature());
            }
        }

        cachedAirTier = bestTier;
        cachedAirTemperature = bestTemperature;
    }

    private boolean hasAirSupply()
    {
        return cachedAirTier >= HotAirSource.AIR_TIER_HOT || airTicks > 0;
    }

    private void updateTemperature()
    {
        final double heatRate = Config.BESSEMER_CONVERTER_HEAT_RATE.get();
        final double coolRate = Config.BESSEMER_CONVERTER_COOL_RATE.get()
            * currentLining().coolingMultiplier();
        final float working = Config.BESSEMER_CONVERTER_WORKING_TEMPERATURE.get().floatValue();

        if (isBlowing() && formed && hasAirSupply())
        {
            final float rate = (float) heatRate * (cachedAirTier >= HotAirSource.AIR_TIER_HIGH ? 1.5f : 1.0f);
            temperature = Math.min(working, temperature + rate);
        }
        else
        {
            final float target = Math.max(25f, cachedAirTemperature);
            if (temperature < target)
            {
                temperature = Math.min(target, temperature + (float) heatRate);
            }
            else if (temperature > target)
            {
                temperature = Math.max(target, temperature - (float) coolRate);
            }
        }

        temperature = Mth.clamp(temperature, 0f, working + 50f);
    }

    private void checkFreeze()
    {
        if (temperature >= Config.BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE.get())
        {
            return;
        }
        if (inputTank.getFluidAmount() <= 0 && !hasComposition)
        {
            return;
        }
        freezeBatch();
    }

    /**
     * A batch that cools below the solidification temperature solidifies.
     * Instead of destroying the metal completely, 80% is turned into a 5-piece
     * frozen slag batch that can be immediately recycled in a smelting furnace.
     */
    private void freezeBatch()
    {
        // Alloy metal that has already melted into the bath is part of the
        // frozen charge. Ingots still waiting in the slots during an unfinished
        // stir are not consumed, so they are not counted here.
        final int amount = inputTank.getFluidAmount() + (alloyed ? alloyAddedMb : 0);
        if (amount > 0)
        {
            // The recycling recipe needs five identical pieces. Discard the
            // remainder instead of rounding a trace charge up to five mB.
            final int perSlag = Math.round(amount * 0.80f) / 5;
            addSlag(perSlag, "converter_frozen", 5);
            inputTank.setFluid(FluidStack.EMPTY);
        }

        clearBatchState();
        resetOperation();
        frozenTicks = 200;
        updateLit();
        setChanged();
        syncVisual();

        final AABB area = new AABB(worldPosition).inflate(8.0);
        for (Player player : level.getEntitiesOfClass(Player.class, area))
        {
            player.displayClientMessage(
                Component.translatable("message.vaporeora.bessemer_converter.frozen"), false);
        }
    }

    private void clearBatchState()
    {
        batchAmount = 0;
        blowTicks = 0;
        overblowTicks = 0;
        hasComposition = false;
        carbon = 0f;
        carbonAtStart = 0f;
        silicon = 0f;
        siliconAtStart = 0f;
        manganese = 0f;
        manganeseAtStart = 0f;
        phosphorus = 0f;
        phosphorusAtStart = 0f;
        sulfur = 0f;
        sulfurAtStart = 0f;
        alloyed = false;
        masterAlloyed = false;
        masterAlloying = false;
        alloyTicks = 0;
        alloyPrimaryCount = 0;
        alloySecondaryCount = 0;
        alloyTertiaryCount = 0;
        alloyAddedMb = 0;
        clearTrail();
    }

    private void pullInput()
    {
        // Do not pull cold metal into a cold converter; it would freeze
        // immediately. Preheat with the hot blast stove first.
        if (temperature < Config.BESSEMER_CONVERTER_MIN_START_TEMPERATURE.get())
        {
            return;
        }

        final int capacity = inputTank.getCapacity();
        if (inputTank.getFluidAmount() >= capacity)
        {
            return;
        }

        final IFluidHandler handler = portHandler(inputPos());
        if (handler == null)
        {
            return;
        }

        int remaining = capacity - inputTank.getFluidAmount();
        final List<Fluid> candidates = inputTank.isEmpty()
            ? List.of(pigIronFluid(), castIronFluid(), steelFluid())
            : List.of(inputTank.getFluid().getFluid());

        for (Fluid candidate : candidates)
        {
            remaining = pullFromHandler(handler, candidate, remaining);
            if (remaining <= 0 || !inputTank.isEmpty())
            {
                break;
            }
        }
    }

    private int pullFromHandler(IFluidHandler handler, Fluid fluid, int remaining)
    {
        final FluidStack request = new FluidStack(fluid, remaining);
        final FluidStack available = handler.drain(request, IFluidHandler.FluidAction.SIMULATE);
        if (available.isEmpty())
        {
            return remaining;
        }

        final int accepted = inputTank.fill(available, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0)
        {
            return remaining;
        }

        final FluidStack drained = handler.drain(new FluidStack(fluid, accepted),
            IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty())
        {
            return remaining;
        }

        inputTank.fill(drained, IFluidHandler.FluidAction.EXECUTE);
        setChanged();
        return remaining - drained.getAmount();
    }

    private void pushOutput()
    {
        pushOutput(Integer.MAX_VALUE);
    }

    private void pushOutput(int maxDrain)
    {
        if (outputTank.isEmpty() || maxDrain <= 0)
        {
            return;
        }

        final BlockPos outputTarget = portTarget(outputPos());
        final IFluidHandler handler = fluidHandlerAt(outputTarget);
        if (handler == null)
        {
            return;
        }

        final int request = Math.min(maxDrain, outputTank.getFluidAmount());
        if (request <= 0)
        {
            return;
        }
        final FluidStack output = new FluidStack(outputTank.getFluid().getFluid(), request);
        // Never mix the tapped metal into a container that already holds a
        // different fluid; that is exactly how TFC produces unknown alloys.
        if (!canAcceptWithoutMixing(handler, output))
        {
            return;
        }

        final int accepted = handler.fill(output, IFluidHandler.FluidAction.SIMULATE);
        if (accepted <= 0)
        {
            return;
        }

        final int filled = handler.fill(new FluidStack(output.getFluid(), accepted),
            IFluidHandler.FluidAction.EXECUTE);
        if (filled > 0)
        {
            outputTank.drain(filled, IFluidHandler.FluidAction.EXECUTE);
            // Like a mold receiving molten metal, the output crucible heats to
            // the tapped fluid temperature (TFC only raises, never lowers).
            if (level.getBlockEntity(outputTarget) instanceof CrucibleBlockEntity)
            {
                HeatCapability.provideHeatTo(level, outputTarget, Direction.UP, outputTemperature);
            }
            setChanged();
        }
    }

    /**
     * Spreads the output tank over the remaining tilt time instead of dumping
     * it in one go. The tank visibly drains while the vessel is pouring.
     */
    private void pushOutputGradually(boolean returning, long elapsed)
    {
        if (outputTank.isEmpty())
        {
            return;
        }
        final int remaining = returning
            ? (int) Math.max(1L, TAP_RETURN_TICKS - elapsed)
            : (int) Math.max(1L, TAP_OUT_TICKS - elapsed + TAP_RETURN_TICKS);
        final int amount = outputTank.getFluidAmount();
        pushOutput(Math.max(1, (amount + remaining - 1) / remaining));
    }

    private BlockPos inputPos()
    {
        final Direction facing = facing();
        final Direction left = facing.getClockWise();
        final Direction back = facing.getOpposite();
        return worldPosition.offset(
            left.getStepX() * 2 + back.getStepX(),
            0,
            left.getStepZ() * 2 + back.getStepZ());
    }

    private BlockPos outputPos()
    {
        final Direction facing = facing();
        final Direction right = facing.getCounterClockWise();
        final Direction back = facing.getOpposite();
        return worldPosition.offset(
            right.getStepX() * 2 + back.getStepX(),
            0,
            right.getStepZ() * 2 + back.getStepZ());
    }

    private BlockPos portTarget(BlockPos pos)
    {
        return fluidHandlerAt(pos) != null ? pos : pos.above();
    }

    private IFluidHandler portHandler(BlockPos pos)
    {
        return fluidHandlerAt(portTarget(pos));
    }

    private static boolean canAcceptWithoutMixing(IFluidHandler handler, FluidStack output)
    {
        for (int i = 0; i < handler.getTanks(); i++)
        {
            final FluidStack existing = handler.getFluidInTank(i);
            if (!existing.isEmpty() && !existing.getFluid().isSame(output.getFluid()))
            {
                return false;
            }
        }
        return true;
    }

    private IFluidHandler fluidHandlerAt(BlockPos pos)
    {
        if (level.getBlockEntity(pos) instanceof CrucibleBlockEntity crucible)
        {
            return crucible.getSidedFluidInventory(null);
        }
        return level.getCapability(Capabilities.FluidHandler.BLOCK, pos, null);
    }

    private void ensureComposition()
    {
        if (hasComposition || inputTank.getFluidAmount() < minBatchMb())
        {
            return;
        }

        final Fluid input = inputTank.getFluid().getFluid();
        final CarbonRange range = inputCarbonRange(input);
        carbon = randomBetween(range.min(), range.max());
        carbonAtStart = carbon;
        // Finished steel is already clean. Keep its residual Si/P/S far below
        // pig iron so direct alloying does not inherit an iron-grade
        // phosphorus penalty. Manganese is a normal steel alloying element and
        // keeps its ordinary range.
        final float impurityScale = input.isSame(steelFluid())
            ? Config.BESSEMER_CONVERTER_STEEL_INPUT_IMPURITY_SCALE.get().floatValue()
            : 1.0f;
        silicon = randomBetween(Config.BESSEMER_CONVERTER_SILICON_MIN.get(),
            Config.BESSEMER_CONVERTER_SILICON_MAX.get()) * impurityScale;
        siliconAtStart = silicon;
        manganese = randomBetween(Config.BESSEMER_CONVERTER_MANGANESE_MIN.get(),
            Config.BESSEMER_CONVERTER_MANGANESE_MAX.get());
        manganeseAtStart = manganese;
        phosphorus = randomBetween(Config.BESSEMER_CONVERTER_PHOSPHORUS_MIN.get(),
            Config.BESSEMER_CONVERTER_PHOSPHORUS_MAX.get()) * impurityScale;
        phosphorusAtStart = phosphorus;
        sulfur = randomBetween(Config.BESSEMER_CONVERTER_SULFUR_MIN.get(),
            Config.BESSEMER_CONVERTER_SULFUR_MAX.get()) * impurityScale;
        sulfurAtStart = sulfur;
        hasComposition = true;
        frozenTicks = 0;
        blowTicks = 0;
        overblowTicks = 0;
        clearTrail();
        recordTrailPoint(Math.round(carbon * 1000f), getTemperatureInt());
        setChanged();
    }

    /**
     * The starting carbon depends on what was poured in. Cast iron costs
     * almost nothing to get in TFC, so it starts high and needs a long blow.
     * Pig iron needs a blast furnace, so it starts lower and blows faster.
     * Finished steel is already inside the steel band and can go straight to
     * alloying without a blow.
     */
    private CarbonRange inputCarbonRange(Fluid input)
    {
        if (input.isSame(steelFluid()))
        {
            return new CarbonRange(
                Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get(),
                Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get());
        }
        if (input.isSame(castIronFluid()))
        {
            return new CarbonRange(
                Config.BESSEMER_CONVERTER_CARBON_MIN.get(),
                Config.BESSEMER_CONVERTER_CARBON_MAX.get());
        }
        return new CarbonRange(
            Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MIN.get(),
            Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MAX.get());
    }

    private float randomBetween(double min, double max)
    {
        if (level == null || max <= min)
        {
            return (float) min;
        }
        return (float) (min + level.random.nextDouble() * (max - min));
    }

    private void tickBlow()
    {
        if (!formed || currentLining() == ConverterLiningTier.NONE
            || batchAmount <= 0 || inputTank.getFluidAmount() < batchAmount)
        {
            stopBlow();
            return;
        }

        if (!hasAirSupply()
            || temperature < Config.BESSEMER_CONVERTER_MIN_START_TEMPERATURE.get())
        {
            return;
        }

        if (cachedAirTier < HotAirSource.AIR_TIER_HOT)
        {
            airTicks = Math.max(0, airTicks - 1);
        }

        final float air = cachedAirTier >= HotAirSource.AIR_TIER_HIGH ? 1.0f : 0.65f;
        final double burnRate = Config.BESSEMER_CONVERTER_CARBON_BURN_RATE.get();
        final double heatRate = Config.BESSEMER_CONVERTER_HEAT_RATE.get();
        final float working = Config.BESSEMER_CONVERTER_WORKING_TEMPERATURE.get().floatValue();

        // Natural Bessemer silicon/manganese period: Si and Mn oxidize early,
        // supplying the main exothermic boost before rapid carbon boil takes over.
        if (silicon > 0.02f)
        {
            silicon = Math.max(0f, silicon - (silicon * 0.0040f + 0.0005f));
        }
        if (manganese > 0.02f)
        {
            manganese = Math.max(0f, manganese - (manganese * 0.0028f + 0.0002f));
        }

        // Optional ferrosilicon boost if silicon burned down while bath is still cool.
        final ItemStack siStack = inventory.getStackInSlot(SLOT_SILICON);
        if (ConverterAdditives.isFerrosilicon(siStack)
            && silicon < 0.45f
            && temperature < working - 40f)
        {
            inventory.extractItem(SLOT_SILICON, 1, false);
            silicon = Math.min(2.5f, silicon + 0.65f);
            temperature = Math.min(working, temperature + 45f);
        }

        // Optional ferromanganese deoxidation in the low-carbon period.
        final ItemStack mnStack = inventory.getStackInSlot(SLOT_MANGANESE);
        if (ConverterAdditives.isFerromanganese(mnStack)
            && carbon <= 0.65f
            && manganese < 0.30f)
        {
            inventory.extractItem(SLOT_MANGANESE, 1, false);
            manganese = Math.min(1.5f, manganese + 0.40f);
            sulfur = Math.max(0f, sulfur - 0.025f);
        }

        // Carbon slows slightly while high silicon is still protecting it, then
        // catches up so overall 5-minute full-blow pacing stays unchanged.
        final float siliconShield = silicon > 0.50f ? 0.55f : 1.08f;
        carbon = Math.max(0f, carbon - (float) (burnRate * siliconShield * (carbon + 0.05f)));

        final float exothermic = 0.55f + silicon * 0.35f + manganese * 0.15f;
        temperature = Math.min(working,
            temperature + (float) heatRate * air * exothermic);

        tickAdditiveRefining();
        blowTicks++;

        if (carbon < 0.02f)
        {
            overblowTicks++;
        }
        if (carbon < 0.005f)
        {
            carbon = 0f;
        }
    }

    private void tickAdditiveRefining()
    {
        final DephosphorizerTier creative = creativeAdditive();
        if (creative != DephosphorizerTier.NONE)
        {
            if (temperature >= creative.minTemperature() && carbon <= creative.maxCarbon())
            {
                final float floorFactor = 1f - creative.maxRemoval();
                final float rate = creative.removalPerTick();
                phosphorus = Math.max(phosphorusAtStart * floorFactor,
                    phosphorus - rate * (phosphorus + 0.01f));
                sulfur = Math.max(sulfurAtStart * floorFactor,
                    sulfur - rate * (sulfur + 0.01f));
                silicon = Math.max(siliconAtStart * floorFactor,
                    silicon - rate * (silicon + 0.01f));
                manganese = Math.max(manganeseAtStart * floorFactor,
                    manganese - rate * (manganese + 0.01f));
            }
            return;
        }

        final ConverterLiningTier lining = currentLining();

        // Phosphorus refining (slot 0).
        final DephosphorizerTier pTier = DephosphorizerTier.fromStack(inventory.getStackInSlot(SLOT_PHOSPHORUS));
        if (pTier != DephosphorizerTier.NONE
            && (!pTier.requiresBasicLining() || lining.isBasic())
            && temperature >= pTier.minTemperature()
            && carbon <= pTier.maxCarbon())
        {
            final float floorFactor = 1f - pTier.maxRemoval();
            final float rate = pTier.removalPerTick() * lining.refiningSpeedMultiplier();
            phosphorus = Math.max(phosphorusAtStart * floorFactor,
                phosphorus - rate * (phosphorus + 0.01f));
        }

        // Sulfur refining (slot 1).
        final ConverterAdditives.DesulfurizerProfile sProfile =
            ConverterAdditives.desulfurizerFor(inventory.getStackInSlot(SLOT_SULFUR));
        if (sProfile != null && temperature >= sProfile.minTemperature())
        {
            final float floorFactor = 1f - sProfile.maxRemoval();
            final float basicBoost = lining.isBasic() ? 1.25f : 1.0f;
            final float rate = sProfile.ratePerTick() * lining.refiningSpeedMultiplier() * basicBoost;
            sulfur = Math.max(sulfurAtStart * floorFactor,
                sulfur - rate * (sulfur + 0.01f));
        }
    }

    private void tickTrail()
    {
        if (level == null)
        {
            return;
        }
        if (!hasComposition)
        {
            if (!trail.isEmpty())
            {
                clearTrail();
                setChanged();
            }
            return;
        }

        final long gameTime = level.getGameTime();
        if (gameTime == lastTrailGameTime || gameTime % TRAIL_INTERVAL != 0)
        {
            return;
        }
        lastTrailGameTime = gameTime;

        final int cMilli = Math.round(carbon * 1000f);
        final int temp = getTemperatureInt();
        final TrailPoint last = trail.peekLast();
        if (last != null && last.carbonMilli() == cMilli && last.temperature() == temp)
        {
            return;
        }

        recordTrailPoint(cMilli, temp);
        setChanged();
    }

    private void recordTrailPoint(int carbonMilli, int temp)
    {
        trail.addLast(new TrailPoint(carbonMilli, temp));
        while (trail.size() > TRAIL_MAX_POINTS)
        {
            trail.removeFirst();
        }
    }

    private void clearTrail()
    {
        trail.clear();
        lastTrailGameTime = Long.MIN_VALUE;
    }

    // ---------------------------------------------------------------------
    // Player actions
    // ---------------------------------------------------------------------

    public boolean startBlow()
    {
        if (level == null || level.isClientSide || operation != Operation.IDLE)
        {
            return false;
        }
        refreshAir();
        if (!formed
            || alloyed
            || currentLining() == ConverterLiningTier.NONE
            || inputTank.getFluidAmount() < minBatchMb()
            || !outputTank.isEmpty()
            || !hasAirSupply()
            || temperature < Config.BESSEMER_CONVERTER_MIN_START_TEMPERATURE.get())
        {
            return false;
        }

        ensureComposition();
        batchAmount = inputTank.getFluidAmount();
        operation = Operation.BLOWING;
        blowTicks = 0;
        overblowTicks = 0;
        setChanged();
        syncVisual();
        return true;
    }

    public void stopBlow()
    {
        if (isBlowing())
        {
            operation = Operation.IDLE;
            setChanged();
            syncVisual();
        }
    }

    /**
     * Optional post-blow recarburization: consumes 1 item from the carburizer
     * slot to step carbon back up into the steel band after low-carbon
     * dephosphorization.
     */
    public boolean recarburize()
    {
        // Before alloying, cap recarburization at the steel band maximum so the
        // alloy button never greys out. After alloying, cap it at the
        // high-carbon band maximum so an extra click cannot push the batch
        // above the band (blowing is disabled once alloyed).
        final float carbonCap = isRegrowthSelected() ? FragmentRegrowth.MAX_CARBON : alloyed
            ? Config.BESSEMER_CONVERTER_ALLOY_CARBON_MAX.get().floatValue()
            : Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get().floatValue();
        if (level == null || !formed || operation != Operation.IDLE || !hasComposition
            || temperature < Config.BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE.get()
            || carbon >= carbonCap)
        {
            return false;
        }

        final ItemStack stack = inventory.getStackInSlot(SLOT_CARBURIZER);
        if (!ConverterAdditives.isCarburizer(stack))
        {
            return false;
        }

        final float gain = ConverterAdditives.carbonGainFor(stack);
        if (gain <= 0f)
        {
            return false;
        }

        inventory.extractItem(SLOT_CARBURIZER, 1, false);
        carbon = Math.min(carbonCap, carbon + gain);
        temperature = Math.max(25f, temperature - 12f);
        overblowTicks = 0;
        recordTrailPoint(Math.round(carbon * 1000f), getTemperatureInt());
        setChanged();
        return true;
    }

    public void intakeAir(int amount)
    {
        if (amount <= 0)
        {
            return;
        }
        airTicks = Math.min(Config.BESSEMER_CONVERTER_MAX_AIR_TICKS.get(), airTicks + amount);
        setChanged();
    }

    public boolean tap()
    {
        if (level == null || level.isClientSide || operation != Operation.IDLE || !hasTappableCharge())
        {
            return false;
        }

        beginPour(0);
        return true;
    }

    private boolean hasTappableCharge()
    {
        return formed && hasComposition && currentLining() != ConverterLiningTier.NONE
            && inputTank.getFluidAmount() >= minBatchMb() && outputTank.isEmpty();
    }

    private void performTap()
    {
        if (!hasTappableCharge())
        {
            return;
        }

        // Drain the whole input tank instead of a stale batchAmount. Old
        // leftovers (or fluid that arrived after the blow) are then accounted
        // for in this tap instead of silently inflating the next one. Alloy
        // metal is tracked separately because it never enters the single-fluid
        // input tank; it is still part of the tapped bath.
        final int batch = inputTank.getFluidAmount();
        final int bath = batch + (alloyed ? alloyAddedMb : 0);
        final Fluid fluid = masterAlloyed ? ModFluids.MASTER_ALLOY_SOURCE.get() : alloyed
            ? (isHighCarbonBand() ? alloyMode.highCarbonFluid() : alloyMode.weakFluid())
            : outputFluidForCarbon(carbon);
        final float tapYield = masterAlloyed ? 1f : alloyed ? computeAlloyYield() : computeYield(carbon, overblowTicks);
        final int outputMb = Math.min(outputTank.getCapacity(), Math.round(bath * tapYield));

        if (outputMb <= 0)
        {
            return;
        }

        final FluidStack output = new FluidStack(fluid, outputMb);
        if (outputTank.fill(output, IFluidHandler.FluidAction.SIMULATE) < outputMb)
        {
            return;
        }
        outputTemperature = temperature;
        outputTank.fill(output, IFluidHandler.FluidAction.EXECUTE);

        inputTank.drain(batch, IFluidHandler.FluidAction.EXECUTE);
        final int fluxConsumed = consumeRefiningAdditives();
        consumeLiningUse();
        addSlag(Math.max(0, bath - outputMb) + fluxConsumed * 20);

        clearBatchState();
        temperature = Math.max(25f, temperature - 30f);
        setChanged();
        syncVisual();
    }

    // ---------------------------------------------------------------------
    // P5 alloying
    // ---------------------------------------------------------------------

    public boolean startAlloying()
    {
        if (level == null || level.isClientSide) return false;
        if (isRegrowthSelected()) return regrowFragments();
        if (alloyStatus() != ConverterAlloyStatus.READY)
        {
            return false;
        }
        alloyPrimaryCount = inventory.getStackInSlot(SLOT_ALLOY_PRIMARY).getCount();
        alloySecondaryCount = inventory.getStackInSlot(SLOT_ALLOY_SECONDARY).getCount();
        masterAlloying = isMasterModeSelected();
        alloyTertiaryCount = masterAlloying || alloyMode.hasTertiary()
            ? inventory.getStackInSlot(SLOT_ALLOY_TERTIARY).getCount() : 0;
        alloyAddedMb = ConverterAlloys.amountMb(
            alloyPrimaryCount, alloySecondaryCount, alloyTertiaryCount);
        operation = Operation.ALLOYING;
        alloyTicks = 0;
        setChanged();
        syncVisual();
        return true;
    }

    private void tickAlloying()
    {
        if (!formed || currentLining() == ConverterLiningTier.NONE
            || !hasComposition || inputTank.getFluidAmount() < minBatchMb())
        {
            cancelAlloying();
            return;
        }
        if (!hasAirSupply())
        {
            // Like a blow without air, the stir simply pauses and the bath keeps
            // cooling; it may still freeze if the player waits too long.
            return;
        }
        if (cachedAirTier < HotAirSource.AIR_TIER_HOT)
        {
            airTicks = Math.max(0, airTicks - 1);
        }
        alloyTicks++;
        if (alloyTicks >= Math.max(1, Config.BESSEMER_CONVERTER_ALLOY_TICKS.get()))
        {
            refreshStructure();
            if (formed) finishAlloying();
        }
    }

    private void finishAlloying()
    {
        final int batch = inputTank.getFluidAmount();
        final int total = batch + alloyAddedMb;
        if (batch <= 0 || total <= 0)
        {
            cancelAlloying();
            return;
        }

        final ItemStack primary = inventory.getStackInSlot(SLOT_ALLOY_PRIMARY);
        final ItemStack secondary = inventory.getStackInSlot(SLOT_ALLOY_SECONDARY);
        final ItemStack tertiary = inventory.getStackInSlot(SLOT_ALLOY_TERTIARY);
        if (masterAlloying ? !matchesMasterBatch(masterAlloyPlan()) : (!alloyMode.isPrimaryIngot(primary) || primary.getCount() < alloyPrimaryCount
            || !alloyMode.isSecondaryIngot(secondary) || secondary.getCount() < alloySecondaryCount
            || (alloyMode.hasTertiary()
                && (!alloyMode.isTertiaryIngot(tertiary) || tertiary.getCount() < alloyTertiaryCount))))
        {
            cancelAlloying();
            return;
        }

        inventory.extractItem(SLOT_ALLOY_PRIMARY, alloyPrimaryCount, false);
        inventory.extractItem(SLOT_ALLOY_SECONDARY, alloySecondaryCount, false);
        if (masterAlloying || alloyMode.hasTertiary())
        {
            inventory.extractItem(SLOT_ALLOY_TERTIARY, alloyTertiaryCount, false);
        }

        // The alloy metals are carbon-free, so every composition percentage is
        // diluted by the larger bath. The player then recarburizes to the high
        // carbon band before tapping.
        final float factor = batch / (float) total;
        carbon *= factor;
        silicon *= factor;
        manganese *= factor;
        phosphorus *= factor;
        sulfur *= factor;
        final int alloyIngots = alloyPrimaryCount + alloySecondaryCount + alloyTertiaryCount;
        final float ingotChill = Math.min(
            Config.BESSEMER_CONVERTER_ALLOY_MAX_CHILL.get().floatValue(),
            Config.BESSEMER_CONVERTER_ALLOY_CHILL_PER_INGOT.get().floatValue() * alloyIngots);
        temperature = Math.max(25f, temperature - ingotChill);

        operation = Operation.IDLE;
        alloyed = true;
        masterAlloyed = masterAlloying;
        masterAlloying = false;
        alloyTicks = 0;
        recordTrailPoint(Math.round(carbon * 1000f), getTemperatureInt());
        setChanged();
        syncVisual();
    }

    private void cancelAlloying()
    {
        masterAlloying = false;
        operation = Operation.IDLE;
        alloyTicks = 0;
        alloyPrimaryCount = 0;
        alloySecondaryCount = 0;
        alloyTertiaryCount = 0;
        alloyAddedMb = 0;
        setChanged();
        syncVisual();
    }

    public ConverterAlloyStatus alloyStatus()
    {
        if (!formed)
        {
            return ConverterAlloyStatus.NO_STRUCTURE;
        }
        if (operation != Operation.IDLE)
        {
            return ConverterAlloyStatus.BUSY;
        }
        if (alloyed)
        {
            return ConverterAlloyStatus.ALREADY_ALLOYED;
        }
        if (!hasComposition || inputTank.getFluidAmount() < minBatchMb())
        {
            return ConverterAlloyStatus.NO_BATCH;
        }
        if (currentLining() == ConverterLiningTier.NONE)
        {
            return ConverterAlloyStatus.NO_LINING;
        }
        if (!outputTank.isEmpty())
        {
            return ConverterAlloyStatus.OUTPUT_FULL;
        }
        // Alloying needs finished steel, not merely "below the cast iron
        // boundary". Use the same green steel band the player aims for during
        // the blow; otherwise a 1.9% high-carbon bath could alloy and the
        // subsequent dilution would skip the intended recarburization step.
        boolean masterMode = isMasterModeSelected();
        if (masterMode && !inputTank.getFluid().getFluid().isSame(pigIronFluid())) return ConverterAlloyStatus.RATIO;
        if (carbon > (masterMode ? Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MAX.get() : Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get()))
        {
            return ConverterAlloyStatus.CARBON_TOO_HIGH;
        }
        if (carbon < (masterMode ? Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MIN.get() : Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get()))
        {
            return ConverterAlloyStatus.CARBON_TOO_LOW;
        }
        if (temperature < Config.BESSEMER_CONVERTER_ALLOY_MIN_TEMPERATURE.get())
        {
            return ConverterAlloyStatus.TOO_COLD;
        }
        if (!hasAirSupply())
        {
            return ConverterAlloyStatus.NO_AIR;
        }

        if (masterMode)
        {
            return matchesMasterBatch(masterAlloyPlan()) ? ConverterAlloyStatus.READY : ConverterAlloyStatus.RATIO;
        }
        final ConverterAlloys.Ratios ratios = currentAlloyRatios();
        final boolean ratioOk;
        if (alloyMode.isAdvanced())
        {
            ratioOk = ratios.matchesAdvanced(
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_STEEL_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_STEEL_MAX.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_PRIMARY_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_PRIMARY_MAX.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_SECONDARY_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_SECONDARY_MAX.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_TERTIARY_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_ADVANCED_TERTIARY_MAX.get());
        }
        else
        {
            ratioOk = ratios.matchesSimple(
                Config.BESSEMER_CONVERTER_ALLOY_NICKEL_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_NICKEL_MAX.get(),
                Config.BESSEMER_CONVERTER_ALLOY_BRONZE_MIN.get(),
                Config.BESSEMER_CONVERTER_ALLOY_BRONZE_MAX.get());
        }
        if (!ratioOk)
        {
            return ConverterAlloyStatus.RATIO;
        }
        if (Math.round(ratios.totalMb() * Config.BESSEMER_CONVERTER_ALLOY_YIELD_MAX.get())
            > outputTank.getCapacity())
        {
            return ConverterAlloyStatus.OUTPUT_CAPACITY;
        }
        return ConverterAlloyStatus.READY;
    }

    boolean hasMasterBlueprint()
    {
        return inventory.getStackInSlot(SLOT_BLUEPRINT).is(ModItems.MASTER_ALLOY_BLUEPRINT.get());
    }

    boolean isMasterModeSelected()
    {
        return masterModeSelected && hasMasterBlueprint();
    }

    boolean isRegrowthSelected()
    {
        return regrowthSelected && hasMasterBlueprint();
    }

    int regrowthBatches()
    {
        if (!isRegrowthSelected()) return 0;
        if (pendingRegrowthBatches > 0) return pendingRegrowthBatches;
        CrucibleBlockEntity crucible = regrowthCrucible();
        if (crucible == null) return 0;
        for (int batches = availableRegrowthBatches(); batches > 0; batches--)
        {
            if (transferRegrowth(crucible, batches, true)) return batches;
        }
        return 0;
    }

    private int availableRegrowthBatches()
    {
        ItemStack seed = inventory.getStackInSlot(SLOT_ALLOY_PRIMARY);
        if (!seed.is(ModItems.WOOTZ_FRAGMENT.get())) return 0;
        return FragmentRegrowth.batches(inputTank.getFluidAmount(), seed.getCount(), seed.getMaxStackSize());
    }

    FragmentRegrowth.Status regrowthStatus()
    {
        if (!isRegrowthSelected() || !formed || operation != Operation.IDLE || alloyed)
            return FragmentRegrowth.Status.BUSY;
        if (currentLining() == ConverterLiningTier.NONE) return FragmentRegrowth.Status.LINING;
        Fluid fluid = inputTank.getFluid().getFluid();
        if (!hasComposition || inputTank.getFluidAmount() < FragmentRegrowth.IRON_PER_BATCH
            || (!fluid.isSame(pigIronFluid()) && !fluid.isSame(castIronFluid()))) return FragmentRegrowth.Status.IRON;
        if (availableRegrowthBatches() == 0) return FragmentRegrowth.Status.SEED;
        if (regrowthCrucible() == null) return FragmentRegrowth.Status.CRUCIBLE;
        if (regrowthBatches() == 0) return FragmentRegrowth.Status.OUTPUT;
        if (carbon < FragmentRegrowth.MIN_CARBON || carbon > FragmentRegrowth.MAX_CARBON) return FragmentRegrowth.Status.CARBON;
        if (temperature < FragmentRegrowth.minimumTemperature(carbon)) return FragmentRegrowth.Status.COLD;
        if (temperature > FragmentRegrowth.maximumTemperature(carbon)) return FragmentRegrowth.Status.HOT;
        return FragmentRegrowth.Status.READY;
    }

    private boolean regrowFragments()
    {
        if (regrowthStatus() != FragmentRegrowth.Status.READY) return false;
        final int batches = regrowthBatches();
        if (batches <= 0) return false;
        beginPour(batches);
        return true;
    }

    private CrucibleBlockEntity regrowthCrucible()
    {
        if (level == null || !level.hasChunkAt(outputPos())) return null;
        return level.getBlockEntity(portTarget(outputPos())) instanceof CrucibleBlockEntity crucible ? crucible : null;
    }

    private boolean transferRegrowth(CrucibleBlockEntity crucible, int batches, boolean simulate)
    {
        ItemStack result = new ItemStack(ModItems.WOOTZ_FRAGMENT.get(), batches * FragmentRegrowth.OUTPUT_PER_BATCH);
        HeatCapability.setTemperature(result, temperature);
        ItemStack slag = SmelterSlagItem.create("iron", FragmentRegrowth.SLAG_METAL_MB_PER_BATCH, "converter", batches);
        return RegrowthCrucibleTransfer.move(crucible, simulate, result, slag, inventory.getStackInSlot(SLOT_SLAG));
    }

    private void finishRegrowthPour()
    {
        CrucibleBlockEntity crucible = regrowthCrucible();
        int batches = pendingRegrowthBatches;
        if (crucible == null || batches == 0 || batches > availableRegrowthBatches() || !formed || !isRegrowthSelected()
            || currentLining() == ConverterLiningTier.NONE || !transferRegrowth(crucible, batches, false)) return;
        ItemStack seeds = inventory.getStackInSlot(SLOT_ALLOY_PRIMARY);
        inventory.setStackInSlot(SLOT_ALLOY_PRIMARY, seeds.copyWithCount(seeds.getCount() - batches));
        regrowthPourVisual = new FluidStack(inputTank.getFluid().getFluid(), batches * FragmentRegrowth.IRON_PER_BATCH);
        inputTank.drain(batches * FragmentRegrowth.IRON_PER_BATCH, IFluidHandler.FluidAction.EXECUTE);
        inventory.setStackInSlot(SLOT_SLAG, ItemStack.EMPTY);
        consumeLiningUse();
        if (inputTank.getFluidAmount() < FragmentRegrowth.IRON_PER_BATCH) clearBatchState();
        else batchAmount = inputTank.getFluidAmount();
        setChanged();
        syncVisual();
    }

    MasterAlloyPlan masterAlloyPlan()
    {
        return hasMasterBlueprint() && level instanceof ServerLevel serverLevel ? MasterAlloyPlan.get(serverLevel) : null;
    }

    private boolean matchesMasterBatch(MasterAlloyPlan plan)
    {
        if (plan == null || inputTank.getFluidAmount() != plan.ironMb()
            || !inputTank.getFluid().getFluid().isSame(pigIronFluid())
            || carbon < Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MIN.get()
            || carbon > Config.BESSEMER_CONVERTER_PIG_IRON_CARBON_MAX.get()) return false;
        int total = plan.ironMb();
        for (int index = 0; index < 3; index++)
        {
            var stack = inventory.getStackInSlot(SLOT_ALLOY_PRIMARY + index);
            if (!stack.is(plan.item(index)) || stack.getCount() != plan.count(index)) return false;
            total += stack.getCount() * ConverterAlloys.MB_PER_INGOT;
        }
        return total <= 4000 && total <= outputTank.getCapacity();
    }

    private ConverterAlloys.Ratios currentAlloyRatios()
    {
        final int batch = inputTank.getFluidAmount();
        final int primary = (isAlloying() || alloyed)
            ? alloyPrimaryCount : inventory.getStackInSlot(SLOT_ALLOY_PRIMARY).getCount();
        final int secondary = (isAlloying() || alloyed)
            ? alloySecondaryCount : inventory.getStackInSlot(SLOT_ALLOY_SECONDARY).getCount();
        final int tertiary = (isAlloying() || alloyed)
            ? alloyTertiaryCount
            : (alloyMode.hasTertiary()
                ? inventory.getStackInSlot(SLOT_ALLOY_TERTIARY).getCount() : 0);
        return new ConverterAlloys.Ratios(
            batch,
            primary * ConverterAlloys.MB_PER_INGOT,
            secondary * ConverterAlloys.MB_PER_INGOT,
            tertiary * ConverterAlloys.MB_PER_INGOT);
    }

    public ConverterAlloyMode getAlloyMode()
    {
        return alloyMode;
    }

    public boolean canCycleAlloyMode()
    {
        return operation == Operation.IDLE && !alloyed && alloySlotsEmpty();
    }

    public boolean cycleAlloyMode()
    {
        if (!canCycleAlloyMode())
        {
            return false;
        }
        if (isMasterModeSelected())
        {
            masterModeSelected = false;
            regrowthSelected = true;
        }
        else if (!isRegrowthSelected() && alloyMode == ConverterAlloyMode.RED && hasMasterBlueprint())
        {
            masterModeSelected = true;
        }
        else
        {
            masterModeSelected = false;
            regrowthSelected = false;
            alloyMode = alloyMode.next();
        }
        setChanged();
        syncVisual();
        return true;
    }

    private boolean alloySlotsEmpty()
    {
        return inventory.getStackInSlot(SLOT_ALLOY_PRIMARY).isEmpty()
            && inventory.getStackInSlot(SLOT_ALLOY_SECONDARY).isEmpty()
            && inventory.getStackInSlot(SLOT_ALLOY_TERTIARY).isEmpty();
    }

    private float computeAlloyYield()
    {
        final float max = Config.BESSEMER_CONVERTER_ALLOY_YIELD_MAX.get().floatValue();
        final float min = Config.BESSEMER_CONVERTER_ALLOY_YIELD_MIN.get().floatValue();
        float yield = max;
        final int target = Math.max(1, blowTicksTarget());
        yield -= Math.min(0.03f, overblowTicks / (float) target * 0.03f);
        yield -= phosphorusPenalty(phosphorus) * 0.5f;
        yield -= sulfurPenalty(sulfur) * 0.5f;
        return Mth.clamp(yield, min, max);
    }

    private int consumeRefiningAdditives()
    {
        int fluxSlagUnits = 0;

        final ItemStack pStack = inventory.getStackInSlot(SLOT_PHOSPHORUS);
        final DephosphorizerTier pTier = DephosphorizerTier.fromStack(pStack);
        if (pTier != DephosphorizerTier.NONE && pTier.consumed()
            && (phosphorus < phosphorusAtStart - 0.001f || pStack.is(ModTags.Items.SMELTER_FLUX)))
        {
            final int amount = pStack.is(ModTags.Items.SMELTER_FLUX)
                ? Math.min(pStack.getCount(), Config.BESSEMER_CONVERTER_FLUX_PER_TAP.get())
                : 1;
            if (amount > 0)
            {
                inventory.extractItem(SLOT_PHOSPHORUS, amount, false);
                fluxSlagUnits += amount;
            }
        }

        final ItemStack sStack = inventory.getStackInSlot(SLOT_SULFUR);
        final ConverterAdditives.DesulfurizerProfile sProfile = ConverterAdditives.desulfurizerFor(sStack);
        if (sProfile != null && sProfile.consumed() && sulfur < sulfurAtStart - 0.001f)
        {
            inventory.extractItem(SLOT_SULFUR, 1, false);
            fluxSlagUnits += 1;
        }

        return fluxSlagUnits;
    }

    private void consumeLiningUse()
    {
        final ItemStack lining = inventory.getStackInSlot(SLOT_LINING);
        if (lining.isEmpty() || !lining.isDamageableItem())
        {
            return;
        }
        final int nextDamage = lining.getDamageValue() + 1;
        if (nextDamage >= lining.getMaxDamage())
        {
            inventory.setStackInSlot(SLOT_LINING, ItemStack.EMPTY);
            if (level != null)
            {
                final AABB area = new AABB(worldPosition).inflate(8.0);
                for (Player player : level.getEntitiesOfClass(Player.class, area))
                {
                    player.displayClientMessage(
                        Component.translatable("message.vaporeora.bessemer_converter.lining_worn"), false);
                }
            }
        }
        else
        {
            lining.setDamageValue(nextDamage);
        }
    }

    private DephosphorizerTier creativeAdditive()
    {
        for (int slot : ADDITIVE_SLOTS)
        {
            final DephosphorizerTier tier = DephosphorizerTier.fromStack(inventory.getStackInSlot(slot));
            if (tier == DephosphorizerTier.CREATIVE)
            {
                return tier;
            }
        }
        return DephosphorizerTier.NONE;
    }

    private ConverterLiningTier currentLining()
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_LINING);
        if (stack.isEmpty())
        {
            return ConverterLiningTier.NONE;
        }
        if (stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage())
        {
            return ConverterLiningTier.NONE;
        }
        return ConverterLiningTier.fromStack(stack);
    }

    private void addSlag(int metalMb)
    {
        addSlag(metalMb, "converter", 1);
    }

    private void addSlag(int metalMb, String source, int count)
    {
        if (metalMb <= 0 || count <= 0)
        {
            return;
        }

        final ItemStack slag = SmelterSlagItem.create("iron", metalMb, source, count);
        final ItemStack current = inventory.getStackInSlot(SLOT_SLAG);
        if (current.isEmpty())
        {
            inventory.setStackInSlot(SLOT_SLAG, slag);
        }
        else if (ItemStack.isSameItemSameComponents(current, slag)
            && current.getCount() + count <= current.getMaxStackSize())
        {
            current.grow(count);
        }
        else
        {
            Block.popResource(level, worldPosition, slag);
        }
    }

    // ---------------------------------------------------------------------
    // Derived values
    // ---------------------------------------------------------------------

    public static Fluid pigIronFluid()
    {
        return TFCFluids.METALS.get(Metal.PIG_IRON).getSource();
    }

    public static Fluid castIronFluid()
    {
        return TFCFluids.METALS.get(Metal.CAST_IRON).getSource();
    }

    public static boolean isInputFluid(Fluid fluid)
    {
        return fluid.isSame(pigIronFluid())
            || fluid.isSame(castIronFluid())
            || fluid.isSame(steelFluid());
    }

    public static Fluid steelFluid()
    {
        return TFCFluids.METALS.get(Metal.STEEL).getSource();
    }

    public static Fluid wroughtIronFluid()
    {
        return TFCFluids.METALS.get(Metal.WROUGHT_IRON).getSource();
    }

    public static Fluid weakSteelFluid()
    {
        return TFCFluids.METALS.get(Metal.WEAK_STEEL).getSource();
    }

    public static Fluid highCarbonBlackSteelFluid()
    {
        return TFCFluids.METALS.get(Metal.HIGH_CARBON_BLACK_STEEL).getSource();
    }

    public static boolean isOutputFluid(Fluid fluid)
    {
        if (fluid.isSame(castIronFluid())
            || fluid.isSame(steelFluid())
            || fluid.isSame(wroughtIronFluid()))
        {
            return true;
        }
        for (ConverterAlloyMode mode : ConverterAlloyMode.values())
        {
            if (fluid.isSame(mode.highCarbonFluid()) || fluid.isSame(mode.weakFluid()))
            {
                return true;
            }
        }
        return false;
    }

    private Fluid outputFluidForCarbon(float value)
    {
        if (value <= Config.BESSEMER_CONVERTER_WROUGHT_MAX_CARBON.get())
        {
            return wroughtIronFluid();
        }
        if (value <= Config.BESSEMER_CONVERTER_STEEL_MAX_CARBON.get())
        {
            return steelFluid();
        }
        return castIronFluid();
    }

    private float computeYield(float carbonValue, int overblow)
    {
        float yield;
        if (carbonValue <= Config.BESSEMER_CONVERTER_WROUGHT_MAX_CARBON.get())
        {
            yield = inBand(carbonValue,
                Config.BESSEMER_CONVERTER_WROUGHT_BAND_MIN.get(),
                Config.BESSEMER_CONVERTER_WROUGHT_BAND_MAX.get()) ? 0.98f : 0.90f;
        }
        else if (carbonValue <= Config.BESSEMER_CONVERTER_STEEL_MAX_CARBON.get())
        {
            yield = inBand(carbonValue,
                Config.BESSEMER_CONVERTER_STEEL_BAND_MIN.get(),
                Config.BESSEMER_CONVERTER_STEEL_BAND_MAX.get()) ? 0.98f : 0.90f;
        }
        else
        {
            yield = 0.90f;
        }

        final int target = Math.max(1, blowTicksTarget());
        yield -= Math.min(0.30f, overblow / (float) target * 0.30f);
        yield -= phosphorusPenalty(phosphorus);
        yield -= sulfurPenalty(sulfur);
        if (manganese >= 0.25f)
        {
            yield += 0.01f;
        }

        return Mth.clamp(yield, 0.50f, 0.99f);
    }

    private static float phosphorusPenalty(float phosphorus)
    {
        if (phosphorus <= 0.04f)
        {
            return 0f;
        }
        if (phosphorus <= 0.10f)
        {
            return 0.05f;
        }
        if (phosphorus <= 0.30f)
        {
            return 0.10f + (phosphorus - 0.10f) / 0.20f * 0.10f;
        }
        return 0.30f;
    }

    private static float sulfurPenalty(float sulfur)
    {
        if (sulfur <= 0.05f)
        {
            return 0f;
        }
        if (sulfur <= 0.10f)
        {
            return 0.02f;
        }
        return 0.05f;
    }

    private static boolean inBand(float value, double min, double max)
    {
        return value >= min && value <= max;
    }

    private BessemerConverterStatus computeStatus()
    {
        if (!formed)
        {
            return BessemerConverterStatus.NO_STRUCTURE;
        }
        if (frozenTicks > 0)
        {
            return BessemerConverterStatus.FROZEN;
        }
        if (isTapping())
        {
            return BessemerConverterStatus.TAPPING;
        }
        if (isAlloying())
        {
            return BessemerConverterStatus.ALLOYING;
        }
        if (!isBlowing() && currentLining() == ConverterLiningTier.NONE)
        {
            return BessemerConverterStatus.NO_LINING;
        }
        if (isBlowing())
        {
            if (!hasAirSupply())
            {
                return BessemerConverterStatus.NO_AIR;
            }
            if (temperature < Config.BESSEMER_CONVERTER_MIN_START_TEMPERATURE.get())
            {
                return BessemerConverterStatus.TOO_COLD;
            }
            return BessemerConverterStatus.BLOWING;
        }
        if (alloyed)
        {
            return outputTank.isEmpty()
                ? BessemerConverterStatus.ALLOYED
                : BessemerConverterStatus.OUTPUT_FULL;
        }
        if (temperature < Config.BESSEMER_CONVERTER_MIN_START_TEMPERATURE.get())
        {
            return BessemerConverterStatus.TOO_COLD;
        }
        if (inputTank.getFluidAmount() < minBatchMb())
        {
            return BessemerConverterStatus.NO_INPUT;
        }
        if (!outputTank.isEmpty())
        {
            return BessemerConverterStatus.OUTPUT_FULL;
        }
        if (!hasAirSupply())
        {
            return BessemerConverterStatus.NO_AIR;
        }
        return BessemerConverterStatus.READY;
    }

    private void updateLit()
    {
        final boolean lit = isBlowing() || isAlloying();
        if (lit == lastLit)
        {
            return;
        }
        lastLit = lit;
        final BlockState state = getBlockState();
        if (state.hasProperty(BessemerConverterBlock.LIT)
            && state.getValue(BessemerConverterBlock.LIT) != lit)
        {
            level.setBlock(worldPosition, state.setValue(BessemerConverterBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private Direction facing()
    {
        final BlockState state = getBlockState();
        return state.hasProperty(BessemerConverterBlock.FACING)
            ? state.getValue(BessemerConverterBlock.FACING)
            : Direction.NORTH;
    }

    private Set<BlockPos> nearbyPositions()
    {
        final Direction facing = facing();
        final Direction right = facing.getCounterClockWise();
        final Direction back = facing.getOpposite();
        final Set<BlockPos> positions = new HashSet<>();

        for (int y = 0; y <= 2; y++)
        {
            for (int x = -1; x <= 1; x++)
            {
                for (int b = 0; b <= 2; b++)
                {
                    final BlockPos pos = worldPosition.offset(
                        right.getStepX() * x + back.getStepX() * b,
                        y,
                        right.getStepZ() * x + back.getStepZ() * b
                    );
                    positions.add(pos);
                    for (Direction direction : Direction.values())
                    {
                        positions.add(pos.relative(direction));
                    }
                }
            }
        }
        return positions;
    }

    private int minBatchMb()
    {
        return minBatchMb(isRegrowthSelected());
    }

    static int minBatchMb(boolean regrowth)
    {
        return regrowth ? FragmentRegrowth.IRON_PER_BATCH : Config.BESSEMER_CONVERTER_BATCH_MB.get();
    }

    private int blowTicksTarget()
    {
        return Config.BESSEMER_CONVERTER_BLOW_TICKS.get();
    }

    // ---------------------------------------------------------------------
    // Accessors for the menu / GUI / network
    // ---------------------------------------------------------------------

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public IFluidHandler getFluidHandler()
    {
        return fluidHandler;
    }

    public FluidTank getInputTank()
    {
        return inputTank;
    }

    public FluidTank getOutputTank()
    {
        return outputTank;
    }

    public boolean isFormed()
    {
        return formed;
    }

    public boolean isBlowing()
    {
        return operation == Operation.BLOWING;
    }

    public int getVisualPhase()
    {
        return switch (operation)
        {
            case TILTING, POURING -> VISUAL_TAP_OUT;
            case RETURNING -> VISUAL_TAP_RETURN;
            default -> VISUAL_IDLE;
        };
    }

    public long getVisualPhaseStart()
    {
        return visualPhaseStart;
    }

    public boolean isTapping()
    {
        return getVisualPhase() != VISUAL_IDLE;
    }

    boolean canChangeLining()
    {
        return operation == Operation.IDLE;
    }

    public boolean getVisualFrozen()
    {
        return visualFrozen;
    }

    public FluidStack getVisualFluid()
    {
        return visualFluid;
    }

    public int getVisualAmount()
    {
        return visualAmount;
    }

    public float getTemperature()
    {
        return temperature;
    }

    public int getTemperatureInt()
    {
        return Math.round(temperature);
    }

    public float getCarbon()
    {
        return carbon;
    }

    public float getSilicon()
    {
        return silicon;
    }

    public float getManganese()
    {
        return manganese;
    }

    public float getPhosphorus()
    {
        return phosphorus;
    }

    public float getSulfur()
    {
        return sulfur;
    }

    public int getDephosphorizerPercent()
    {
        final DephosphorizerTier creative = creativeAdditive();
        if (creative != DephosphorizerTier.NONE)
        {
            return creative.removalPercent();
        }
        return DephosphorizerTier.fromStack(inventory.getStackInSlot(SLOT_PHOSPHORUS)).removalPercent();
    }

    public DephosphorizerStatus getDephosphorizerStatus()
    {
        final DephosphorizerTier creative = creativeAdditive();
        if (creative != DephosphorizerTier.NONE)
        {
            if (!isBlowing())
            {
                return DephosphorizerStatus.IDLE;
            }
            if (!hasAirSupply())
            {
                return DephosphorizerStatus.NO_AIR;
            }
            if (temperature < creative.minTemperature())
            {
                return DephosphorizerStatus.TOO_COLD;
            }
            return DephosphorizerStatus.ACTIVE;
        }

        final DephosphorizerTier tier = DephosphorizerTier.fromStack(inventory.getStackInSlot(SLOT_PHOSPHORUS));
        if (tier == DephosphorizerTier.NONE)
        {
            return DephosphorizerStatus.NONE;
        }
        if (tier.requiresBasicLining() && !currentLining().isBasic())
        {
            return DephosphorizerStatus.NEED_BASIC_LINING;
        }
        if (!isBlowing())
        {
            return DephosphorizerStatus.IDLE;
        }
        if (!hasAirSupply())
        {
            return DephosphorizerStatus.NO_AIR;
        }
        if (temperature < tier.minTemperature())
        {
            return DephosphorizerStatus.TOO_COLD;
        }
        if (carbon > tier.maxCarbon())
        {
            return DephosphorizerStatus.TOO_HIGH_CARBON;
        }
        return DephosphorizerStatus.ACTIVE;
    }

    public int getLiningTierId()
    {
        return currentLining().id();
    }

    public int getLiningRemainingUses()
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_LINING);
        if (stack.isEmpty() || !stack.isDamageableItem())
        {
            return 0;
        }
        return Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
    }

    public int getLiningMaxUses()
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_LINING);
        if (stack.isEmpty() || !stack.isDamageableItem())
        {
            return 0;
        }
        return stack.getMaxDamage();
    }

    public int getAirTicks()
    {
        return airTicks;
    }

    public int getAirSource()
    {
        return cachedAirTier >= HotAirSource.AIR_TIER_HOT ? 1 : airTicks > 0 ? 2 : 0;
    }

    public boolean hasComposition()
    {
        return hasComposition;
    }

    public int getAirTier()
    {
        return cachedAirTier;
    }

    public int getInputAmount()
    {
        return inputTank.getFluidAmount();
    }

    public int getOutputAmount()
    {
        return outputTank.getFluidAmount();
    }

    public int getTankCapacity()
    {
        return inputTank.getCapacity();
    }

    public int getBlowProgress()
    {
        if (isAlloying())
        {
            final int ticks = Math.max(1, Config.BESSEMER_CONVERTER_ALLOY_TICKS.get());
            return Mth.clamp(Math.round(alloyTicks * 1000f / ticks), 0, 1000);
        }
        if (alloyed)
        {
            return 1000;
        }
        if (!hasComposition || carbonAtStart <= 0f)
        {
            return 0;
        }
        return Mth.clamp((int) Math.round((1.0 - carbon / carbonAtStart) * 1000.0), 0, 1000);
    }

    public int getYieldPercent()
    {
        if (alloyed || isAlloying())
        {
            return hasComposition ? Math.round(computeAlloyYield() * 100f) : 0;
        }
        return hasComposition ? Math.round(computeYield(carbon, overblowTicks) * 100f) : 0;
    }

    public boolean isAlloying()
    {
        return operation == Operation.ALLOYING;
    }

    public boolean isAlloyed()
    {
        return alloyed;
    }

    public boolean canStartAlloying()
    {
        return alloyStatus() == ConverterAlloyStatus.READY;
    }

    public int getAlloyProgress()
    {
        if (!isAlloying())
        {
            return alloyed ? 1000 : 0;
        }
        final int ticks = Math.max(1, Config.BESSEMER_CONVERTER_ALLOY_TICKS.get());
        return Mth.clamp(Math.round(alloyTicks * 1000f / ticks), 0, 1000);
    }

    public int getProjectedCarbonMilli()
    {
        if (!hasComposition)
        {
            return 0;
        }
        if (alloyed)
        {
            return Math.round(carbon * 1000f);
        }
        final int batch = inputTank.getFluidAmount();
        final int added = (isAlloying() ? alloyAddedMb : ConverterAlloys.amountMb(
            inventory.getStackInSlot(SLOT_ALLOY_PRIMARY).getCount(),
            inventory.getStackInSlot(SLOT_ALLOY_SECONDARY).getCount(),
            alloyMode.hasTertiary()
                ? inventory.getStackInSlot(SLOT_ALLOY_TERTIARY).getCount() : 0));
        final int total = batch + added;
        return total <= 0 ? 0 : Math.round(carbon * batch / (float) total * 1000f);
    }

    public boolean isHighCarbonBand()
    {
        final int projected = getProjectedCarbonMilli();
        return projected >= Math.round(Config.BESSEMER_CONVERTER_ALLOY_CARBON_MIN.get() * 1000.0)
            && projected <= Math.round(Config.BESSEMER_CONVERTER_ALLOY_CARBON_MAX.get() * 1000.0);
    }

    public int getSteelPercent()
    {
        return percentOfTotal(inputTank.getFluidAmount(), currentAlloyRatios().totalMb());
    }

    public int getPrimaryPercent()
    {
        return percentOfTotal(currentAlloyRatios().primaryMb(), currentAlloyRatios().totalMb());
    }

    public int getSecondaryPercent()
    {
        return percentOfTotal(currentAlloyRatios().secondaryMb(), currentAlloyRatios().totalMb());
    }

    public int getTertiaryPercent()
    {
        return percentOfTotal(currentAlloyRatios().tertiaryMb(), currentAlloyRatios().totalMb());
    }

    private static int percentOfTotal(int part, int total)
    {
        return total <= 0 ? 0 : Math.max(0, Math.min(100, Math.round(part * 100f / total)));
    }

    public int getOutputFluidId()
    {
        if (outputTank.getFluidAmount() <= 0)
        {
            return 0;
        }
        final Fluid fluid = outputTank.getFluid().getFluid();
        if (fluid.isSame(wroughtIronFluid()))
        {
            return 1;
        }
        if (fluid.isSame(steelFluid()))
        {
            return 2;
        }
        if (fluid.isSame(castIronFluid()))
        {
            return 3;
        }
        if (fluid.isSame(weakSteelFluid()))
        {
            return 4;
        }
        if (fluid.isSame(highCarbonBlackSteelFluid()))
        {
            return 5;
        }
        if (fluid.isSame(ConverterAlloyMode.BLUE.weakFluid()))
        {
            return 6;
        }
        if (fluid.isSame(ConverterAlloyMode.RED.weakFluid()))
        {
            return 7;
        }
        if (fluid.isSame(ConverterAlloyMode.BLUE.highCarbonFluid()))
        {
            return 8;
        }
        if (fluid.isSame(ConverterAlloyMode.RED.highCarbonFluid()))
        {
            return 9;
        }
        if (fluid.isSame(ModFluids.MASTER_ALLOY_SOURCE.get())) return 10;
        return 0;
    }

    public BessemerConverterStatus getStatus()
    {
        return status;
    }

    public int[] getTrailData()
    {
        if (level != null && level.isClientSide)
        {
            return clientTrail;
        }
        final int[] out = new int[trail.size() * 2];
        int i = 0;
        for (TrailPoint point : trail)
        {
            out[i++] = point.carbonMilli();
            out[i++] = point.temperature();
        }
        return out;
    }

    public void setClientTrail(int[] data)
    {
        this.clientTrail = data == null ? new int[0] : data.clone();
        this.clientTrailVersion++;
    }

    public int getClientTrailVersion()
    {
        return clientTrailVersion;
    }

    private void releaseLegacyMasterOutput()
    {
        if (level != null && !level.isClientSide && !legacyMasterOutput.isEmpty())
        {
            Block.popResource(level, worldPosition, legacyMasterOutput);
            legacyMasterOutput = ItemStack.EMPTY;
            setChanged();
        }
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }

        releaseLegacyMasterOutput();
        for (int i = 0; i < inventory.getSlots(); i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (!stack.isEmpty())
            {
                Block.popResource(level, worldPosition, stack);
                inventory.setStackInSlot(i, ItemStack.EMPTY);
            }
        }

        if (!inputTank.isEmpty() || (alloyed && alloyAddedMb > 0))
        {
            Block.popResource(level, worldPosition,
                SmelterSlagItem.create("iron",
                    inputTank.getFluidAmount() + (alloyed ? alloyAddedMb : 0), "converter"));
            inputTank.setFluid(FluidStack.EMPTY);
        }
        if (!outputTank.isEmpty())
        {
            Block.popResource(level, worldPosition,
                SmelterSlagItem.create("iron", outputTank.getFluidAmount(), "converter"));
            outputTank.setFluid(FluidStack.EMPTY);
        }
        clearTrail();
        setChanged();
    }

    /** Restores the frame/controller block models when the controller is broken. */
    public void onControllerRemoved(Direction facing)
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (formed)
        {
            BessemerConverterStructure.setFormed(level, worldPosition, facing, false);
            formed = false;
        }
        resetOperation();
        syncVisual();
    }

    // ---------------------------------------------------------------------
    // Menu / NBT
    // ---------------------------------------------------------------------

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.bessemer_converter");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new BessemerConverterMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        final CompoundTag tag = new CompoundTag();
        writeVisualTag(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries)
    {
        readVisualTag(tag);
    }

    @Override
    public void onDataPacket(Connection net, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries)
    {
        readVisualTag(packet.getTag());
    }

    private void writeVisualTag(CompoundTag tag)
    {
        tag.putBoolean("VisualFormed", formed);
        tag.putBoolean("VisualBlowing", isBlowing());
        tag.putBoolean("VisualAlloying", isAlloying());
        tag.putInt("VisualAlloyMode", alloyMode.ordinal());
        tag.putInt("VisualPhase", getVisualPhase());
        tag.putLong("VisualPhaseStart", visualPhaseStart);
        tag.putFloat("VisualTemperature", temperature);
        tag.putBoolean("VisualFrozen", frozenTicks > 0);
        final FluidStack visible = !regrowthPourVisual.isEmpty() ? regrowthPourVisual
            : !inputTank.isEmpty() ? inputTank.getFluid() : outputTank.getFluid();
        tag.putInt("VisualAmount", visible.getAmount());
        tag.putString("VisualFluid", visible.isEmpty()
            ? "" : BuiltInRegistries.FLUID.getKey(visible.getFluid()).toString());
    }

    private void readVisualTag(CompoundTag tag)
    {
        formed = tag.getBoolean("VisualFormed");
        operation = switch (tag.getInt("VisualPhase"))
        {
            case VISUAL_TAP_OUT -> Operation.TILTING;
            case VISUAL_TAP_RETURN -> Operation.RETURNING;
            default -> activeOperation(tag.getBoolean("VisualBlowing"), tag.getBoolean("VisualAlloying"));
        };
        alloyMode = ConverterAlloyMode.byOrdinal(tag.getInt("VisualAlloyMode"));
        visualPhaseStart = tag.getLong("VisualPhaseStart");
        temperature = tag.getFloat("VisualTemperature");
        visualFrozen = tag.getBoolean("VisualFrozen");
        visualAmount = Math.max(0, tag.getInt("VisualAmount"));
        visualFluid = FluidStack.EMPTY;

        final String fluidId = tag.getString("VisualFluid");
        if (!fluidId.isEmpty())
        {
            final ResourceLocation id = ResourceLocation.tryParse(fluidId);
            if (id != null)
            {
                BuiltInRegistries.FLUID.getOptional(id)
                    .ifPresent(fluid -> visualFluid = new FluidStack(fluid, visualAmount));
            }
        }
    }

    private void syncVisual()
    {
        if (level != null && !level.isClientSide)
        {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("InventoryLayout", INVENTORY_LAYOUT_VERSION);
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Blowing", isBlowing());
        tag.putBoolean("Alloying", isAlloying());
        tag.putBoolean("Alloyed", alloyed);
        tag.putBoolean("MasterAlloyed", masterAlloyed);
        tag.putBoolean("MasterAlloying", masterAlloying);
        tag.putInt("AlloyTicks", alloyTicks);
        tag.putInt("AlloyMode", alloyMode.ordinal());
        tag.putBoolean("MasterModeSelected", isMasterModeSelected());
        tag.putBoolean("RegrowthSelected", isRegrowthSelected());
        tag.putInt("AlloyPrimaryCount", alloyPrimaryCount);
        tag.putInt("AlloySecondaryCount", alloySecondaryCount);
        tag.putInt("AlloyTertiaryCount", alloyTertiaryCount);
        tag.putInt("AlloyAddedMb", alloyAddedMb);
        tag.putInt("BatchAmount", batchAmount);
        tag.putInt("BlowTicks", blowTicks);
        tag.putInt("OverblowTicks", overblowTicks);
        tag.putFloat("Temperature", temperature);
        tag.putFloat("Carbon", carbon);
        tag.putFloat("CarbonAtStart", carbonAtStart);
        tag.putFloat("Silicon", silicon);
        tag.putFloat("SiliconAtStart", siliconAtStart);
        tag.putFloat("Manganese", manganese);
        tag.putFloat("ManganeseAtStart", manganeseAtStart);
        tag.putFloat("Phosphorus", phosphorus);
        tag.putFloat("PhosphorusAtStart", phosphorusAtStart);
        tag.putFloat("Sulfur", sulfur);
        tag.putFloat("SulfurAtStart", sulfurAtStart);
        tag.putBoolean("HasComposition", hasComposition);
        tag.putInt("AirTicks", airTicks);
        tag.putInt("FrozenTicks", frozenTicks);
        tag.putFloat("OutputTemperature", outputTemperature);
        tag.putIntArray("Trail", getTrailData());
        tag.put("InputTank", inputTank.writeToNBT(registries, new CompoundTag()));
        tag.put("OutputTank", outputTank.writeToNBT(registries, new CompoundTag()));
        tag.put("Inventory", inventory.serializeNBT(registries));
        if (!legacyMasterOutput.isEmpty()) tag.put("LegacyMasterOutput", legacyMasterOutput.save(registries));
    }

    private static Operation activeOperation(boolean blow, boolean stir)
    {
        if (blow == stir) return Operation.IDLE;
        return blow ? Operation.BLOWING : Operation.ALLOYING;
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        formed = tag.getBoolean("Formed");
        // A reload keeps the saved tanks and wear, never a pending transfer.
        resetOperation();
        structureCheckCooldown = 0;
        operation = activeOperation(tag.getBoolean("Blowing"), tag.getBoolean("Alloying"));
        alloyed = tag.getBoolean("Alloyed");
        masterAlloyed = tag.getBoolean("MasterAlloyed");
        masterAlloying = tag.getBoolean("MasterAlloying");
        alloyTicks = Math.max(0, tag.getInt("AlloyTicks"));
        alloyMode = ConverterAlloyMode.byOrdinal(tag.getInt("AlloyMode"));
        masterModeSelected = tag.getBoolean("MasterModeSelected");
        regrowthSelected = tag.getBoolean("RegrowthSelected");
        // P5.0 saves used nickel/black-bronze keys; treat them as primary/
        // secondary so an in-flight black steel batch survives the update.
        alloyPrimaryCount = Math.max(0, tag.contains("AlloyPrimaryCount")
            ? tag.getInt("AlloyPrimaryCount") : tag.getInt("AlloyNickelCount"));
        alloySecondaryCount = Math.max(0, tag.contains("AlloySecondaryCount")
            ? tag.getInt("AlloySecondaryCount") : tag.getInt("AlloyBronzeCount"));
        alloyTertiaryCount = Math.max(0, tag.getInt("AlloyTertiaryCount"));
        alloyAddedMb = Math.max(0, tag.getInt("AlloyAddedMb"));
        batchAmount = Math.max(0, tag.getInt("BatchAmount"));
        blowTicks = Math.max(0, tag.getInt("BlowTicks"));
        overblowTicks = Math.max(0, tag.getInt("OverblowTicks"));
        temperature = Math.max(0f, tag.getFloat("Temperature"));
        carbon = Math.max(0f, tag.getFloat("Carbon"));
        carbonAtStart = Math.max(0f, tag.getFloat("CarbonAtStart"));
        silicon = Math.max(0f, tag.getFloat("Silicon"));
        siliconAtStart = Math.max(0f, tag.getFloat("SiliconAtStart"));
        manganese = Math.max(0f, tag.getFloat("Manganese"));
        manganeseAtStart = Math.max(0f, tag.getFloat("ManganeseAtStart"));
        phosphorus = Math.max(0f, tag.getFloat("Phosphorus"));
        phosphorusAtStart = Math.max(0f, tag.getFloat("PhosphorusAtStart"));
        sulfur = Math.max(0f, tag.getFloat("Sulfur"));
        sulfurAtStart = Math.max(0f, tag.getFloat("SulfurAtStart"));
        hasComposition = tag.getBoolean("HasComposition");
        airTicks = Math.max(0, tag.getInt("AirTicks"));
        frozenTicks = Math.max(0, tag.getInt("FrozenTicks"));
        outputTemperature = Math.max(0f, tag.getFloat("OutputTemperature"));

        if (hasComposition && carbonAtStart <= 0f)
        {
            carbonAtStart = carbon;
        }
        if (hasComposition && phosphorusAtStart <= 0f)
        {
            phosphorusAtStart = phosphorus;
        }
        if (hasComposition && siliconAtStart <= 0f)
        {
            siliconAtStart = silicon;
        }
        if (hasComposition && manganeseAtStart <= 0f)
        {
            manganeseAtStart = manganese;
        }
        if (hasComposition && sulfurAtStart <= 0f)
        {
            sulfurAtStart = sulfur;
        }
        if (isAlloying() && (alloyPrimaryCount + alloySecondaryCount + alloyTertiaryCount <= 0
            || alloyAddedMb <= 0))
        {
            operation = Operation.IDLE;
            alloyTicks = 0;
        }
        if (alloyed && alloyAddedMb <= 0)
        {
            alloyed = false;
            alloyPrimaryCount = 0;
            alloySecondaryCount = 0;
            alloyTertiaryCount = 0;
        }

        trail.clear();
        if (tag.contains("Trail"))
        {
            final int[] savedTrail = tag.getIntArray("Trail");
            for (int i = 0; i + 1 < savedTrail.length; i += 2)
            {
                recordTrailPoint(savedTrail[i], savedTrail[i + 1]);
            }
        }

        if (tag.contains("InputTank"))
        {
            inputTank.readFromNBT(registries, tag.getCompound("InputTank"));
        }
        if (tag.contains("OutputTank"))
        {
            outputTank.readFromNBT(registries, tag.getCompound("OutputTank"));
        }
        legacyMasterOutput = ItemStack.parseOptional(registries, tag.getCompound("LegacyMasterOutput"));
        if (tag.contains("Inventory"))
        {
            final int savedLayout = tag.getInt("InventoryLayout");
            var savedInventory = tag.getCompound("Inventory").copy();
            if (savedLayout < INVENTORY_LAYOUT_VERSION && savedInventory.getInt("Size") == 12)
            {
                var legacy = new ItemStackHandler(12);
                legacy.deserializeNBT(registries, savedInventory);
                legacyMasterOutput = legacy.getStackInSlot(11);
            }
            savedInventory.putInt("Size", SLOT_COUNT);
            inventory.deserializeNBT(registries, savedInventory);
            // Ensure deserialization didn't shrink our slot array below SLOT_COUNT.
            if (inventory.getSlots() != SLOT_COUNT)
            {
                final ItemStack[] preserved = new ItemStack[SLOT_COUNT];
                for (int i = 0; i < SLOT_COUNT; i++)
                {
                    preserved[i] = i < inventory.getSlots() ? inventory.getStackInSlot(i).copy() : ItemStack.EMPTY;
                }
                inventory.setSize(SLOT_COUNT);
                for (int i = 0; i < SLOT_COUNT; i++)
                {
                    inventory.setStackInSlot(i, preserved[i]);
                }
            }
            if (savedLayout < 2)
            {
                // Legacy P2/P3a 2-slot saves had slag in slot 1; move it to slot 4.
                final ItemStack legacySlag = inventory.getStackInSlot(1);
                if (!legacySlag.isEmpty() && inventory.getStackInSlot(SLOT_SLAG).isEmpty())
                {
                    inventory.setStackInSlot(SLOT_SLAG, legacySlag);
                    inventory.setStackInSlot(1, ItemStack.EMPTY);
                }
            }
        }
    }
}
