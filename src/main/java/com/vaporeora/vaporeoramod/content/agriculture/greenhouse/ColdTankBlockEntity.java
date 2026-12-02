package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/**
 * Cold water / ice water cold tank.
 *
 * <p>Consumes 10 mB / 30 seconds while cooling and recovers 85% of the
 * consumed volume as normal water. Must be placed outside the greenhouse and
 * connected through a greenhouse port.</p>
 */
public class ColdTankBlockEntity extends BlockEntity implements MenuProvider
{
    private final FluidTank inputTank = new FluidTank(Config.COLD_TANK_INPUT_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return isColdWater(stack.getFluid()) || isIceWater(stack.getFluid());
        }

        @Override
        protected void onContentsChanged()
        {
            ColdTankBlockEntity.this.setChanged();
        }
    };

    private final FluidTank outputTank = new FluidTank(Config.COLD_TANK_OUTPUT_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return stack.getFluid().isSame(Fluids.WATER);
        }

        @Override
        protected void onContentsChanged()
        {
            ColdTankBlockEntity.this.setChanged();
        }
    };

    private float targetTemperature = Config.COLD_TANK_DEFAULT_TARGET.get();
    private float animalTargetTemperature = 5;
    private float coldBuffer;
    private double inputAccumulator;
    private double recoveryAccumulator;
    private boolean active;
    private boolean charging;
    private boolean outputting;
    private boolean connected;
    private long lastAnimalCoolingTick = Long.MIN_VALUE;
    private ColdTankStatus status = ColdTankStatus.NO_PORT;
    @Nullable
    private BlockPos controllerPos;

    public ColdTankBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.COLD_TANK.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ColdTankBlockEntity tank)
    {
        if (level instanceof ServerLevel serverLevel)
        {
            tank.tick(serverLevel);
        }
    }

    private void tick(ServerLevel level)
    {
        if (level.getGameTime() % 20 == 0 || controllerPos == null)
        {
            refreshController(level);
        }

        final GreenhouseControllerBlockEntity controller = currentController(level);
        if (controller == null)
        {
            clearExternalCool(level);
            if (GreenhousePortConnection.isInside(level, worldPosition))
            {
                setStatus(ColdTankStatus.DEVICE_INSIDE);
                setActive(level, false);
            }
            else if (GreenhousePortConnection.hasPort(level, worldPosition))
            {
                setStatus(ColdTankStatus.NO_CONTROLLER);
                setActive(level, false);
            }
            else
            {
                tickAnimalCooling(level);
            }
            syncIfNeeded(level);
            return;
        }
        lastAnimalCoolingTick = Long.MIN_VALUE;
        if (!controller.isValid())
        {
            setStatus(ColdTankStatus.INVALID_GREENHOUSE);
            setActive(level, false);
            clearExternalCool(level);
            syncIfNeeded(level);
            return;
        }
        if (controller.isElectric())
        {
            setStatus(ColdTankStatus.ELECTRIC_GREENHOUSE);
            setActive(level, false);
            clearExternalCool(level);
            syncIfNeeded(level);
            return;
        }
        if (controller.getClimate().getMode() != GreenhouseClimate.Mode.COOL)
        {
            setStatus(ColdTankStatus.WRONG_MODE);
            setActive(level, false);
            clearExternalCool(level);
            syncIfNeeded(level);
            return;
        }

        final float currentTemperature = controller.getClimate().getCurrentTemperature();
        final float target = clampedTarget();
        final int bufferCapacity = Config.COLD_TANK_BUFFER_CAPACITY.get();
        final float passiveWarming = (float) (Config.COLD_TANK_PASSIVE_WARMING_PER_SECOND.get() / 20.0);
        coldBuffer = Math.max(0f, coldBuffer - passiveWarming);

        // Output phase: the buffer must be full first. While outputting, no
        // liquid is consumed; the stored cold is spent.
        if (outputting)
        {
            if (currentTemperature <= target)
            {
                outputting = false;
                setActive(level, false);
                setStatus(ColdTankStatus.IDLE_TARGET);
                controller.setExternalCool(target, canHold());
                syncIfNeeded(level);
                return;
            }
            if (coldBuffer <= 0f)
            {
                outputting = false;
                setActive(level, false);
                setStatus(ColdTankStatus.WAITING);
                controller.setExternalCool(target, false);
                syncIfNeeded(level);
                return;
            }
            final float difference = Math.max(0f, currentTemperature - target);
            final float coolingDraw = (float) ((Config.COLD_TANK_COOLING_DRAW_BASE_PER_SECOND.get()
                + Config.COLD_TANK_COOLING_DRAW_PER_DEGREE_PER_SECOND.get() * difference) / 20.0);
            coldBuffer = Math.max(0f, coldBuffer - coolingDraw);
            setActive(level, true);
            setStatus(ColdTankStatus.COOLING);
            controller.setExternalCool(target, true);
            syncIfNeeded(level);
            return;
        }

        // Charging phase: fill the cold buffer to full before cooling.
        if (charging)
        {
            if (coldBuffer >= bufferCapacity - 0.5f)
            {
                charging = false;
                setActive(level, false);
                if (currentTemperature > target)
                {
                    outputting = true;
                    setActive(level, true);
                    setStatus(ColdTankStatus.COOLING);
                    controller.setExternalCool(target, true);
                }
                else
                {
                    setStatus(ColdTankStatus.IDLE_TARGET);
                    controller.setExternalCool(target, canHold());
                }
                syncIfNeeded(level);
                return;
            }
            if (inputTank.getFluidAmount() <= 0)
            {
                charging = false;
                setActive(level, false);
                setStatus(ColdTankStatus.NO_FLUID);
                controller.setExternalCool(target, false);
                syncIfNeeded(level);
                return;
            }
            if (outputTank.getFluidAmount() >= outputTank.getCapacity())
            {
                charging = false;
                setActive(level, false);
                setStatus(ColdTankStatus.OUTPUT_FULL);
                controller.setExternalCool(target, false);
                syncIfNeeded(level);
                return;
            }
            consume(true);
            setActive(level, true);
            setStatus(ColdTankStatus.CHARGING);
            controller.setExternalCool(target, false);
            syncIfNeeded(level);
            return;
        }

        // Idle: decide whether to charge, output, or wait.
        setActive(level, false);
        controller.setExternalCool(target, false);
        if (currentTemperature <= target)
        {
            setStatus(ColdTankStatus.IDLE_TARGET);
            controller.setExternalCool(target, canHold());
        }
        else if (coldBuffer >= bufferCapacity - 0.5f)
        {
            outputting = true;
            setActive(level, true);
            setStatus(ColdTankStatus.COOLING);
            controller.setExternalCool(target, true);
        }
        else if (coldBuffer <= 0f)
        {
            if (currentTemperature >= target + 1f)
            {
                if (!canCharge())
                {
                    setStatus(missingResourceStatus());
                }
                else
                {
                    charging = true;
                    setStatus(ColdTankStatus.CHARGING);
                }
            }
            else
            {
                setStatus(ColdTankStatus.WAITING);
            }
        }
        else
        {
            // Partial buffer: top it up first, then output.
            if (!canCharge())
            {
                setStatus(missingResourceStatus());
            }
            else
            {
                charging = true;
                setStatus(ColdTankStatus.CHARGING);
            }
        }
        syncIfNeeded(level);
    }

    private boolean canCharge()
    {
        return inputTank.getFluidAmount() > 0
            && outputTank.getFluidAmount() < outputTank.getCapacity();
    }

    private boolean canHold()
    {
        return coldBuffer > 0f && canCharge();
    }

    private ColdTankStatus missingResourceStatus()
    {
        return inputTank.getFluidAmount() <= 0
            ? ColdTankStatus.NO_FLUID
            : ColdTankStatus.OUTPUT_FULL;
    }

    private void tickAnimalCooling(ServerLevel level)
    {
        charging = false;
        outputting = false;
        final boolean hasIceWater = inputKind() == 2;
        final boolean hasOutputSpace = outputTank.getFluidAmount() < outputTank.getCapacity();
        final boolean running = hasIceWater && hasOutputSpace && Config.COLD_TANK_CONSUMPTION_MB_PER_30_SECONDS.get() > 0;
        if (running)
        {
            consume(false);
            lastAnimalCoolingTick = level.getGameTime();
        }
        setStatus(!hasIceWater ? ColdTankStatus.ANIMAL_NEEDS_ICE
            : !hasOutputSpace ? ColdTankStatus.ANIMAL_OUTPUT_FULL
            : running ? ColdTankStatus.ANIMAL_COOLING : ColdTankStatus.ANIMAL_IDLE);
        setActive(level, running);
    }

    public boolean suppliesAnimalCooling(ServerLevel level)
    {
        return !isRemoved() && status == ColdTankStatus.ANIMAL_COOLING
            && lastAnimalCoolingTick >= level.getGameTime() - 1 && inputKind() == 2
            && outputTank.getFluidAmount() < outputTank.getCapacity();
    }

    private void consume(boolean chargeBuffer)
    {
        final double perTick = Config.COLD_TANK_CONSUMPTION_MB_PER_30_SECONDS.get() / 600.0;
        if (perTick <= 0)
        {
            return;
        }
        inputAccumulator += perTick;
        final int whole = (int) inputAccumulator;
        if (whole <= 0)
        {
            return;
        }
        inputAccumulator -= whole;

        final FluidStack drained = inputTank.drain(whole, IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty())
        {
            return;
        }
        if (chargeBuffer)
        {
            coldBuffer = Math.min(Config.COLD_TANK_BUFFER_CAPACITY.get(),
                coldBuffer + (float) (drained.getAmount() * Config.COLD_TANK_COLD_PER_MB.get()));
        }
        recoveryAccumulator += drained.getAmount() * Config.COLD_TANK_RECOVERY_RATE.get();
        final int recovered = (int) recoveryAccumulator;
        if (recovered > 0)
        {
            final int accepted = outputTank.fill(
                new FluidStack(Fluids.WATER, recovered), IFluidHandler.FluidAction.EXECUTE);
            recoveryAccumulator -= accepted;
        }
    }

    private void refreshController(ServerLevel level)
    {
        final GreenhouseControllerBlockEntity controller =
            GreenhousePortConnection.findController(level, worldPosition);
        connected = controller != null;
        if (controller != null)
        {
            controllerPos = controller.getBlockPos();
        }
        else
        {
            clearExternalCool(level);
            controllerPos = null;
        }
    }

    @Nullable
    private GreenhouseControllerBlockEntity currentController(ServerLevel level)
    {
        if (controllerPos == null)
        {
            return null;
        }
        return level.getBlockEntity(controllerPos) instanceof GreenhouseControllerBlockEntity controller
            ? controller
            : null;
    }

    private void clearExternalCool(ServerLevel level)
    {
        if (controllerPos != null
            && level.getBlockEntity(controllerPos) instanceof GreenhouseControllerBlockEntity controller)
        {
            controller.setExternalCool(0f, false);
        }
    }

    private void setStatus(ColdTankStatus status)
    {
        if (this.status != status)
        {
            this.status = status;
            setChanged();
        }
    }

    private void setActive(ServerLevel level, boolean active)
    {
        if (this.active == active)
        {
            return;
        }
        this.active = active;
        final BlockState state = getBlockState();
        if (state.hasProperty(ColdTankBlock.ACTIVE))
        {
            level.setBlock(worldPosition, state.setValue(ColdTankBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
        setChanged();
    }

    private void syncIfNeeded(ServerLevel level)
    {
        if (level.getGameTime() % 20 == 0)
        {
            setChanged();
        }
    }

    public FluidTank getInputTank()
    {
        return inputTank;
    }

    public FluidTank getOutputTank()
    {
        return outputTank;
    }

    public void markChanged()
    {
        setChanged();
    }

    public ColdTankStatus getStatus()
    {
        return status;
    }

    public boolean isActive()
    {
        return active;
    }

    public float getColdBuffer()
    {
        return coldBuffer;
    }

    public int getColdBufferPermille()
    {
        final int capacity = Config.COLD_TANK_BUFFER_CAPACITY.get();
        return capacity <= 0 ? 0 : Math.min(1000, Math.max(0, Math.round(coldBuffer * 1000f / capacity)));
    }

    public boolean isConnected()
    {
        return connected;
    }

    public float getTargetTemperature()
    {
        return status.animalMode() ? getAnimalTargetTemperature() : clampedTarget();
    }

    public float getAnimalTargetTemperature()
    {
        final int min = Config.COLD_TANK_ICE_WATER_MIN.get();
        final int max = Config.COLD_TANK_TARGET_MAX.get();
        return Mth.clamp(animalTargetTemperature, Math.min(min, max), Math.max(min, max));
    }

    public float clampedTarget()
    {
        final int min = inputKind() == 2
            ? Config.COLD_TANK_ICE_WATER_MIN.get()
            : Config.COLD_TANK_COLD_WATER_MIN.get();
        final int max = Config.COLD_TANK_TARGET_MAX.get();
        final int low = Math.min(min, max);
        final int high = Math.max(min, max);
        return Mth.clamp(targetTemperature, low, high);
    }

    public void adjustTarget(int delta)
    {
        if (status.animalMode())
        {
            animalTargetTemperature = getAnimalTargetTemperature() + delta;
            animalTargetTemperature = getAnimalTargetTemperature();
            setChanged();
            return;
        }
        final int min = Math.min(Config.COLD_TANK_ICE_WATER_MIN.get(), Config.COLD_TANK_COLD_WATER_MIN.get());
        final int max = Config.COLD_TANK_TARGET_MAX.get();
        targetTemperature = Mth.clamp(targetTemperature + delta, Math.min(min, max), Math.max(min, max));
        setChanged();
    }

    /**
     * 0 = empty, 1 = cold water, 2 = ice water.
     */
    public int inputKind()
    {
        final Fluid fluid = inputTank.getFluid().getFluid();
        if (isIceWater(fluid))
        {
            return 2;
        }
        if (isColdWater(fluid))
        {
            return 1;
        }
        return 0;
    }

    public float getCurrentGreenhouseTemperature()
    {
        if (level instanceof ServerLevel serverLevel)
        {
            final GreenhouseControllerBlockEntity controller = currentController(serverLevel);
            if (controller != null)
            {
                return controller.getClimate().getCurrentTemperature();
            }
        }
        return 0f;
    }

    public static boolean isColdWater(Fluid fluid)
    {
        return fluid.isSame(ModFluids.COLD_WATER_SOURCE.get());
    }

    public static boolean isIceWater(Fluid fluid)
    {
        return fluid.isSame(ModFluids.ICE_WATER_SOURCE.get());
    }

    public void dropContents()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        int input = inputTank.getFluidAmount();
        final int kind = inputKind();
        while (input >= 1000)
        {
            final ItemStack bucket = kind == 2
                ? new ItemStack(ModItems.ICE_WATER_BUCKET.get())
                : new ItemStack(ModItems.COLD_WATER_BUCKET.get());
            Block.popResource(level, worldPosition, bucket);
            input -= 1000;
        }
        int output = outputTank.getFluidAmount();
        while (output >= 1000)
        {
            Block.popResource(level, worldPosition, new ItemStack(Items.WATER_BUCKET));
            output -= 1000;
        }
    }

    @Override
    public void setRemoved()
    {
        if (level instanceof ServerLevel serverLevel)
        {
            clearExternalCool(serverLevel);
        }
        super.setRemoved();
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.cold_tank");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new ColdTankMenu(containerId, playerInventory, this);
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
        tag.putFloat("TargetTemperature", targetTemperature);
        tag.putFloat("AnimalTargetTemperature", animalTargetTemperature);
        tag.putFloat("ColdBuffer", coldBuffer);
        tag.putBoolean("Active", active);
        tag.putBoolean("Charging", charging);
        tag.putBoolean("Outputting", outputting);
        tag.putDouble("InputAccumulator", inputAccumulator);
        tag.putDouble("RecoveryAccumulator", recoveryAccumulator);
        tag.put("Input", inputTank.writeToNBT(registries, new CompoundTag()));
        tag.put("Output", outputTank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        targetTemperature = tag.contains("TargetTemperature")
            ? tag.getFloat("TargetTemperature")
            : Config.COLD_TANK_DEFAULT_TARGET.get();
        animalTargetTemperature = tag.contains("AnimalTargetTemperature") ? tag.getFloat("AnimalTargetTemperature") : 5;
        coldBuffer = Math.max(0f, tag.getFloat("ColdBuffer"));
        active = tag.getBoolean("Active");
        charging = tag.getBoolean("Charging");
        outputting = tag.getBoolean("Outputting");
        inputAccumulator = tag.getDouble("InputAccumulator");
        recoveryAccumulator = tag.getDouble("RecoveryAccumulator");
        inputTank.readFromNBT(registries, tag.getCompound("Input"));
        outputTank.readFromNBT(registries, tag.getCompound("Output"));
    }
}
