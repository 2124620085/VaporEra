package com.vaporeora.vaporeoramod.content.food.canning;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeatConsumer;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Heat-driven retort. The block itself no longer burns fuel: it receives heat
 * from a hot blast stove placed underneath (or any other heat source that
 * exposes TFC's block heat capability).
 *
 * <p>Water bath mode is open and hard-capped at 100°C. Pressure mode is sealed:
 * the temperature can follow the stove up to 200°C, and a pressure gauge rises
 * with temperature. 121–180°C is the normal safe range; 180–200°C overdrives
 * the batch but builds pressure. A relief valve in slot 9 holds the pressure
 * safe up to 200°C at the cost of extra water. At 100% pressure the retort
 * bursts: cans are destroyed, nearby players are scalded, the valve is lost,
 * and the block remains but needs a cooldown.</p>
 */
public class RetortBlockEntity extends BlockEntity implements IHeatConsumer, MenuProvider
{
    public static final int CAN_SLOTS = 9;
    public static final int VALVE_SLOT = 9;
    public static final int SLOTS = 10;
    public static final int SLOT_LIMIT = 1;
    public static final int BATCH_TIME = 6000;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOTS)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return SLOT_LIMIT;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate)
        {
            if (slot < CAN_SLOTS && areCansLocked())
            {
                return stack;
            }
            return super.insertItem(slot, stack, simulate);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate)
        {
            if (slot < CAN_SLOTS && areCansLocked())
            {
                return ItemStack.EMPTY;
            }
            return super.extractItem(slot, amount, simulate);
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            if (slot < CAN_SLOTS && areCansLocked())
            {
                return false;
            }
            return slot == VALVE_SLOT ? isReliefValve(stack) : isValidCan(stack);
        }

        @Override
        public void deserializeNBT(HolderLookup.Provider provider, CompoundTag nbt)
        {
            // Older retorts saved only nine can slots. Force the handler size
            // to the new ten-slot layout so existing worlds gain the valve
            // slot without losing their stored cans.
            final CompoundTag copy = nbt.copy();
            copy.putInt("Size", SLOTS);
            super.deserializeNBT(provider, copy);
        }
    };

    private final FluidTank waterTank = new FluidTank(Config.RETORT_WATER_CAPACITY.get())
    {
        @Override
        public boolean isFluidValid(FluidStack stack)
        {
            return Helpers.isFluid(stack.getFluid(), TFCTags.Fluids.ANY_FRESH_WATER);
        }

        @Override
        protected void onContentsChanged()
        {
            RetortBlockEntity.this.setChanged();
        }
    };

    private int progress;
    private float progressAccumulator;
    private boolean pressure;
    private boolean running;
    private boolean finished;
    private float temperature;
    private float externalTemperature;
    private int heatStabilityTicks;
    private double waterAccumulator;
    private float pressureValue;
    private boolean venting;
    private int pressureBand;
    private int cooldownTicks;

    public RetortBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.RETORT.get(), pos, state);
    }

    public static boolean isValidCan(ItemStack stack)
    {
        if (!(stack.getItem() instanceof CanItem))
        {
            return false;
        }
        final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
        return data != null && !data.isEmpty()
            && !data.permanent()
            && data.spoilage() == Spoilage.NONE
            && CanningHelper.hasRequiredPackingLiquid(data.food(), data.liquid());
    }

    public static boolean isReliefValve(ItemStack stack)
    {
        return !stack.isEmpty() && stack.is(ModItems.PRESSURE_RELIEF_VALVE.get());
    }

    public boolean hasReliefValve()
    {
        return isReliefValve(inventory.getStackInSlot(VALVE_SLOT));
    }

    public boolean insertCan(ItemStack stack, Player player)
    {
        if (running || finished)
        {
            message(player, "message.vaporeora.retort.busy");
            return false;
        }
        if (!isValidCan(stack))
        {
            final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
            if (data != null && !data.isEmpty()
                && !CanningHelper.hasRequiredPackingLiquid(data.food(), data.liquid()))
            {
                message(player, "message.vaporeora.retort.dry_pack");
            }
            else
            {
                message(player, "message.vaporeora.retort.invalid");
            }
            return false;
        }
        final int slot = firstEmptySlot();
        if (slot < 0)
        {
            message(player, "message.vaporeora.retort.full");
            return false;
        }

        inventory.setStackInSlot(slot, stack.copyWithCount(1));
        if (!player.getAbilities().instabuild)
        {
            stack.shrink(1);
        }
        message(player, "message.vaporeora.retort.inserted", countCans(), CAN_SLOTS);
        return true;
    }

    public void togglePressure(Player player)
    {
        if (running)
        {
            message(player, "message.vaporeora.retort.busy");
            return;
        }
        pressure = !pressure;
        setChanged();
        message(player, "message.vaporeora.retort.mode", modeName());
    }

    public boolean startBatch(Player player)
    {
        if (cooldownTicks > 0)
        {
            message(player, "message.vaporeora.retort.cooldown");
            return false;
        }
        if (running)
        {
            message(player, "message.vaporeora.retort.busy");
            return false;
        }
        if (finished)
        {
            message(player, "message.vaporeora.retort.extract_first");
            return false;
        }
        if (countCans() == 0)
        {
            message(player, "message.vaporeora.retort.empty");
            return false;
        }
        if (!pressure && hasFruitWithoutPreDried())
        {
            message(player, "message.vaporeora.retort.fruit_gate");
            return false;
        }
        if (waterTank.getFluidAmount() < waterPerBatch())
        {
            message(player, "message.vaporeora.retort.no_water", waterPerBatch());
            return false;
        }

        running = true;
        finished = false;
        progress = 0;
        progressAccumulator = 0;
        waterAccumulator = 0;
        pressureValue = 0f;
        pressureBand = 0;
        venting = false;
        setActive(true);
        setChanged();
        message(player, "message.vaporeora.retort.started", modeName());
        return true;
    }

    /** Starts without player feedback, for future automation. */
    public boolean startBatch()
    {
        if (cooldownTicks > 0 || running || finished || countCans() == 0
            || (!pressure && hasFruitWithoutPreDried())
            || waterTank.getFluidAmount() < waterPerBatch())
        {
            return false;
        }
        running = true;
        finished = false;
        progress = 0;
        progressAccumulator = 0;
        waterAccumulator = 0;
        pressureValue = 0f;
        pressureBand = 0;
        venting = false;
        setActive(true);
        setChanged();
        return true;
    }

    public void setPressure(boolean pressure)
    {
        this.pressure = pressure;
        setChanged();
    }

    public void extract(Player player)
    {
        int count = 0;
        for (int i = 0; i < CAN_SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty())
            {
                continue;
            }
            give(player, stack);
            inventory.setStackInSlot(i, ItemStack.EMPTY);
            count++;
        }
        running = false;
        finished = false;
        progress = 0;
        progressAccumulator = 0;
        pressureValue = 0f;
        pressureBand = 0;
        venting = false;
        setActive(false);
        setChanged();
        message(player, count > 0 ? "message.vaporeora.retort.extracted" : "message.vaporeora.retort.empty", count);
    }

    public void serverTick()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }

        // Keep the visual state in sync with the cooldown, including after a
        // chunk reload, so a burst retort always shows its damaged model.
        if (getBlockState().hasProperty(RetortBlock.BROKEN)
            && getBlockState().getValue(RetortBlock.BROKEN) != (cooldownTicks > 0))
        {
            setBroken(cooldownTicks > 0);
        }

        // The stove calls setTemperature() every tick. If it stops, decay the
        // external contribution instead of keeping an endless heat source.
        if (heatStabilityTicks > 0)
        {
            heatStabilityTicks--;
        }
        else
        {
            externalTemperature = Math.max(0f, externalTemperature
                - (float) Config.RETORT_COOL_RATE.get().doubleValue());
        }

        // Water bath is open and capped at 100°C. Pressure mode follows the
        // stove up to 220°C; a relief valve also caps the pot at its rated
        // 200°C, so the coarse stove valve steps cannot push it over the safe
        // line. Without the valve, 200–220°C is the runaway zone.
        final float pressureCap = hasReliefValve()
            ? Config.RETORT_RELIEF_MAX_TEMPERATURE.get().floatValue()
            : 220f;
        final float cap = pressure ? pressureCap : (waterTank.isEmpty() ? 200f : 100f);
        final float target = Math.min(externalTemperature, cap);
        final float heatRate = (float) Config.RETORT_HEAT_RATE.get().doubleValue();
        final float coolRate = (float) Config.RETORT_COOL_RATE.get().doubleValue();
        temperature = Math.max(0f, HeatCapability.adjustTempTowards(temperature, target, heatRate, coolRate));

        if (cooldownTicks > 0)
        {
            cooldownTicks--;
            if (cooldownTicks == 0)
            {
                setBroken(false);
            }
            pressureValue = Math.max(0f, pressureValue - pressureFallRate());
            venting = false;
            setActive(false);
            if (level.getGameTime() % 20 == 0)
            {
                setChanged();
            }
            return;
        }

        if (running)
        {
            updatePressure(serverLevel);
            if (pressureValue >= 100f)
            {
                explode(serverLevel);
                return;
            }

            if (!waterTank.isEmpty() && isAtTemperature())
            {
                final float speed = progressSpeed();
                progressAccumulator += speed;
                final int whole = (int) progressAccumulator;
                if (whole > 0)
                {
                    progressAccumulator -= whole;
                    progress += whole;
                    consumeWater(speed);
                }
                if (progress >= BATCH_TIME)
                {
                    finishBatch();
                    return;
                }
            }
            setActive(true);
        }
        else
        {
            pressureValue = Math.max(0f, pressureValue - pressureFallRate());
            pressureBand = 0;
            venting = false;
            setActive(false);
        }

        if (level.getGameTime() % 20 == 0)
        {
            setChanged();
        }
    }

    private void updatePressure(ServerLevel level)
    {
        if (!pressure)
        {
            pressureValue = Math.max(0f, pressureValue - pressureFallRate());
            pressureBand = 0;
            venting = false;
            return;
        }

        final float target = pressureTarget();
        if (pressureValue < target)
        {
            pressureValue = Math.min(target, pressureValue + pressureRiseRate());
        }
        else
        {
            pressureValue = Math.max(target, pressureValue - pressureFallRate());
        }

        venting = hasReliefValve()
            && temperature <= Config.RETORT_RELIEF_MAX_TEMPERATURE.get().floatValue()
            && pressureValue >= Config.RETORT_RELIEF_SAFE_PRESSURE.get() - 0.01f;

        updatePressureWarnings(level);

        if (venting)
        {
            if (level.getGameTime() % 10 == 0)
            {
                level.sendParticles(ParticleTypes.CLOUD,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 1.05, worldPosition.getZ() + 0.5,
                    3, 0.2, 0.1, 0.2, 0.01);
            }
            if (level.getGameTime() % 40 == 0)
            {
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.35f, 1.4f);
            }
        }
    }

    private void updatePressureWarnings(ServerLevel level)
    {
        final int warning = Config.RETORT_PRESSURE_WARNING.get();
        final int danger = Config.RETORT_PRESSURE_DANGER.get();
        if (pressureValue >= danger)
        {
            if (pressureBand < 2)
            {
                pressureBand = 2;
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.8f, 0.8f);
            }
        }
        else if (pressureValue >= warning)
        {
            if (pressureBand < 1)
            {
                pressureBand = 1;
                level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH,
                    SoundSource.BLOCKS, 0.5f, 1.3f);
            }
        }
        else
        {
            pressureBand = 0;
        }
    }

    private float pressureTarget()
    {
        if (!pressure || !running || temperature <= 100f)
        {
            return 0f;
        }

        final float target;
        final float overdriveStart = Config.RETORT_OVERDRIVE_START_TEMPERATURE.get().floatValue();
        final float overdriveMax = Config.RETORT_OVERDRIVE_MAX_TEMPERATURE.get().floatValue();
        if (temperature <= 121f)
        {
            target = (temperature - 100f) / 21f * 50f;
        }
        else if (temperature <= overdriveStart)
        {
            // 121°C = 50%, 180°C = 80%: the normal safe range stays yellow.
            target = 50f + (temperature - 121f) / Math.max(1f, overdriveStart - 121f) * 30f;
        }
        else
        {
            // Above 180°C the target keeps climbing past 100%, so without a
            // relief valve the retort will eventually burst; with the valve
            // it is clamped at the safe pressure up to its rated temperature.
            target = 80f + (temperature - overdriveStart)
                / Math.max(1f, overdriveMax - overdriveStart) * 30f;
        }

        if (hasReliefValve() && temperature <= Config.RETORT_RELIEF_MAX_TEMPERATURE.get().floatValue())
        {
            return Math.min(target, Config.RETORT_RELIEF_SAFE_PRESSURE.get());
        }
        return Math.max(0f, Math.min(100f, target));
    }

    private float progressSpeed()
    {
        final float start = Config.RETORT_OVERDRIVE_START_TEMPERATURE.get().floatValue();
        final float max = Config.RETORT_OVERDRIVE_MAX_TEMPERATURE.get().floatValue();
        if (temperature <= start)
        {
            return 1f;
        }
        final float t = Math.min(1f, (temperature - start) / Math.max(1f, max - start));
        return 1f + t * (Config.RETORT_OVERDRIVE_MAX_SPEED.get().floatValue() - 1f);
    }

    private float waterMultiplier()
    {
        float multiplier = 1f;
        if (temperature > 121f)
        {
            final float max = Config.RETORT_OVERDRIVE_MAX_TEMPERATURE.get().floatValue();
            final float t = Math.min(1f, (temperature - 121f) / Math.max(1f, max - 121f));
            multiplier += t * (Config.RETORT_HIGH_TEMP_WATER_MULTIPLIER.get().floatValue() - 1f);
        }
        if (venting)
        {
            multiplier += 0.25f;
        }
        return multiplier;
    }

    private void consumeWater(float speed)
    {
        waterAccumulator += waterPerBatch() * waterMultiplier() * speed / (double) BATCH_TIME;
        final int whole = (int) waterAccumulator;
        if (whole > 0)
        {
            waterAccumulator -= whole;
            waterTank.drain(whole, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    private float pressureRiseRate()
    {
        return (float) Config.RETORT_PRESSURE_RISE_PER_TICK.get().doubleValue();
    }

    private float pressureFallRate()
    {
        return (float) Config.RETORT_PRESSURE_FALL_PER_TICK.get().doubleValue();
    }

    private int waterPerBatch()
    {
        return pressure
            ? Config.RETORT_WATER_PER_PRESSURE_BATCH.get()
            : Config.RETORT_WATER_PER_BATCH.get();
    }

    private float requiredTemperature()
    {
        return pressure ? 121f : 100f;
    }

    public boolean isAtTemperature()
    {
        return temperature >= requiredTemperature() - 0.5f;
    }

    private void finishBatch()
    {
        for (int i = 0; i < CAN_SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty())
            {
                continue;
            }
            final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
            if (data == null || data.isEmpty())
            {
                continue;
            }

            // Water bath (100°C) only sterilizes high-acid cans; pressure
            // (121°C) sterilizes everything and adds vacuum.
            final boolean sterilized = pressure || data.acid() == AcidClass.HIGH;
            final boolean vacuum = pressure;
            final boolean permanent = sterilized && (data.acid() == AcidClass.HIGH || vacuum);

            stack.set(ModDataComponents.CAN_CONTENTS.get(), data.withProcess(sterilized, vacuum, permanent));
            if (sterilized)
            {
                FoodCapability.applyTrait(stack, ModFoodTraits.STERILIZED);
            }
            if (vacuum)
            {
                FoodCapability.applyTrait(stack, ModFoodTraits.VACUUM_SEALED);
            }
            if (permanent)
            {
                FoodCapability.setNonDecaying(stack);
            }
            else
            {
                FoodCapability.setInvisibleNonDecaying(stack);
            }
            inventory.setStackInSlot(i, stack);
        }

        running = false;
        finished = true;
        progress = 0;
        progressAccumulator = 0;
        pressureValue = 0f;
        pressureBand = 0;
        venting = false;
        setActive(false);
        setChanged();
        if (level != null)
        {
            level.playSound(null, worldPosition, SoundEvents.BREWING_STAND_BREW,
                SoundSource.BLOCKS, 0.7f, 1.0f);
        }
    }

    private void explode(ServerLevel level)
    {
        final int canCount = countCans();
        for (int i = 0; i < CAN_SLOTS; i++)
        {
            inventory.setStackInSlot(i, ItemStack.EMPTY);
        }
        // A small salvage: a couple of empty cans survive the burst.
        if (canCount > 0)
        {
            Block.popResource(level, worldPosition,
                new ItemStack(ModItems.EMPTY_CAN.get(), Math.min(2, canCount)));
        }

        // The relief valve is destroyed, not returned.
        inventory.setStackInSlot(VALVE_SLOT, ItemStack.EMPTY);

        running = false;
        finished = false;
        progress = 0;
        progressAccumulator = 0;
        pressureValue = 0f;
        pressureBand = 0;
        venting = false;
        cooldownTicks = Config.RETORT_EXPLOSION_COOLDOWN.get();
        setActive(false);
        setBroken(true);
        setChanged();

        final double x = worldPosition.getX() + 0.5;
        final double y = worldPosition.getY() + 1.0;
        final double z = worldPosition.getZ() + 0.5;
        level.sendParticles(ParticleTypes.CLOUD, x, y, z, 40, 1.5, 1.0, 1.5, 0.02);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 15, 1.0, 0.8, 1.0, 0.01);
        level.playSound(null, worldPosition, SoundEvents.GENERIC_EXPLODE.value(),
            SoundSource.BLOCKS, 1.0f, 0.8f);

        final double radius = Config.RETORT_EXPLOSION_RADIUS.get();
        final float damage = Config.RETORT_EXPLOSION_DAMAGE.get().floatValue();
        final double knockback = Config.RETORT_EXPLOSION_KNOCKBACK.get();
        for (Player player : level.getEntitiesOfClass(Player.class,
            new AABB(worldPosition).inflate(radius)))
        {
            if (player.isCreative() || player.isSpectator())
            {
                continue;
            }
            player.hurt(level.damageSources().hotFloor(), damage);
            final Vec3 away = player.position().subtract(Vec3.atCenterOf(worldPosition));
            if (away.lengthSqr() > 1.0E-4)
            {
                final Vec3 direction = away.normalize();
                player.push(direction.x * knockback, 0.35, direction.z * knockback);
                player.hurtMarked = true;
            }
            player.displayClientMessage(
                Component.translatable("message.vaporeora.retort.exploded"), true);
        }
    }

    private boolean hasFruitWithoutPreDried()
    {
        for (int i = 0; i < CAN_SLOTS; i++)
        {
            final ItemStack stack = inventory.getStackInSlot(i);
            if (stack.isEmpty())
            {
                continue;
            }
            final CanContents data = stack.get(ModDataComponents.CAN_CONTENTS.get());
            if (data != null && !data.isEmpty()
                && CanningHelper.categoryOf(data.food()) == CanCategory.FRUIT
                && !data.preDried())
            {
                return true;
            }
        }
        return false;
    }

    public int countCans()
    {
        int count = 0;
        for (int i = 0; i < CAN_SLOTS; i++)
        {
            if (!inventory.getStackInSlot(i).isEmpty())
            {
                count++;
            }
        }
        return count;
    }

    private int firstEmptySlot()
    {
        for (int i = 0; i < CAN_SLOTS; i++)
        {
            if (inventory.getStackInSlot(i).isEmpty())
            {
                return i;
            }
        }
        return -1;
    }

    private Component modeName()
    {
        return Component.translatable(pressure
            ? "message.vaporeora.retort.mode.pressure"
            : "message.vaporeora.retort.mode.water");
    }

    private void message(Player player, String key, Object... args)
    {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    private void give(Player player, ItemStack stack)
    {
        if (!player.getInventory().add(stack))
        {
            player.drop(stack, false);
        }
    }

    public void dropContents()
    {
        if (level == null)
        {
            return;
        }
        for (int slot = 0; slot < SLOTS; slot++)
        {
            final ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty())
            {
                Block.popResource(level, worldPosition, stack);
                inventory.setStackInSlot(slot, ItemStack.EMPTY);
            }
        }
        int water = waterTank.getFluidAmount();
        while (water >= 1000)
        {
            Block.popResource(level, worldPosition, new ItemStack(Items.WATER_BUCKET));
            water -= 1000;
        }
        setChanged();
    }

    private void setActive(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(RetortBlock.LIT) && state.getValue(RetortBlock.LIT) != active)
        {
            level.setBlock(worldPosition, state.setValue(RetortBlock.LIT, active), Block.UPDATE_CLIENTS);
        }
    }

    private void setBroken(boolean broken)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(RetortBlock.BROKEN) && state.getValue(RetortBlock.BROKEN) != broken)
        {
            level.setBlock(worldPosition, state.setValue(RetortBlock.BROKEN, broken), Block.UPDATE_ALL);
        }
    }

    // Heat consumer: the hot blast stove below pushes its thermal mass here.

    @Override
    public float getTemperature()
    {
        return temperature;
    }

    @Override
    public void setTemperature(float temperature)
    {
        externalTemperature = Math.max(0f, temperature);
        heatStabilityTicks = 5;
    }

    public float getExternalTemperature()
    {
        return externalTemperature;
    }

    public int getProgress()
    {
        return progress;
    }

    public int getMaxProgress()
    {
        return BATCH_TIME;
    }

    public boolean isPressure()
    {
        return pressure;
    }

    public boolean isRunning()
    {
        return running;
    }

    public boolean isFinished()
    {
        return finished;
    }

    public int getPressureValue()
    {
        return Math.max(0, Math.min(100, Math.round(pressureValue)));
    }

    public boolean isVenting()
    {
        return venting;
    }

    public int getCooldownTicks()
    {
        return cooldownTicks;
    }

    public FluidTank getWaterTank()
    {
        return waterTank;
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
    }

    /**
     * Cans stay sealed from the moment the batch starts until the player
     * presses the take-out button. Mirrors TFC's sealed large vessel: GUI
     * clicks, shift-clicks and item-handler access are all rejected.
     */
    public boolean areCansLocked()
    {
        return running || finished;
    }

    /**
     * Temperature used only to scale the GUI's 0–200°C bar. The screen never
     * prints this number, so the "no precise temperature text" rule still
     * holds; it is just a bar fill value.
     */
    public int getDisplayTemperature()
    {
        return Math.max(0, Math.min(200, Math.round(temperature)));
    }

    /** Coarse heat state for other callers; the GUI uses {@link #getDisplayTemperature()}. */
    public int getHeatOrdinal()
    {
        final @Nullable Heat heat = Heat.getHeat(temperature);
        return heat == null ? -1 : heat.ordinal();
    }

    public RetortStatus getStatus()
    {
        if (cooldownTicks > 0)
        {
            return RetortStatus.COOLDOWN;
        }
        if (running)
        {
            if (pressureValue >= Config.RETORT_PRESSURE_DANGER.get())
            {
                return RetortStatus.OVERPRESSURE;
            }
            if (waterTank.isEmpty())
            {
                return RetortStatus.NO_WATER;
            }
            if (!isAtTemperature())
            {
                return RetortStatus.TOO_COLD;
            }
            if (venting)
            {
                return RetortStatus.RELIEF_VENTING;
            }
            return RetortStatus.RUNNING;
        }
        if (finished)
        {
            return RetortStatus.FINISHED;
        }
        if (countCans() == 0)
        {
            return RetortStatus.EMPTY;
        }
        if (!pressure && hasFruitWithoutPreDried())
        {
            return RetortStatus.FRUIT_GATE;
        }
        return RetortStatus.READY;
    }

    public enum RetortStatus
    {
        EMPTY("gui.vaporeora.retort.status.empty"),
        READY("gui.vaporeora.retort.status.ready"),
        RUNNING("gui.vaporeora.retort.status.running"),
        TOO_COLD("gui.vaporeora.retort.status.too_cold"),
        NO_WATER("gui.vaporeora.retort.status.no_water"),
        FINISHED("gui.vaporeora.retort.status.finished"),
        FRUIT_GATE("gui.vaporeora.retort.status.fruit_gate"),
        OVERPRESSURE("gui.vaporeora.retort.status.overpressure"),
        RELIEF_VENTING("gui.vaporeora.retort.status.relief_venting"),
        COOLDOWN("gui.vaporeora.retort.status.cooldown");

        private final String translationKey;

        RetortStatus(String translationKey)
        {
            this.translationKey = translationKey;
        }

        public String translationKey()
        {
            return translationKey;
        }
    }

    @Override
    public Component getDisplayName()
    {
        return Component.translatable("block.vaporeora.retort");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new RetortMenu(containerId, playerInventory, this);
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
        tag.put("Water", waterTank.writeToNBT(registries, new CompoundTag()));
        tag.putInt("Progress", progress);
        tag.putFloat("ProgressAccumulator", progressAccumulator);
        tag.putBoolean("Pressure", pressure);
        tag.putBoolean("Running", running);
        tag.putBoolean("Finished", finished);
        tag.putFloat("Temperature", temperature);
        tag.putFloat("ExternalTemperature", externalTemperature);
        tag.putDouble("WaterAccumulator", waterAccumulator);
        tag.putFloat("PressureValue", pressureValue);
        tag.putInt("CooldownTicks", cooldownTicks);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
        if (tag.contains("Water"))
        {
            waterTank.readFromNBT(registries, tag.getCompound("Water"));
        }
        progress = Math.max(0, Math.min(BATCH_TIME, tag.getInt("Progress")));
        progressAccumulator = Math.max(0f, tag.getFloat("ProgressAccumulator"));
        pressure = tag.getBoolean("Pressure");
        running = tag.getBoolean("Running");
        finished = tag.getBoolean("Finished");
        temperature = Math.max(0f, tag.getFloat("Temperature"));
        externalTemperature = Math.max(0f, tag.getFloat("ExternalTemperature"));
        waterAccumulator = Math.max(0d, tag.getDouble("WaterAccumulator"));
        pressureValue = Math.max(0f, Math.min(100f, tag.getFloat("PressureValue")));
        cooldownTicks = Math.max(0, tag.getInt("CooldownTicks"));
    }
}
