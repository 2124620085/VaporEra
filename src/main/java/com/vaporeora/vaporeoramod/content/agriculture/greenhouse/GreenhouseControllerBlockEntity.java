package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Scans the surrounding Firmalife shell and caches the formed greenhouse.
 *
 * <p>The scan is event driven (placement, adjacent block change, random tick)
 * plus a periodic re-scan, so breaking a wall is noticed even when the changed
 * block is far away from the controller.</p>
 *
 * <p>Temperature has two layers: a target set from the world temperature (or,
 * in a future version, from external heaters/coolers), and a current
 * temperature that slowly moves toward the target.</p>
 */
public class GreenhouseControllerBlockEntity extends BlockEntity
{
    private final boolean electric;
    private final GreenhouseEffects effects;
    private final EnergyStorage energy;
    private final IEnergyStorage energyCapability;
    private boolean valid;
    private int tier;
    private int interiorSize;
    private GreenhouseMaterial material;
    private GreenhouseShellScanner.Failure failure;
    private BlockPos failurePos;
    private boolean scanRequested = true;
    private long nextScanTick;
    private GreenhouseArea area;
    private long[] pendingClientInterior;
    private final GreenhouseClimate climate = new GreenhouseClimate();
    private float externalHeatTarget;
    private boolean externalHeatActive;
    private boolean externalHeatConnected;
    private long lastExternalHeatTick = Long.MIN_VALUE;
    private float externalCoolTarget;
    private boolean externalCoolActive;
    private boolean externalCoolConnected;
    private long lastExternalCoolTick = Long.MIN_VALUE;
    private boolean fertilizerHazard;

