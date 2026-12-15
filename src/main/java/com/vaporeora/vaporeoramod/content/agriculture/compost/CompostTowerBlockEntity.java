package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.niter.FluidContainerHelper;
import com.vaporeora.vaporeoramod.content.agriculture.pest.CompostRatRaid;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.climate.Climate;
import net.dries007.tfc.util.data.Fuel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

public final class CompostTowerBlockEntity extends BlockEntity implements MenuProvider
{
    private static final int ROTTEN_COMPOST_PER_FAILURE = 3;
    public static final int BED_SLOTS = 8;
    public static final int RAW_START = BED_SLOTS;
    public static final int OUTPUT_START = RAW_START + 4;
    public static final int FUEL_SLOT = OUTPUT_START + 4;
    public static final int SLOT_COUNT = FUEL_SLOT + 1;
    private static final int BED_COUNT = 32;
    private static final int MIN_EACH_BED = 8;
    private static final int TURN_COOLDOWN = 100;
    static final int POWERED_OUTPUT_LIMIT = 12;
    public static final int CONTAINER_WATER = 1_000;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOT_COUNT)
    {
        @Override
        public int getSlotLimit(int slot)
        {
            if (slot < BED_SLOTS) return 4;
            if (slot < OUTPUT_START) return 1;
            return 16;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            if (slot < BED_SLOTS) return isGreen(stack) || isBrown(stack);
            if (slot < OUTPUT_START) return CompostRaw.accepts(stack);
            return slot == FUEL_SLOT && Fuel.get(stack) != null;
        }

        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot < BED_SLOTS && batchTicks == 0 && planPrepared && isBedEmpty())
            {
                clearPlan();
            }
            setChanged();
        }
    };

    private final FluidTank water = new FluidTank(Config.COMPOST_TOWER_WATER_CAPACITY.get(), stack -> stack.getFluid().isSame(Fluids.WATER))
    {
        @Override
        protected void onContentsChanged()
        {
            setChanged();
        }
    };

    // Old towers used eight different slot indices. Keep any items that
    // cannot fit the new layout available as drops, including after a reload.
    private final ItemStackHandler legacyOverflow = new ItemStackHandler(8);

    private int batchTicks;
    private double progress;
    private int batchGreens;
    private int pendingOutput;
    private int outputTypes;
    @Nullable private UUID owner;
    private List<CompostCrisisState> crises = List.of();
    private boolean planPrepared;
    private boolean plannedPowered;
    private boolean hasPlanSeed;
    private long planSeed;
    private double planAmbient;
    private int plannedBatchTicks;
    private int plannedCrisisLimit = CompostCrisisState.MAX_CRISIS_COUNT;
    private int crisisIndex;
    private int crisisGap;
    private double temperature;
    private double moisture;
    private double compaction;
    private double temperatureTrend;
    private int turnCooldown;
    private double poweredTurnTicks;
    private int turnSequence;
    private int burnRemaining;
    private boolean firebox;
    private boolean spray;
    private boolean failed;

    public CompostTowerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.COMPOST_TOWER.get(), pos, state);
    }

    ItemStackHandler inventory()
    {
        return inventory;
    }

    public IFluidHandler waterTank()
    {
        return water;
    }

    int waterAmount()
    {
        return water.getFluidAmount();
    }

    int waterCapacity()
    {
        return water.getCapacity();
    }

    CompostTowerStatus status()
    {
        if (batchTicks > 0)
        {
            if (!isFermenting()) return CompostTowerStatus.OUTPUT_FULL;
            return visibleCrisis() != null || temperatureInRange() ? CompostTowerStatus.FERMENTING : CompostTowerStatus.TEMPERATURE_PAUSED;
        }
        if (failed) return CompostTowerStatus.FAILED;
        return readiness();
    }

    private CompostTowerStatus readiness()
    {
        if (!enoughBed(isPowered())) return CompostTowerStatus.NEEDS_BED;
        return waterAmount() < waterPerBatch() ? CompostTowerStatus.NEEDS_WATER : CompostTowerStatus.READY;
    }

    boolean canStart()
    {
        return batchTicks == 0 && readiness() == CompostTowerStatus.READY;
    }

    int bedCount(boolean green)
    {
        int count = 0;
        for (int slot = 0; slot < BED_SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            // A datapack item in both tags counts once.
            if (!stack.isEmpty() && (green ? isGreen(stack) : !isGreen(stack) && isBrown(stack)))
            {
                count += stack.getCount();
            }
        }
        return count;
    }

    private boolean isBedEmpty()
    {
        for (int slot = 0; slot < BED_SLOTS; slot++)
        {
            if (!inventory.getStackInSlot(slot).isEmpty()) return false;
        }
        return true;
    }

    private boolean enoughBed(boolean powered)
    {
        final int greens = bedCount(true);
        final int browns = bedCount(false);
        final int min = powered ? Config.COMPOST_TOWER_POWERED_RATIO_MIN.get() : MIN_EACH_BED;
        final int max = powered ? Config.COMPOST_TOWER_POWERED_RATIO_MAX.get() : BED_COUNT - MIN_EACH_BED;
        return greens + browns == BED_COUNT && greens >= min && greens <= max && browns >= min && browns <= max;
    }

    @Nullable
    private CompostTowerPowerPort powerPort()
    {
        BlockPos portPos = worldPosition.above(getBlockState().getValue(CompostTowerBlock.LARGE) ? 4 : 1);
        return level != null && level.getBlockEntity(portPos) instanceof CompostTowerPowerPort port ? port : null;
    }

    boolean isPowered()
    {
        return shaftSpeedPercent() > 0;
    }

    private int shaftSpeedPercent()
    {
        final CompostTowerPowerPort port = powerPort();
        return port == null ? 0 : port.speedPercent();
    }

    int fermentationSpeedPercent()
    {
        return fermentationSpeedPercent(shaftSpeedPercent());
    }

    private static int fermentationSpeedPercent(int shaftSpeed)
    {
        return 100 + shaftSpeed / 2;
    }

    private static int turnSpeedPercent(int shaftSpeed)
    {
        // Even a very slow connected shaft can turn the pile before normal compaction maxes out.
        return Math.max(50, shaftSpeed);
    }

    int poweredTurnIntervalSeconds()
    {
        final int shaftSpeed = shaftSpeedPercent();
        return shaftSpeed == 0 ? 0 : Mth.ceil(Config.COMPOST_TOWER_POWER_TURN_INTERVAL.get()
            * 5.0 / turnSpeedPercent(shaftSpeed));
    }

    private int waterPerBatch()
    {
        return Math.min(waterCapacity(), Config.COMPOST_TOWER_WATER_PER_BATCH.get());
    }

    boolean startBatch(Player player)
    {
        final boolean started = startBatch(Climate.getInstantTemperature(level, worldPosition));
        if (started)
        {
            owner = player.getUUID();
        }
        return started;
    }

    boolean startBatch(double ambient)
    {
        final boolean powered = isPowered();
        if (batchTicks > 0 || !enoughBed(powered) || waterAmount() < waterPerBatch())
        {
            return false;
        }
        batchGreens = bedCount(true);
        outputTypes = CompostOutput.winners(inventory);
        preparePlan(ambient, powered, outputTypes);
        owner = null;
        debugFailureTicks = 0;
        batchTicks = plannedBatchTicks;
        water.drain(waterPerBatch(), IFluidHandler.FluidAction.EXECUTE);
        for (int slot = 0; slot < OUTPUT_START; slot++)
        {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
        pendingOutput = outputTypes == CompostRaw.HARMFUL_ALGAE.bit() ? ROTTEN_COMPOST_PER_FAILURE
            : Math.min(outputLimit(), scaleOutput(Config.COMPOST_TOWER_BASE_OUTPUT.get()));
        progress = 0;
        temperature = ambient + 10;
        moisture = 70;
        compaction = 0;
        temperatureTrend = 0;
        turnCooldown = 0;
        poweredTurnTicks = 0;
        failed = false;
        setChanged();
        return true;
    }

    boolean tryTurn()
    {
        if (!isFermenting() || turnCooldown > 0 || isPowered())
        {
            return false;
        }
        compaction = 0;
        temperature += Config.COMPOST_TOWER_TURN_HEAT.get();
        moisture = Math.max(0, moisture - 5);
        turnCooldown = TURN_COOLDOWN;
        recordTurn();
        setChanged();
        return true;
    }

    boolean toggleFirebox()
    {
        if (!firebox && (!isFermenting() || burnRemaining == 0 && Fuel.get(inventory.getStackInSlot(FUEL_SLOT)) == null))
        {
            return false;
        }
        firebox = !firebox;
        if (!firebox)
        {
            syncLit(false);
        }
        setChanged();
        return true;
    }

    boolean toggleSpray()
    {
        if (!spray && (!isFermenting() || waterAmount() < Config.COMPOST_TOWER_SPRAY_WATER_PER_TICK.get()))
        {
            return false;
        }
        spray = !spray;
        setChanged();
        return true;
    }

    private boolean isFermenting()
    {
        return batchTicks > 0 && (progress < batchTicks || crisisIndex < crises.size());
    }

    private boolean checkedPortLayout;

    private void migrateRearPort()
    {
        if (checkedPortLayout || !getBlockState().getValue(CompostTowerBlock.LARGE)) return;
        var front = getBlockState().getValue(CompostTowerBlock.FACING);
        var rear = worldPosition.relative(front.getOpposite());
        var top = worldPosition.above(4);
        if (!level.hasChunkAt(rear)) return;
        checkedPortLayout = true;
        int oldIndex = CompostTowerPartBlock.REAR;
        int newIndex = CompostTowerPartBlock.PORT;
        var rearBody = CompostTowerBlock.part(oldIndex, front);
        var newPort = CompostTowerBlock.part(newIndex, front);
        var topState = level.getBlockState(top);
        if (topState == newPort || (topState.getBlock() instanceof CompostTowerPartBlock && topState.getValue(CompostTowerPartBlock.PART) == newIndex && topState.getValue(CompostTowerBlock.FACING) == front))
        {
            if (topState != newPort) level.setBlock(top, newPort, Block.UPDATE_ALL);
            var rearState = level.getBlockState(rear);
            if (rearState.getBlock() instanceof CompostTowerTopBlock && CompostTowerPartBlock.owner(rearState, rear).equals(worldPosition))
                level.setBlock(rear, rearBody, Block.UPDATE_ALL);
        }
    }

    private int debugFailureTicks;

    public String debugFailure(boolean cancel)
    {
        if (cancel)
        {
            if (debugFailureTicks == 0) return "没有待取消的倒计时";
            debugFailureTicks = 0;
            return "已取消强制失败";
        }
        if (!isFermenting()) return "请先启动堆肥发酵";
        if (debugFailureTicks > 0) return "已在倒计时中";
        debugFailureTicks = 100;
        return "堆肥将在 5 秒后失败";
    }

    void serverTick()
    {
        migrateRearPort();
        final CompostTowerPowerPort port = powerPort();
        if (port != null)
        {
            port.register();
        }
        if (isFermenting())
        {
            if (debugFailureTicks > 0)
            {
                if (--debugFailureTicks == 0) failBatch();
                return;
            }
            tickFermentation(Climate.getInstantTemperature(level, worldPosition));
        }
        else if (batchTicks > 0)
        {
            finishIfSpace();
        }
        else
        {
            if (getBlockState().getValue(CompostTowerBlock.LIT))
            {
                syncLit(false);
            }
            final boolean powered = isPowered();
            if ((!planPrepared || plannedPowered != powered) && enoughBed(powered) && waterAmount() >= waterPerBatch())
            {
                preparePlan(Climate.getInstantTemperature(level, worldPosition), powered, CompostOutput.winners(inventory));
            }
        }
    }

    private void preparePlan(double ambient, boolean powered, int winners)
    {
        final boolean algae = CompostOutput.hasAlgaeBonus(winners);
        final int baseTicks = 10 * 20; // Temporary test duration. Restore Config.COMPOST_TOWER_BATCH_TICKS.get() after testing.
        final int ticks = algae ? Math.max(1, (int) ((3L * baseTicks + 2) / 4)) : baseTicks;
        final int limit = winners == CompostRaw.HARMFUL_ALGAE.bit() ? 0 : algae ? 1 : CompostCrisisState.MAX_CRISIS_COUNT;
        if (!planPrepared || plannedPowered != powered || plannedBatchTicks != ticks || plannedCrisisLimit != limit)
        {
            if (!hasPlanSeed)
            {
                planSeed = level.getRandom().nextLong();
                planAmbient = ambient;
                hasPlanSeed = true;
            }
            // Reuse the same roll for each mode until the bed is emptied or the batch ends.
            crises = CompostCrisisState.roll(RandomSource.create(planSeed), planAmbient, ticks, powered, limit);
            plannedBatchTicks = ticks;
            plannedCrisisLimit = limit;
            plannedPowered = powered;
            planPrepared = true;
            setChanged();
        }
    }

    private void clearPlan()
    {
        crises = List.of();
        planPrepared = false;
        plannedPowered = false;
        hasPlanSeed = false;
        plannedBatchTicks = 0;
        poweredTurnTicks = 0;
        crisisIndex = 0;
        crisisGap = 0;
        owner = null;
    }

    @Nullable
    private CompostCrisisState currentCrisis()
    {
        return batchTicks > 0 && crisisIndex < crises.size() ? crises.get(crisisIndex) : null;
    }

    @Nullable
    CompostCrisisState visibleCrisis()
    {
        final CompostCrisisState current = currentCrisis();
        return current != null && current.revealed() ? current : null;
    }

    void tickFermentation(double ambient)
    {
        final int shaftSpeed = shaftSpeedPercent();
        final boolean powered = shaftSpeed > 0;
        final CompostCrisisState current = currentCrisis();
        if (crisisGap > 0)
        {
            crisisGap--;
        }
        if (current != null && crisisGap == 0 && current.reveal((int) progress))
        {
            notifyPlayers("warning", current.type().label(), seconds(current.warningTicks()), current.type().tip());
        }
        final boolean crisisActive = current != null && current.revealed();
        final CompostCrisis impact = crisisActive && current.influencing() ? current.type() : null;
        if (turnCooldown > 0)
        {
            turnCooldown--;
        }
        final boolean heating = tickFirebox();
        final boolean spraying = tickSpray();
        final double ratioQuality = 1 - 0.4 * Math.abs(batchGreens * 2 - BED_COUNT) / 16;
        final double moistureQuality = Mth.clamp(1 - Math.abs(moisture - 60) / 120, 0.5, 1);
        final double airQuality = 1 - 0.5 * compaction / 100;
        final double baseHeat = powered ? Config.COMPOST_TOWER_POWERED_HEAT.get() : Config.COMPOST_TOWER_BASE_HEAT.get();
        final double baseLoss = powered ? Config.COMPOST_TOWER_POWERED_LOSS.get() : Config.COMPOST_TOWER_BASE_LOSS.get();
        temperatureTrend = baseHeat * ratioQuality * moistureQuality * airQuality
            - (temperature - ambient) * baseLoss
            + (heating ? Config.COMPOST_TOWER_FIREBOX_HEATING.get() : 0)
            - (spraying ? Config.COMPOST_TOWER_SPRAY_COOLING.get() : 0)
            + (impact == null ? 0 : impact.heat);
        temperature += temperatureTrend;
        moisture = Mth.clamp(moisture - 1.0 / 400 + (spraying ? 0.1 : 0)
            + (impact == null ? 0 : impact.moisture), 0, 100);
        compaction = Math.min(100, compaction + Config.COMPOST_TOWER_COMPACTION_PER_TICK.get()
            * (impact == null ? 1 : impact.compactionMultiplier));
        if (powered)
        {
            final int interval = Config.COMPOST_TOWER_POWER_TURN_INTERVAL.get();
            poweredTurnTicks += turnSpeedPercent(shaftSpeed) / 100.0;
            if (poweredTurnTicks >= interval)
            {
                compaction = 0;
                poweredTurnTicks %= interval;
                recordTurn();
            }
        }

        if (compaction >= 100 - 1e-9)
        {
            compaction = 100;
            notifyPlayers("failed_compaction");
            failBatch();
        }
        else
        {
            if (progress < batchTicks && (crisisActive || temperatureInRange()))
            {
                progress = Math.min(batchTicks, progress + fermentationSpeedPercent(shaftSpeed) / 100.0);
            }
            if (crisisActive)
            {
                tickCrisis(current, impact);
            }
            if (batchTicks > 0 && !isFermenting())
            {
                stopControls();
                finishIfSpace();
            }
        }
        setChanged();
    }

    private void tickCrisis(CompostCrisisState current, @Nullable CompostCrisis impact)
    {
        if (impact == null)
        {
            if (current.advanceWarning())
            {
                notifyPlayers("impact", current.type().label(), seconds(current.remaining()));
            }
            return;
        }

        switch (current.advanceImpact(impact.affectedValue(temperature, moisture, compaction)))
        {
            case RESOLVED ->
            {
                final int reward = Math.min(Math.max(0, outputLimit() - pendingOutput), scaleOutput(4 >> crisisIndex));
                pendingOutput += reward;
                crisisIndex++;
                crisisGap = CompostCrisisState.GAP_TICKS;
                notifyPlayers("resolved", impact.label(), reward, pendingOutput);
            }
            case HALF, QUARTER -> notifyPlayers("low_tolerance", impact.label(), seconds(current.remaining()));
            case FAILED ->
            {
                notifyPlayers("failed", impact.label());
                failBatch();
            }
            case NONE -> { }
        }
    }

    private void failBatch()
    {
        failed = true;
        batchTicks = 0;
        progress = 0;
        batchGreens = 0;
        pendingOutput = 0;
        outputTypes = 0;
        clearPlan();
        stopControls();
        if (level instanceof ServerLevel serverLevel)
        {
            final ItemStack spoiled = new ItemStack(ModItems.ROTTEN_COMPOST.get(), ROTTEN_COMPOST_PER_FAILURE);
            if (!CompostOutput.tryStore(inventory, List.of(spoiled)))
            {
                final BlockPos dropPos = getBlockState().getValue(CompostTowerBlock.LARGE)
                    ? worldPosition.relative(getBlockState().getValue(CompostTowerBlock.FACING), 2) : worldPosition.above(2);
                Containers.dropItemStack(serverLevel, dropPos.getX(), dropPos.getY(), dropPos.getZ(), spoiled);
            }
            CompostRatRaid.schedule(serverLevel, worldPosition);
        }
    }

    private static int seconds(int ticks)
    {
        return (int) ((ticks + 19L) / 20);
    }

    private void notifyPlayers(String event, Object... arguments)
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }
        final Component message = Component.translatable("message.vaporeora.compost_tower.crisis." + event, arguments);
        final int radius = Config.COMPOST_TOWER_CRISIS_NOTIFY_RADIUS.get();
        final ServerPlayer starter = owner != null && Config.COMPOST_TOWER_CRISIS_NOTIFY_OWNER.get()
            ? serverLevel.getServer().getPlayerList().getPlayer(owner) : null;
        for (ServerPlayer player : serverLevel.players())
        {
            if (radius > 0 && player != starter && player.distanceToSqr(
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5) <= radius * radius)
            {
                player.sendSystemMessage(message);
            }
        }
        if (starter != null)
        {
            starter.sendSystemMessage(message);
        }
    }

    private boolean temperatureInRange()
    {
        final int low = Config.COMPOST_TOWER_TEMPERATURE_BAND_MIN.get();
        final int high = Math.max(low, Config.COMPOST_TOWER_TEMPERATURE_BAND_MAX.get());
        return temperature >= low && temperature <= high;
    }

    private boolean tickFirebox()
    {
        if (firebox && burnRemaining == 0)
        {
            final Fuel fuel = Fuel.get(inventory.getStackInSlot(FUEL_SLOT));
            if (fuel == null || fuel.duration() <= 0)
            {
                firebox = false;
            }
            else
            {
                inventory.extractItem(FUEL_SLOT, 1, false);
                burnRemaining = (int) Math.min(Integer.MAX_VALUE,
                    (long) fuel.duration() * Config.COMPOST_TOWER_FUEL_MULTIPLIER.get());
            }
        }

        syncLit(firebox);
        if (firebox)
        {
            burnRemaining--;
        }
        return firebox;
    }

    private boolean tickSpray()
    {
        final int cost = Config.COMPOST_TOWER_SPRAY_WATER_PER_TICK.get();
        if (spray && waterAmount() < cost)
        {
            spray = false;
        }
        if (spray)
        {
            water.drain(cost, IFluidHandler.FluidAction.EXECUTE);
        }
        return spray;
    }

    private void stopControls()
    {
        firebox = false;
        spray = false;
        temperatureTrend = 0;
        syncLit(false);
    }

    private void syncLit(boolean lit)
    {
        final BlockState state = getBlockState();
        if (state.getValue(CompostTowerBlock.LIT) != lit)
        {
            level.setBlock(worldPosition, state.setValue(CompostTowerBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    private void finishIfSpace()
    {
        if (!CompostOutput.tryStore(inventory, CompostOutput.split(outputTypes, pendingOutput)))
        {
            return;
        }
        notifyPlayers("complete", crisisIndex, pendingOutput);
        batchTicks = 0;
        progress = 0;
        batchGreens = 0;
        pendingOutput = 0;
        outputTypes = 0;
        clearPlan();
        setChanged();
    }

    private int outputLimit()
    {
        if (plannedPowered)
        {
            return POWERED_OUTPUT_LIMIT;
        }
        // Three equal shares can use one 16-item slot apiece. The fourth
        // slot can hold a remainder, but cannot fit three oversized shares.
        return Integer.bitCount(outputTypes) == 3 ? 49 : 64;
    }

    private int scaleOutput(int count)
    {
        return CompostOutput.hasAlgaeBonus(outputTypes) ? (5 * count + 2) / 4 : count;
    }

    int currentOutput()
    {
        return batchTicks > 0 ? pendingOutput : 0;
    }

    int previewOutputTypes()
    {
        return batchTicks > 0 ? outputTypes : CompostOutput.winners(inventory);
    }

    int crisisRangeFlag()
    {
        final CompostCrisisState current = visibleCrisis();
        if (current == null || !current.influencing()) return 0;
        return current.inRange(current.type().affectedValue(temperature, moisture, compaction)) ? 1 : -1;
    }

    int progressPercent()
    {
        return batchTicks == 0 ? 0 : (int) (progress * 100 / batchTicks);
    }

    int temperatureDisplay()
    {
        return (int) Math.round(Mth.clamp(temperature, -32768, 32767));
    }

    int moistureDisplay()
    {
        return (int) Math.round(moisture);
    }

    int compactionDisplay()
    {
        return (int) Math.round(compaction);
    }

    int turnSequence()
    {
        return turnSequence;
    }

    private void recordTurn()
    {
        // Keep the animation signal within the signed menu data slot range.
        turnSequence = (turnSequence + 1) & 0x7FFF;
    }

    int trendDisplay()
    {
        return (int) Math.round(Mth.clamp(temperatureTrend * 1000, -32768, 32767));
    }

    boolean fireboxEnabled()
    {
        return firebox;
    }

    boolean sprayEnabled()
    {
        return spray;
    }

    boolean fillWater(Player player, InteractionHand hand, ItemStack stack)
    {
        final FluidStack fill = new FluidStack(Fluids.WATER, CONTAINER_WATER);
        return water.fill(fill, IFluidHandler.FluidAction.SIMULATE) == CONTAINER_WATER
            && FluidContainerHelper.drain(player, hand, stack, Fluids.WATER, CONTAINER_WATER)
            && water.fill(fill, IFluidHandler.FluidAction.EXECUTE) == CONTAINER_WATER;
    }

    private static boolean isGreen(ItemStack stack)
    {
        return stack.is(TFCTags.Items.COMPOST_GREENS)
            || stack.is(TFCTags.Items.COMPOST_GREENS_LOW)
            || stack.is(TFCTags.Items.COMPOST_GREENS_MEDIUM)
            || stack.is(TFCTags.Items.COMPOST_GREENS_HIGH);
    }

    private static boolean isBrown(ItemStack stack)
    {
        return stack.is(TFCTags.Items.COMPOST_BROWNS)
            || stack.is(TFCTags.Items.COMPOST_BROWNS_LOW)
            || stack.is(TFCTags.Items.COMPOST_BROWNS_MEDIUM)
            || stack.is(TFCTags.Items.COMPOST_BROWNS_HIGH);
    }

    void dropContents()
    {
        dropInventory(inventory);
        dropInventory(legacyOverflow);
    }

    private void dropInventory(ItemStackHandler handler)
    {
        for (int slot = 0; slot < handler.getSlots(); slot++)
        {
            final ItemStack stack = handler.getStackInSlot(slot);
            if (!stack.isEmpty())
            {
                handler.setStackInSlot(slot, ItemStack.EMPTY);
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
            }
        }
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.compost_tower");
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player)
    {
        return new CompostTowerMenu(id, playerInventory, this);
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
        tag.put("TowerInventory", inventory.serializeNBT(registries));
        tag.put("Water", water.writeToNBT(registries, new CompoundTag()));
        tag.put("LegacyOverflow", legacyOverflow.serializeNBT(registries));
        final CompoundTag fermentation = new CompoundTag();
        fermentation.putInt("BatchTicks", batchTicks);
        fermentation.putDouble("Progress", progress);
        fermentation.putInt("Greens", batchGreens);
        fermentation.putInt("PendingOutput", pendingOutput);
        fermentation.putDouble("Temperature", temperature);
        fermentation.putDouble("Moisture", moisture);
        fermentation.putDouble("Compaction", compaction);
        fermentation.putInt("TurnCooldown", turnCooldown);
        fermentation.putDouble("PoweredTurnTicks", poweredTurnTicks);
        fermentation.putInt("BurnRemaining", burnRemaining);
        fermentation.putBoolean("Firebox", firebox);
        fermentation.putBoolean("Spray", spray);
        fermentation.putBoolean("Failed", failed);
        fermentation.putInt("OutputTypes", outputTypes);
        fermentation.putBoolean("PlanPrepared", planPrepared);
        fermentation.putBoolean("PlannedPowered", plannedPowered);
        if (hasPlanSeed)
        {
            fermentation.putLong("PlanSeed", planSeed);
            fermentation.putDouble("PlanAmbient", planAmbient);
        }
        fermentation.putInt("PlannedBatchTicks", plannedBatchTicks);
        fermentation.putInt("PlannedCrisisLimit", plannedCrisisLimit);
        fermentation.putInt("CrisisIndex", crisisIndex);
        fermentation.putInt("CrisisGap", crisisGap);
        if (owner != null)
        {
            fermentation.putUUID("Owner", owner);
        }
        final ListTag plan = new ListTag();
        for (CompostCrisisState crisis : crises)
        {
            plan.add(crisis.save());
        }
        fermentation.put("CrisisPlan", plan);
        tag.put("Fermentation", fermentation);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("TowerInventory", Tag.TAG_COMPOUND))
        {
            inventory.deserializeNBT(registries, tag.getCompound("TowerInventory"));
            if (tag.contains("LegacyOverflow", Tag.TAG_COMPOUND))
            {
                legacyOverflow.deserializeNBT(registries, tag.getCompound("LegacyOverflow"));
            }
        }
        else if (tag.contains("Inventory", Tag.TAG_COMPOUND))
        {
            migrateInventory(tag.getCompound("Inventory"), registries);
        }
        final CompoundTag fermentation = tag.getCompound("Fermentation");
        batchTicks = Math.max(0, fermentation.getInt("BatchTicks"));
        progress = Mth.clamp(fermentation.getDouble("Progress"), 0, batchTicks);
        batchGreens = batchTicks == 0 ? 0
            : Mth.clamp(fermentation.getInt("Greens"), MIN_EACH_BED, BED_COUNT - MIN_EACH_BED);
        outputTypes = fermentation.getInt("OutputTypes") & ((1 << CompostRaw.values().length) - 1);
        plannedPowered = fermentation.getBoolean("PlannedPowered");
        pendingOutput = Mth.clamp(fermentation.getInt("PendingOutput"), 0, outputLimit());
        temperature = fermentation.getDouble("Temperature");
        moisture = Mth.clamp(fermentation.getDouble("Moisture"), 0, 100);
        compaction = Mth.clamp(fermentation.getDouble("Compaction"), 0, 100);
        turnCooldown = Mth.clamp(fermentation.getInt("TurnCooldown"), 0, TURN_COOLDOWN);
        poweredTurnTicks = Mth.clamp(fermentation.getDouble("PoweredTurnTicks"), 0,
            Math.nextDown((double) Config.COMPOST_TOWER_POWER_TURN_INTERVAL.get()));
        burnRemaining = Math.max(0, fermentation.getInt("BurnRemaining"));
        planPrepared = fermentation.getBoolean("PlanPrepared");
        hasPlanSeed = fermentation.contains("PlanSeed", Tag.TAG_LONG);
        planSeed = fermentation.getLong("PlanSeed");
        planAmbient = fermentation.getDouble("PlanAmbient");
        plannedBatchTicks = Math.max(1, fermentation.getInt("PlannedBatchTicks"));
        plannedCrisisLimit = fermentation.contains("PlannedCrisisLimit", Tag.TAG_INT)
            ? Mth.clamp(fermentation.getInt("PlannedCrisisLimit"), 0, CompostCrisisState.MAX_CRISIS_COUNT)
            : CompostCrisisState.MAX_CRISIS_COUNT;
        final ListTag plan = fermentation.getList("CrisisPlan", Tag.TAG_COMPOUND);
        final List<CompostCrisisState> loaded = new ArrayList<>();
        for (int index = 0; index < Math.min(plan.size(), CompostCrisisState.MAX_CRISIS_COUNT); index++)
        {
            try
            {
                loaded.add(CompostCrisisState.load(plan.getCompound(index)));
            }
            catch (IllegalArgumentException ignored)
            {
                // A removed or unknown crisis type cannot be played.
            }
        }
        crises = List.copyOf(loaded);
        crisisIndex = Mth.clamp(fermentation.getInt("CrisisIndex"), 0, crises.size());
        crisisGap = Mth.clamp(fermentation.getInt("CrisisGap"), 0, CompostCrisisState.GAP_TICKS);
        owner = fermentation.hasUUID("Owner") ? fermentation.getUUID("Owner") : null;
        firebox = isFermenting() && fermentation.getBoolean("Firebox");
        spray = isFermenting() && fermentation.getBoolean("Spray");
        failed = fermentation.getBoolean("Failed");
        water.readFromNBT(registries, tag.getCompound("Water"));
        if (!water.getFluid().isEmpty())
        {
            water.setFluid(water.isFluidValid(water.getFluid())
                ? water.getFluid().copyWithAmount(Math.min(water.getFluidAmount(), water.getCapacity()))
                : FluidStack.EMPTY);
        }
    }

    private void migrateInventory(CompoundTag tag, HolderLookup.Provider registries)
    {
        final ItemStackHandler old = new ItemStackHandler(8);
        old.deserializeNBT(registries, tag);
        if (old.getSlots() != 8)
        {
            return;
        }
        for (int slot = 0; slot < 7; slot++)
        {
            ItemStack remaining = old.getStackInSlot(slot).copy();
            final int start = slot == 0 ? FUEL_SLOT : slot <= 2 ? 0 : RAW_START;
            final int end = slot == 0 ? SLOT_COUNT : slot <= 2 ? BED_SLOTS : OUTPUT_START;
            for (int target = start; target < end && !remaining.isEmpty(); target++)
            {
                remaining = inventory.insertItem(target, remaining, false);
            }
            legacyOverflow.setStackInSlot(slot, remaining);
        }
        final ItemStack oldOutput = old.getStackInSlot(7).copy();
        for (int slot = OUTPUT_START; slot < FUEL_SLOT && !oldOutput.isEmpty(); slot++)
        {
            inventory.setStackInSlot(slot, oldOutput.split(Math.min(inventory.getSlotLimit(slot), oldOutput.getMaxStackSize())));
        }
        legacyOverflow.setStackInSlot(7, oldOutput);
    }
}
