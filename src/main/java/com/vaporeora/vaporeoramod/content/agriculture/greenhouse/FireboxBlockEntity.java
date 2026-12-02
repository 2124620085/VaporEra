package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import java.util.Locale;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.data.Fuel;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Fuel-fired greenhouse boiler.
 *
 * <p>The firebox burns TFC fuel into a heat buffer. The buffer supplies heat
 * to the connected greenhouse controller, loses heat passively, and is
 * refilled by fuel. Water is consumed while heating. A firebox restarts only
 * when the buffer is empty AND the greenhouse has dropped one degree below
 * its target, per the design.</p>
 */
public class FireboxBlockEntity extends BlockEntity implements MenuProvider
{
    public static final int SLOT_FUEL = 0;
    public static final int FUEL_LIMIT = 8;

    private final ItemStackHandler inventory = new ItemStackHandler(1)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return FUEL_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return isFuel(stack);
        }
    };

    private final FluidTank waterTank = new FluidTank(Config.FIREBOX_TANK_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return Helpers.isFluid(stack.getFluid(), TFCTags.Fluids.ANY_FRESH_WATER);
        }

        @Override
        protected void onContentsChanged()
        {
            FireboxBlockEntity.this.setChanged();
        }
    };

    private float targetTemperature = Config.FIREBOX_DEFAULT_TARGET.get();
    private float animalTargetTemperature = Config.FIREBOX_DEFAULT_TARGET.get();
    private float heatBuffer;
    private int burnTicks;
    private int burnDuration;
    private double waterAccumulator;
    private boolean lit;
    private boolean charging;
    private boolean outputting;
    private boolean connected;
    private long lastAnimalHeatingTick = Long.MIN_VALUE;
    private FireboxStatus status = FireboxStatus.NO_PORT;
    @Nullable
    private BlockPos controllerPos;

    public FireboxBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.FIREBOX.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, FireboxBlockEntity firebox)
    {
        if (level instanceof ServerLevel serverLevel)
        {
            firebox.tick(serverLevel);
        }
    }

    private void tick(ServerLevel level)
    {
        if (level.getGameTime() % 20 == 0 || controllerPos == null)
        {
            refreshController(level);
        }

        final float passiveLoss = (float) (Config.FIREBOX_PASSIVE_HEAT_LOSS_PER_SECOND.get() / 20.0);
        heatBuffer = Math.max(0f, heatBuffer - passiveLoss);

        final GreenhouseControllerBlockEntity controller = currentController(level);
        if (controller == null)
        {
            charging = false;
            outputting = false;
            clearExternalHeat(level);
            if (GreenhousePortConnection.isInside(level, worldPosition))
            {
                setStatus(FireboxStatus.DEVICE_INSIDE);
                setLit(level, false);
            }
            else if (GreenhousePortConnection.hasPort(level, worldPosition))
            {
                setStatus(FireboxStatus.NO_CONTROLLER);
                setLit(level, false);
            }
            else
            {
                tickAnimalHeating(level);
            }
            syncIfNeeded(level);
            return;
        }
        lastAnimalHeatingTick = Long.MIN_VALUE;
        if (!controller.isValid())
        {
            setStatus(FireboxStatus.INVALID_GREENHOUSE);
            charging = false;
            outputting = false;
            setLit(level, false);
            clearExternalHeat(level);
            syncIfNeeded(level);
            return;
        }
        if (controller.isElectric())
        {
            setStatus(FireboxStatus.ELECTRIC_GREENHOUSE);
            charging = false;
            outputting = false;
            setLit(level, false);
            clearExternalHeat(level);
            syncIfNeeded(level);
            return;
        }
        if (controller.getClimate().getMode() != GreenhouseClimate.Mode.HEAT)
        {
            setStatus(FireboxStatus.WRONG_MODE);
            charging = false;
            outputting = false;
            setLit(level, false);
            clearExternalHeat(level);
            syncIfNeeded(level);
            return;
        }

        final float currentTemperature = controller.getClimate().getCurrentTemperature();
        final float target = clampedTarget();
        final int capacity = Config.FIREBOX_HEAT_BUFFER_CAPACITY.get();

        // Output phase: the buffer must have been filled first. While
        // outputting, fuel is not burned; the stored heat is spent.
        if (outputting)
        {
            if (currentTemperature >= target)
            {
                outputting = false;
                setLit(level, false);
                setStatus(FireboxStatus.IDLE_TARGET);
                controller.setExternalHeat(target, false);
                syncIfNeeded(level);
                return;
            }
            if (heatBuffer <= 0f)
            {
                outputting = false;
                setLit(level, false);
                setStatus(FireboxStatus.WAITING);
                controller.setExternalHeat(target, false);
                syncIfNeeded(level);
                return;
            }
            final float difference = Math.max(0f, target - currentTemperature);
            final float draw = (float) ((Config.FIREBOX_HEATING_DRAW_BASE_PER_SECOND.get()
                + Config.FIREBOX_HEATING_DRAW_PER_DEGREE_PER_SECOND.get() * difference) / 20.0);
            heatBuffer = Math.max(0f, heatBuffer - draw);
            controller.setExternalHeat(target, true);
            setLit(level, false);
            setStatus(FireboxStatus.HEATING);
            syncIfNeeded(level);
            return;
        }

        // Charging phase: fill the buffer to full before any heat is sent to
        // the greenhouse. Fuel and water are consumed only here.
        if (charging)
        {
            if (heatBuffer >= capacity - 0.1f)
            {
                charging = false;
                setLit(level, false);
                if (currentTemperature < target)
                {
                    outputting = true;
                    setStatus(FireboxStatus.HEATING);
                    controller.setExternalHeat(target, true);
                }
                else
                {
                    setStatus(FireboxStatus.IDLE_TARGET);
                    controller.setExternalHeat(target, false);
                }
                syncIfNeeded(level);
                return;
            }
            if (waterTank.getFluidAmount() <= 0)
            {
                charging = false;
                setLit(level, false);
                setStatus(FireboxStatus.NO_WATER);
                controller.setExternalHeat(target, false);
                syncIfNeeded(level);
                return;
            }
            if (burnTicks <= 0 && !hasFuel())
            {
                charging = false;
                setLit(level, false);
                setStatus(FireboxStatus.NO_FUEL);
                controller.setExternalHeat(target, false);
                syncIfNeeded(level);
                return;
            }
            if (burnTicks <= 0)
            {
                consumeFuel();
            }
            if (burnTicks > 0)
            {
                burnTicks--;
                final float heatPerTick = (float) Config.FIREBOX_HEAT_PER_FUEL_TICK.get().doubleValue();
                heatBuffer = Math.min(capacity, heatBuffer + heatPerTick);
                consumeWater();
            }
            setLit(level, true);
            setStatus(FireboxStatus.CHARGING);
            controller.setExternalHeat(target, false);
            syncIfNeeded(level);
            return;
        }

        // Idle: decide whether to charge, output, or wait.
        setLit(level, false);
        controller.setExternalHeat(target, false);
        if (currentTemperature >= target)
        {
            setStatus(FireboxStatus.IDLE_TARGET);
        }
        else if (heatBuffer >= capacity - 0.1f)
        {
            outputting = true;
            setStatus(FireboxStatus.HEATING);
            controller.setExternalHeat(target, true);
        }
        else if (heatBuffer <= 0f)
        {
            if (currentTemperature <= target - 1f)
            {
                setStatus(canCharge() ? FireboxStatus.CHARGING : missingResourceStatus());
                charging = canCharge();
            }
            else
            {
                setStatus(FireboxStatus.WAITING);
            }
        }
        else
        {
            // Partial buffer: top it up first, then output.
            setStatus(canCharge() ? FireboxStatus.CHARGING : missingResourceStatus());
            charging = canCharge();
        }
        syncIfNeeded(level);
    }

    private boolean canCharge()
    {
        return waterTank.getFluidAmount() > 0 && hasFuel();
    }

    private void tickAnimalHeating(ServerLevel level)
    {
        if (!canCharge())
        {
            setStatus(waterTank.getFluidAmount() <= 0 ? FireboxStatus.ANIMAL_NO_WATER : FireboxStatus.ANIMAL_NO_FUEL);
            setLit(level, false);
            return;
        }
        if (burnTicks <= 0 && !consumeFuel())
        {
            setStatus(FireboxStatus.ANIMAL_NO_FUEL);
            setLit(level, false);
            return;
        }
        burnTicks--;
        consumeWater();
        lastAnimalHeatingTick = level.getGameTime();
        setStatus(FireboxStatus.ANIMAL_HEATING);
        setLit(level, true);
    }

    public boolean suppliesAnimalHeating(ServerLevel level)
    {
        return !isRemoved() && status == FireboxStatus.ANIMAL_HEATING
            && lastAnimalHeatingTick >= level.getGameTime() - 1 && waterTank.getFluidAmount() > 0;
    }

    private FireboxStatus missingResourceStatus()
    {
        return waterTank.getFluidAmount() <= 0 ? FireboxStatus.NO_WATER : FireboxStatus.NO_FUEL;
    }

    private void consumeWater()
    {
        final double perTick = Config.FIREBOX_WATER_MB_PER_30_SECONDS.get() / 600.0;
        if (perTick <= 0)
        {
            return;
        }
        waterAccumulator += perTick;
        final int whole = (int) waterAccumulator;
        if (whole > 0)
        {
            waterAccumulator -= whole;
            waterTank.drain(whole, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private void refreshController(ServerLevel level)
    {
        final GreenhouseControllerBlockEntity controller = GreenhousePortConnection.findController(level, worldPosition);
        connected = controller != null;
        if (controller != null)
        {
            controllerPos = controller.getBlockPos();
        }
        else
        {
            clearExternalHeat(level);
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

    private void clearExternalHeat(ServerLevel level)
    {
        if (controllerPos != null
            && level.getBlockEntity(controllerPos) instanceof GreenhouseControllerBlockEntity controller)
        {
            controller.setExternalHeat(0f, false);
        }
    }

    private boolean hasFuel()
    {
        return burnTicks > 0 || isFuel(inventory.getStackInSlot(SLOT_FUEL));
    }

    private boolean consumeFuel()
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_FUEL);
        final Fuel fuel = Fuel.get(stack);
        if (fuel == null)
        {
            return false;
        }
        stack.shrink(1);
        burnTicks = Math.max(1, (int) Math.round(fuel.duration() * Config.FIREBOX_FUEL_MULTIPLIER.get()));
        burnDuration = burnTicks;
        setChanged();
        return true;
    }

    public static boolean isFuel(ItemStack stack)
    {
        return !stack.isEmpty() && Fuel.get(stack) != null;
    }

    private float clampedTarget()
    {
        return clampTarget(targetTemperature);
    }

    private static float clampTarget(float target)
    {
        final int min = Config.FIREBOX_TARGET_MIN.get();
        final int max = Config.FIREBOX_TARGET_MAX.get();
        return Mth.clamp(target, Math.min(min, max), Math.max(min, max));
    }

    public void adjustTarget(int delta)
    {
        if (status.animalMode()) animalTargetTemperature = clampTarget(animalTargetTemperature + delta);
        else targetTemperature = clampTarget(targetTemperature + delta);
        setChanged();
    }

    private void setStatus(FireboxStatus status)
    {
        if (this.status != status)
        {
            this.status = status;
            setChanged();
        }
    }

    private void setLit(ServerLevel level, boolean lit)
    {
        if (this.lit == lit)
        {
            return;
        }
        this.lit = lit;
        final BlockState state = getBlockState();
        if (state.hasProperty(FireboxBlock.LIT))
        {
            level.setBlock(worldPosition, state.setValue(FireboxBlock.LIT, lit), Block.UPDATE_CLIENTS);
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

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    public FluidTank getWaterTank()
    {
        return waterTank;
    }

    public void markChanged()
    {
        setChanged();
    }

    public FireboxStatus getStatus()
    {
        return status;
    }

    public boolean isLit()
    {
        return lit;
    }

    public boolean isConnected()
    {
        return connected;
    }

    public float getHeatBuffer()
    {
        return heatBuffer;
    }

    public float getTargetTemperature()
    {
        return status.animalMode() ? getAnimalTargetTemperature() : clampedTarget();
    }

    public float getAnimalTargetTemperature()
    {
        return clampTarget(animalTargetTemperature);
    }

    public int getBurnPermille()
    {
        return burnDuration <= 0 ? 0 : Math.min(1000, Math.max(0, burnTicks * 1000 / burnDuration));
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

    public void dropContents()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        for (int slot = 0; slot < inventory.getSlots(); slot++)
        {
            Block.popResource(level, worldPosition, inventory.getStackInSlot(slot));
        }
        int water = waterTank.getFluidAmount();
        while (water >= 1000)
        {
            Block.popResource(level, worldPosition, new ItemStack(Items.WATER_BUCKET));
            water -= 1000;
        }
    }

    @Override
    public void setRemoved()
    {
        if (level instanceof ServerLevel serverLevel)
        {
            clearExternalHeat(serverLevel);
        }
        super.setRemoved();
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.firebox");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new FireboxMenu(containerId, playerInventory, this);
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
        tag.putFloat("HeatBuffer", heatBuffer);
        tag.putInt("BurnTicks", burnTicks);
        tag.putInt("BurnDuration", burnDuration);
        tag.putBoolean("Lit", lit);
        tag.putBoolean("Charging", charging);
        tag.putBoolean("Outputting", outputting);
        tag.putDouble("WaterAccumulator", waterAccumulator);
        tag.put("Fuel", inventory.serializeNBT(registries));
        tag.put("Water", waterTank.writeToNBT(registries, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        targetTemperature = tag.contains("TargetTemperature")
            ? tag.getFloat("TargetTemperature")
            : Config.FIREBOX_DEFAULT_TARGET.get();
        animalTargetTemperature = tag.contains("AnimalTargetTemperature")
            ? tag.getFloat("AnimalTargetTemperature") : Config.FIREBOX_DEFAULT_TARGET.get();
        heatBuffer = Math.max(0f, tag.getFloat("HeatBuffer"));
        burnTicks = Math.max(0, tag.getInt("BurnTicks"));
        burnDuration = Math.max(0, tag.getInt("BurnDuration"));
        lit = tag.getBoolean("Lit");
        charging = tag.getBoolean("Charging");
        outputting = tag.getBoolean("Outputting");
        waterAccumulator = tag.getDouble("WaterAccumulator");
        inventory.deserializeNBT(registries, tag.getCompound("Fuel"));
        waterTank.readFromNBT(registries, tag.getCompound("Water"));
    }
}