    public GreenhouseControllerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.GREENHOUSE_CONTROLLER.get(), pos, state);
        this.electric = state.getBlock() instanceof GreenhouseControllerBlock controller && controller.isElectric();
        this.effects = new GreenhouseEffects(electric);
        final int capacity = electric ? Config.ELECTRIC_GREENHOUSE_ENERGY_BUFFER.get() : 0;
        // The internal storage must be able to spend its own FE; the capability
        // below hides extraction so other machines cannot drain the controller.
        this.energy = new EnergyStorage(capacity, capacity, capacity);
        this.energyCapability = new IEnergyStorage()
        {
            @Override
            public int receiveEnergy(int maxReceive, boolean simulate)
            {
                return energy.receiveEnergy(maxReceive, simulate);
            }

            @Override
            public int extractEnergy(int maxExtract, boolean simulate)
            {
                return 0;
            }

            @Override
            public int getEnergyStored()
            {
                return energy.getEnergyStored();
            }

            @Override
            public int getMaxEnergyStored()
            {
                return energy.getMaxEnergyStored();
            }

            @Override
            public boolean canExtract()
            {
                return false;
            }

            @Override
            public boolean canReceive()
            {
                return true;
            }
        };
    }

    public boolean isElectric()
    {
        return electric;
    }

    public IEnergyStorage getEnergyStorage()
    {
        return energyCapability;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, GreenhouseControllerBlockEntity controller)
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }
        controller.updateElectricPower(serverLevel);
        controller.updateTemperature(serverLevel);
        if (controller.valid && controller.area != null && serverLevel.getGameTime() % 100 == 0)
        {
            controller.fertilizerHazard = GreenhouseHazard.tick(serverLevel, controller.area);
        }
        else if (!controller.valid)
        {
            controller.fertilizerHazard = false;
        }
        if (controller.valid && serverLevel.getGameTime() % 20 == 0)
        {
            // Keep the client-side copy of the current greenhouse temperature
            // fresh so TFC crop/fruit-tree tooltips show the controlled value.
            serverLevel.sendBlockUpdated(controller.worldPosition, controller.getBlockState(), controller.getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!controller.scanRequested && serverLevel.getGameTime() < controller.nextScanTick)
        {
            return;
        }
        controller.scan(serverLevel);
    }

    public void requestScan()
    {
        scanRequested = true;
        nextScanTick = 0;
    }

    public void scanNowAndReport(Player player)
    {
        if (level instanceof ServerLevel serverLevel)
        {
            scan(serverLevel);
            player.displayClientMessage(getStatus(serverLevel), false);
        }
    }

    public void toggleMode(Player player)
    {
        if (electric)
        {
            return;
        }
        climate.setMode(climate.getMode() == GreenhouseClimate.Mode.HEAT
            ? GreenhouseClimate.Mode.COOL
            : GreenhouseClimate.Mode.HEAT);
        setChanged();
        if (level instanceof ServerLevel serverLevel)
        {
            player.displayClientMessage(Component.translatable(
                "message.vaporeora.greenhouse_controller.mode",
                Component.translatable(modeKey(climate.getMode()))
            ), true);
        }
    }

    /**
     * Pulls FE from adjacent energy storages and decides whether the advanced
     * electric effects are active this tick. Without enough FE the greenhouse
     * stops completely: its area is removed from the manager, so crop and
     * fruit-tree mixins see outdoor climate instead of the electric boost.
     */
    private void updateElectricPower(ServerLevel level)
    {
        if (!electric)
        {
            return;
        }
        if (!valid)
        {
            setPowered(level, false);
            return;
        }

        pullEnergyFromNeighbours(level);
        final int cost = Config.ELECTRIC_GREENHOUSE_ENERGY_PER_TICK.get();
        final boolean powered = energy.getEnergyStored() >= cost;
        if (powered)
        {
            energy.extractEnergy(cost, false);
        }
        setPowered(level, powered);
    }

    private void pullEnergyFromNeighbours(ServerLevel level)
    {
        final int capacity = energy.getMaxEnergyStored();
        for (Direction direction : Direction.values())
        {
            final int need = capacity - energy.getEnergyStored();
            if (need <= 0)
            {
                return;
            }
            final IEnergyStorage source = level.getCapability(
                Capabilities.EnergyStorage.BLOCK,
                worldPosition.relative(direction),
                direction.getOpposite()
            );
            if (source == null)
            {
                continue;
            }
            final int available = source.extractEnergy(need, true);
            if (available <= 0)
            {
                continue;
            }
            final int accepted = energy.receiveEnergy(available, false);
            if (accepted > 0)
            {
                source.extractEnergy(accepted, false);
            }
        }
    }

    private void setPowered(ServerLevel level, boolean powered)
    {
        final boolean changed = effects.isPowered() != powered;
        effects.setPowered(powered);
        if (area != null)
        {
            if (powered)
            {
                GreenhouseManager.get(level).register(area);
            }
            else
            {
                GreenhouseManager.get(level).unregister(worldPosition);
            }
        }
        if (changed)
        {
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void updateTemperature(ServerLevel level)
    {
        if (!valid)
        {
            return;
        }
        if (electric)
        {
            // Automatic constant temperature: no firebox, cold tank or mode
            // switching. Crop climate checks are bypassed separately.
            final float fixed = Config.ELECTRIC_GREENHOUSE_TEMPERATURE.get().floatValue();
            climate.initialize(fixed);
            climate.setCurrentTemperature(fixed);
            climate.setTargetTemperature(fixed);
            return;
        }
        final float worldTemperature = worldTemperature(level);
        climate.initialize(worldTemperature);

        final float buffer = Config.GREENHOUSE_DEFAULT_TEMPERATURE_BUFFER.get().floatValue();
        float target = climate.getMode() == GreenhouseClimate.Mode.HEAT
            ? worldTemperature + buffer
            : worldTemperature - buffer;

        if (level.getGameTime() - lastExternalHeatTick > 40L)
        {
            externalHeatActive = false;
            externalHeatConnected = false;
        }
        if (level.getGameTime() - lastExternalCoolTick > 40L)
        {
            externalCoolActive = false;
            externalCoolConnected = false;
        }
        if (climate.getMode() == GreenhouseClimate.Mode.HEAT && externalHeatActive)
        {
            target = Math.max(target, externalHeatTarget);
        }
        if (climate.getMode() == GreenhouseClimate.Mode.COOL && externalCoolActive)
        {
            target = Math.min(target, externalCoolTarget);
        }
        climate.setTarget(target, climate.getMode());

        float stepPerTick = (float) (Config.GREENHOUSE_TEMPERATURE_CHANGE_PER_SECOND.get() / 20.0);
        if (climate.getMode() == GreenhouseClimate.Mode.HEAT && externalHeatActive)
        {
            stepPerTick += (float) (Config.FIREBOX_HEAT_RATE_BONUS_PER_SECOND.get() / 20.0);
        }
        if (climate.getMode() == GreenhouseClimate.Mode.COOL && externalCoolActive)
        {
            stepPerTick += (float) (Config.COLD_TANK_COOL_RATE_BONUS_PER_SECOND.get() / 20.0);
        }
        climate.tick(stepPerTick);
    }

    private float worldTemperature(ServerLevel level)
    {
        return Climate.get(level).getInstantTemperature(
            level,
            worldPosition,
            Calendars.get(level).getCalendarTicks(),
            Calendars.get(level).getCalendarDaysInMonth()
        );
    }

    private void scan(ServerLevel level)
    {
        scanRequested = false;
        nextScanTick = level.getGameTime() + Math.max(20, Config.GREENHOUSE_RESCAN_INTERVAL.get());

        final GreenhouseShellScanner.ScanOutcome outcome = GreenhouseShellScanner.scan(level, worldPosition);
        if (!outcome.success())
        {
            valid = false;
            tier = 0;
            interiorSize = 0;
            material = null;
            failure = outcome.failure();
            failurePos = outcome.failurePos();
            area = null;
            effects.setPowered(false);
            GreenhouseManager.get(level).unregister(worldPosition);
            updateFormedState(level, false);
        }
        else
        {
            final GreenhouseShellScanner.Result result = outcome.result();
            valid = true;
            tier = result.tier();
            interiorSize = result.interior().size();
            material = result.material();
            failure = null;
            failurePos = null;
            climate.initialize(worldTemperature(level));
            area = new GreenhouseArea(
                worldPosition,
                result.box(),
                result.interior(),
                tier,
                material,
                climate,
                effects
            );
            if (!electric || effects.isPowered())
            {
                GreenhouseManager.get(level).register(area);
            }
            else
            {
                GreenhouseManager.get(level).unregister(worldPosition);
            }
            updateFormedState(level, true);
        }
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        setChanged();
    }

    private void updateFormedState(ServerLevel level, boolean formed)
    {
        final BlockState state = getBlockState();
        if (state.hasProperty(GreenhouseControllerBlock.FORMED)
            && state.getValue(GreenhouseControllerBlock.FORMED) != formed)
        {
            level.setBlock(worldPosition, state.setValue(GreenhouseControllerBlock.FORMED, formed), Block.UPDATE_CLIENTS);
        }
    }

    public Component getStatus(ServerLevel level)
    {
        if (electric)
        {
            return getElectricStatus(level);
        }
        if (!valid)
        {
            final MutableComponent status = Component.translatable("message.vaporeora.greenhouse_controller.invalid");
            if (failure != null)
            {
                final String pos = failurePos == null
                    ? "-"
                    : failurePos.getX() + ", " + failurePos.getY() + ", " + failurePos.getZ();
                status.append("\n").append(Component.translatable(failureKey(failure), pos));
            }
            return status;
        }

        final float worldTemperature = worldTemperature(level);
        final MutableComponent status = Component.translatable(
            "message.vaporeora.greenhouse_controller.valid",
            tier,
            material == null ? "?" : material.getDisplayName(),
            interiorSize,
            String.format("%.1f", climate.getCurrentTemperature()),
            String.format("%.1f", climate.getTargetTemperature()),
            Component.translatable(modeKey(climate.getMode())),
            String.format("%.1f", worldTemperature)
        );
        status.append("\n").append(Component.translatable(
            "message.vaporeora.greenhouse_controller.interfaces",
            externalHeatConnected
                ? Component.translatable("message.vaporeora.greenhouse_controller.firebox_active",
                    String.format("%.1f", externalHeatTarget))
                : Component.translatable("message.vaporeora.greenhouse_controller.not_connected"),
            externalCoolConnected
                ? Component.translatable("message.vaporeora.greenhouse_controller.cold_tank_active",
                    String.format("%.1f", externalCoolTarget))
                : Component.translatable("message.vaporeora.greenhouse_controller.not_connected")
        ));
        if (fertilizerHazard)
        {
            status.append("\n").append(Component.translatable(
                "message.vaporeora.greenhouse_controller.fertilizer_hazard"));
        }
        return status;
    }

    private Component getElectricStatus(ServerLevel level)
    {
        if (!valid)
        {
            final MutableComponent status = Component.translatable("message.vaporeora.greenhouse_controller.invalid");
            if (failure != null)
            {
                final String pos = failurePos == null
                    ? "-"
                    : failurePos.getX() + ", " + failurePos.getY() + ", " + failurePos.getZ();
                status.append("\n").append(Component.translatable(failureKey(failure), pos));
            }
            return status;
        }

        final MutableComponent status = Component.translatable(
            "message.vaporeora.electric_greenhouse_controller.valid",
            tier,
            material == null ? "?" : material.getDisplayName(),
            interiorSize,
            effects.isPowered()
                ? Component.translatable("message.vaporeora.electric_greenhouse_controller.online")
                : Component.translatable("message.vaporeora.electric_greenhouse_controller.offline")
        );
        status.append("\n").append(Component.translatable(
            "message.vaporeora.electric_greenhouse_controller.energy",
            energy.getEnergyStored(),
            energy.getMaxEnergyStored(),
            Config.ELECTRIC_GREENHOUSE_ENERGY_PER_TICK.get()
        ));
        status.append("\n").append(Component.translatable(
            "message.vaporeora.electric_greenhouse_controller.effects",
            String.format("%.2f", Config.ELECTRIC_GREENHOUSE_GROWTH_MULTIPLIER.get()),
            String.format("%.2f", Config.ELECTRIC_GREENHOUSE_YIELD_MULTIPLIER.get())
        ));
        return status;
    }

    private static String modeKey(GreenhouseClimate.Mode mode)
    {
        return mode == GreenhouseClimate.Mode.HEAT
            ? "message.vaporeora.greenhouse_controller.mode.heat"
            : "message.vaporeora.greenhouse_controller.mode.cool";
    }

    private static String failureKey(GreenhouseShellScanner.Failure failure)
    {
        return switch (failure)
        {
            case OUT_OF_BOUNDS -> "message.vaporeora.greenhouse_controller.invalid.out_of_bounds";
            case UNKNOWN_MATERIAL -> "message.vaporeora.greenhouse_controller.invalid.unknown_material";
            case MIXED_MATERIAL -> "message.vaporeora.greenhouse_controller.invalid.mixed_material";
            case SECOND_CONTROLLER -> "message.vaporeora.greenhouse_controller.invalid.second_controller";
            case TOO_LARGE -> "message.vaporeora.greenhouse_controller.invalid.too_large";
            case NO_MATERIAL -> "message.vaporeora.greenhouse_controller.invalid.no_material";
        };
    }

    public boolean isValid()
    {
        return valid;
    }

    public int getTier()
    {
        return tier;
    }

    public int getInteriorSize()
    {
        return interiorSize;
    }

    public GreenhouseMaterial getMaterial()
    {
        return material;
    }

    public GreenhouseClimate getClimate()
    {
        return climate;
    }

    /**
     * Called by a connected firebox every tick. {@code active} is true when the
     * firebox currently has heat in its buffer and can supply it.
     */
    public void setExternalHeat(float target, boolean active)
    {
        if (electric)
        {
            return;
        }
        this.externalHeatTarget = target;
        this.externalHeatActive = active;
        this.externalHeatConnected = true;
        this.lastExternalHeatTick = level != null ? level.getGameTime() : 0L;
    }

    /**
     * Called by a connected cold tank every tick. {@code active} is true when
     * the tank currently has cold/ice water and can cool.
     */
    public void setExternalCool(float target, boolean active)
    {
        if (electric)
        {
            return;
        }
        this.externalCoolTarget = target;
        this.externalCoolActive = active;
        this.externalCoolConnected = true;
        this.lastExternalCoolTick = level != null ? level.getGameTime() : 0L;
    }

    @Override
    public void setLevel(Level level)
    {
        super.setLevel(level);
        if (level != null && level.isClientSide && pendingClientInterior != null)
        {
            registerClientArea(pendingClientInterior);
            pendingClientInterior = null;
        }
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        scanRequested = true;
    }

    private void registerClientArea(long[] data)
    {
        if (level == null || !level.isClientSide)
        {
            return;
        }
        final LongOpenHashSet interior = new LongOpenHashSet(data.length);
        for (long value : data)
        {
            interior.add(value);
        }
        area = new GreenhouseArea(
            worldPosition,
            new BoundingBox(worldPosition).inflatedBy(15),
            interior,
            tier,
            material,
            climate,
            effects
        );
        if (!electric || effects.isPowered())
        {
            GreenhouseManager.get(level).register(area);
        }
        else
        {
            GreenhouseManager.get(level).unregister(worldPosition);
        }
    }

    @Override
    public void setRemoved()
    {
        if (level != null)
        {
            GreenhouseManager.get(level).unregister(worldPosition);
        }
        super.setRemoved();
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket()
    {
        // BlockEntity's default is null, so without this the periodic
        // sendBlockUpdated call would never reach the client and the client
        // greenhouse cache would stay empty.
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries)
    {
        final CompoundTag tag = new CompoundTag();
        tag.putBoolean("Valid", valid);
        tag.putInt("Tier", tier);
        tag.putInt("InteriorSize", interiorSize);
        tag.putString("Material", material == null ? "" : material.name());
        tag.putString("ClimateMode", climate.getMode().name());
        tag.putBoolean("ClimateInitialized", climate.isInitialized());
        tag.putFloat("CurrentTemperature", climate.getCurrentTemperature());
        tag.putFloat("TargetTemperature", climate.getTargetTemperature());
        tag.putBoolean("Electric", electric);
        tag.putBoolean("Powered", effects.isPowered());
        tag.putInt("Energy", energy.getEnergyStored());
        if (area != null)
        {
            tag.putLongArray("Interior", area.interior().toLongArray());
        }
        return tag;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Valid", valid);
        tag.putInt("Tier", tier);
        tag.putInt("InteriorSize", interiorSize);
        tag.putString("Material", material == null ? "" : material.name());
        tag.putString("ClimateMode", climate.getMode().name());
        tag.putBoolean("ClimateInitialized", climate.isInitialized());
        tag.putFloat("CurrentTemperature", climate.getCurrentTemperature());
        tag.putFloat("TargetTemperature", climate.getTargetTemperature());
        tag.putBoolean("Electric", electric);
        tag.putBoolean("Powered", effects.isPowered());
        tag.putInt("Energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        valid = tag.getBoolean("Valid");
        tier = tag.getInt("Tier");
        interiorSize = tag.getInt("InteriorSize");
        material = GreenhouseMaterial.byName(tag.getString("Material"));
        try
        {
            climate.setMode(GreenhouseClimate.Mode.valueOf(tag.getString("ClimateMode")));
        }
        catch (IllegalArgumentException ignored)
        {
            climate.setMode(GreenhouseClimate.Mode.HEAT);
        }
        if (tag.getBoolean("ClimateInitialized"))
        {
            climate.setCurrentTemperature(tag.getFloat("CurrentTemperature"));
        }
        climate.setTargetTemperature(tag.getFloat("TargetTemperature"));
        effects.setPowered(!electric || tag.getBoolean("Powered"));
        if (electric && tag.contains("Energy"))
        {
            energy.receiveEnergy(tag.getInt("Energy"), false);
        }

        if (tag.contains("Interior"))
        {
            final long[] data = tag.getLongArray("Interior");
            if (level == null)
            {
                pendingClientInterior = data;
            }
            else if (level.isClientSide)
            {
                registerClientArea(data);
            }
        }
        else
        {
            pendingClientInterior = null;
            if (level != null && level.isClientSide)
            {
                area = null;
                GreenhouseManager.get(level).unregister(worldPosition);
            }
        }
        scanRequested = true;
    }
}
