package com.vaporeora.vaporeoramod.content.hotblast;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.hotair.HotAirSource;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.dries007.tfc.common.blockentities.BellowsBlockEntity;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.common.recipes.HeatingRecipe;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.data.FluidHeat;
import net.dries007.tfc.util.data.Fuel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Fuel-fired hot blast stove with a manual firebox valve and a melting trough.
 *
 * <p>The stove keeps a thermal mass temperature. The valve sets a target between
 * closed (0) and the burning fuel's own temperature. At full valve, bellows
 * temporarily raise the target to TFC's brilliant-white ceiling.</p>
 *
 * <p>The melting trough does not expose a temperature number. A metal item in
 * the trough is heated like TFC's crucible and its normal TFC heat tooltip
 * (colour / "hot", "bright red", ...) is the player's thermometer. When it
 * reaches its melting point, the item is consumed and the resulting molten
 * metal is intentionally destroyed (v1).</p>
 */
public class HotBlastStoveBlockEntity extends BlockEntity implements HotAirSource, MenuProvider
{
    public static final int SLOT_FUEL = 0;
    public static final int SLOT_MELT = 1;
    public static final int SLOTS = 2;
    public static final int FUEL_LIMIT = 8;
    public static final int VALVE_MAX = 20;

    private static final int AIR_CAP = extendAirDuration(BellowsBlockEntity.MAX_DEVICE_AIR_TICKS);
    private static final float HOT_AIR_TEMPERATURE = 600f;
    private static final float HIGH_AIR_TEMPERATURE = 900f;

    private final ItemStackHandler inventory = new ItemStackHandler(SLOTS)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            if (slot == SLOT_MELT)
            {
                meltProgress = 0;
            }
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return slot == SLOT_FUEL ? FUEL_LIMIT : Config.HOT_BLAST_STOVE_MELT_SLOT_LIMIT.get();
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return slot == SLOT_FUEL ? isFuel(stack) : isMeltable(stack);
        }
    };

    private boolean lit;
    private int burnTicks;
    private int burnDuration;
    private float burnTemperature;
    private int airTicks;
    private float temperature;
    private int valve = VALVE_MAX / 2;
    private int burnAccumulator;
    private int meltProgress;

    public HotBlastStoveBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.HOT_BLAST_STOVE.get(), pos, state);
    }

    public void serverTick()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }

        tickFuel();
        final float target = targetTemperature();
        // A low valve also heats more slowly, not just to a lower equilibrium.
        final float valveFactor = 0.25f + 0.75f * (valve / (float) VALVE_MAX);
        final float heatRate = (float) Config.HOT_BLAST_STOVE_HEAT_RATE.get().doubleValue() * valveFactor;
        final float coolRate = (float) Config.HOT_BLAST_STOVE_COOL_RATE.get().doubleValue();
        temperature = Math.max(0f, HeatCapability.adjustTempTowards(temperature, target, heatRate, coolRate));

        tickMelting(serverLevel);

        // The thermal mass heats whatever sits on top, including the retort,
        // crucibles and the Firmalife stovetop pot.
        HeatCapability.provideHeatTo(level, worldPosition.above(), Direction.DOWN, temperature);

        if (airTicks > 0)
        {
            airTicks--;
        }

        if (level.getGameTime() % 20 == 0)
        {
            setChanged();
        }
    }

    private void tickFuel()
    {
        if (!lit || valve <= 0)
        {
            return;
        }

        // A closed valve smoulders: no fuel is consumed and the stove cools.
        // Bellows force a full-open burn for their short duration.
        final int effectiveValve = airTicks > 0 ? VALVE_MAX : valve;
        burnAccumulator += effectiveValve;
        while (burnAccumulator >= VALVE_MAX)
        {
            burnAccumulator -= VALVE_MAX;
            if (burnTicks > 0)
            {
                burnTicks--;
            }
            else if (!consumeFuel())
            {
                burnAccumulator = 0;
                setLit(false);
                break;
            }
            else
            {
                burnTicks--;
            }
        }
    }

    private float targetTemperature()
    {
        if (!lit || valve <= 0)
        {
            return 0f;
        }
        final float fuelCap = Math.max(0f, burnTemperature);
        float target = fuelCap * (valve / (float) VALVE_MAX);
        if (airTicks > 0)
        {
            if (valve == VALVE_MAX)
            {
                return Heat.maxVisibleTemperature();
            }
            final float bonus = fuelCap
                * (float) Config.HOT_BLAST_STOVE_BELLOWS_BONUS_FRACTION.get().doubleValue();
            target = Math.min(fuelCap, target + bonus);
        }
        return target;
    }

    private void tickMelting(ServerLevel level)
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_MELT);
        if (stack.isEmpty())
        {
            meltProgress = 0;
            return;
        }

        final @Nullable IHeat heat = HeatCapability.get(stack);
        if (heat == null)
        {
            meltProgress = 0;
            return;
        }

        // Read first so TFC's passive cooling is applied to the stored timestamp.
        final float itemTemperature = heat.getTemperature();
        if (temperature > itemTemperature)
        {
            HeatCapability.addTemp(heat, temperature, 2f + temperature * 0.0025f);
        }

        final HeatingRecipe recipe = HeatingRecipe.getRecipe(stack);
        if (recipe == null || !isMetalFluid(recipe.assembleFluid(stack)))
        {
            meltProgress = 0;
            return;
        }

        if (!recipe.isValidTemperature(heat.getTemperature()))
        {
            meltProgress = Math.max(0, meltProgress - 1);
            return;
        }

        final int meltTime = Config.HOT_BLAST_STOVE_MELT_TIME.get();
        meltProgress++;
        if (meltProgress < meltTime)
        {
            return;
        }
        meltProgress = 0;

        // One item is melted. The recipe's fluid is intentionally destroyed:
        // v1's melting trough is a temperature-controlled melter, not a tank.
        final ItemStack outputItem = recipe.assembleItem(stack);
        if (!outputItem.isEmpty())
        {
            inventory.setStackInSlot(SLOT_MELT, outputItem);
        }
        else
        {
            stack.shrink(1);
            inventory.setStackInSlot(SLOT_MELT, stack.isEmpty() ? ItemStack.EMPTY : stack);
        }

        level.playSound(null, worldPosition, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.45f, 1.1f);
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE,
            worldPosition.getX() + 0.5, worldPosition.getY() + 0.85, worldPosition.getZ() + 0.5,
            6, 0.25, 0.1, 0.25, 0.01);
        setChanged();
    }

    public void intakeAir(int amount)
    {
        if (amount <= 0)
        {
            return;
        }
        airTicks = Math.min(AIR_CAP, airTicks + extendAirDuration(Math.min(amount, AIR_CAP)));
        setChanged();
    }

    private static int extendAirDuration(int ticks)
    {
        return ticks * 3 / 2;
    }

    public int getDeliveredAirTicks()
    {
        return lit && valve > 0 ? airTicks : 0;
    }

    public boolean ignite()
    {
        if (lit)
        {
            return false;
        }
        if (!consumeFuel())
        {
            return false;
        }
        setLit(true);
        setChanged();
        return true;
    }

    public boolean insertFuel(Player player, ItemStack held)
    {
        if (!isFuel(held))
        {
            return false;
        }
        final ItemStack fuel = inventory.getStackInSlot(SLOT_FUEL);
        if (!fuel.isEmpty() && !ItemStack.isSameItemSameComponents(fuel, held))
        {
            return false;
        }
        if (fuel.getCount() >= FUEL_LIMIT)
        {
            return false;
        }
        if (fuel.isEmpty())
        {
            inventory.setStackInSlot(SLOT_FUEL, held.copyWithCount(1));
        }
        else
        {
            fuel.grow(1);
        }
        if (!player.isCreative())
        {
            held.shrink(1);
        }
        setChanged();
        return true;
    }

    public boolean insertMelt(Player player, ItemStack held)
    {
        if (!isMeltable(held))
        {
            return false;
        }
        final ItemStack current = inventory.getStackInSlot(SLOT_MELT);
        final int limit = Config.HOT_BLAST_STOVE_MELT_SLOT_LIMIT.get();
        if (!current.isEmpty() && !ItemStack.isSameItemSameComponents(current, held))
        {
            return false;
        }
        if (current.getCount() >= limit)
        {
            return false;
        }
        if (current.isEmpty())
        {
            inventory.setStackInSlot(SLOT_MELT, held.copyWithCount(1));
        }
        else
        {
            current.grow(1);
        }
        if (!player.isCreative())
        {
            held.shrink(1);
        }
        setChanged();
        return true;
    }

    public Component getStatusMessage()
    {
        final Component fuel = Component.translatable(inventory.getStackInSlot(SLOT_FUEL).isEmpty()
            ? "message.vaporeora.hot_blast_stove.fuel_none"
            : "message.vaporeora.hot_blast_stove.fuel_ok");
        final @Nullable Heat heat = getMeltHeat();
        final Component metal = heat == null
            ? Component.translatable("message.vaporeora.hot_blast_stove.metal_none")
            : Helpers.translateEnum(heat);
        return Component.translatable("message.vaporeora.hot_blast_stove.status", valve, fuel, metal);
    }

    @Override
    public int getAirTier()
    {
        if (temperature >= HIGH_AIR_TEMPERATURE)
        {
            return AIR_TIER_HIGH;
        }
        if (temperature >= HOT_AIR_TEMPERATURE)
        {
            return AIR_TIER_HOT;
        }
        return AIR_TIER_NONE;
    }

    @Override
    public float getAirTemperature()
    {
        return temperature;
    }

    public float getTemperature()
    {
        return temperature;
    }

    public int getAirTicks()
    {
        return airTicks;
    }

    public boolean isLit()
    {
        return lit;
    }

    public int getValve()
    {
        return valve;
    }

    public void adjustValve(int delta)
    {
        valve = Mth.clamp(valve + delta, 0, VALVE_MAX);
        updateLitState();
        setChanged();
    }

    public int getBurnPermille()
    {
        return burnDuration <= 0 ? 0 : Math.min(1000, Math.max(0, burnTicks * 1000 / burnDuration));
    }

    public int getMeltProgress()
    {
        return meltProgress;
    }

    public int getMeltTime()
    {
        return Config.HOT_BLAST_STOVE_MELT_TIME.get();
    }

    /**
     * Coarse, number-free heat state for the GUI border. Returns -1 for an
     * empty trough, otherwise {@link Heat#ordinal()}.
     */
    public int getMeltHeatOrdinal()
    {
        final @Nullable Heat heat = getMeltHeat();
        return heat == null ? -1 : heat.ordinal();
    }

    @Nullable
    public Heat getMeltHeat()
    {
        final ItemStack stack = inventory.getStackInSlot(SLOT_MELT);
        if (stack.isEmpty())
        {
            return null;
        }
        return Heat.getHeat(HeatCapability.getTemperature(stack));
    }

    private boolean consumeFuel()
    {
        final ItemStack fuel = inventory.getStackInSlot(SLOT_FUEL);
        final @Nullable Fuel data = Fuel.get(fuel);
        if (data == null)
        {
            return false;
        }
        fuel.shrink(1);
        burnTicks = Math.max(1, data.duration());
        burnDuration = burnTicks;
        burnTemperature = data.temperature();
        setChanged();
        return true;
    }

    public static boolean isFuel(ItemStack stack)
    {
        // TFC's fuel data covers charcoal, coal, logs, peat and other valid fuels.
        return !stack.isEmpty() && Fuel.get(stack) != null;
    }

    public static boolean isMeltable(ItemStack stack)
    {
        if (stack.isEmpty() || !HeatCapability.has(stack))
        {
            return false;
        }
        final @Nullable HeatingRecipe recipe = HeatingRecipe.getRecipe(stack);
        return recipe != null && isMetalFluid(recipe.assembleFluid(stack));
    }

    private static boolean isMetalFluid(net.neoforged.neoforge.fluids.FluidStack fluid)
    {
        return !fluid.isEmpty() && FluidHeat.get(fluid.getFluid()) != null;
    }

    private void setLit(boolean value)
    {
        if (lit == value)
        {
            updateLitState();
            return;
        }
        lit = value;
        updateLitState();
        if (!value && level != null)
        {
            level.playSound(null, worldPosition, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.7f, 1f);
        }
        setChanged();
    }

    /** The fire can stay lit while the valve is closed; only the flame visual goes out. */
    private void updateLitState()
    {
        if (level == null)
        {
            return;
        }
        final boolean visual = lit && valve > 0;
        final BlockState state = getBlockState();
        if (state.hasProperty(HotBlastStoveBlock.LIT) && state.getValue(HotBlastStoveBlock.LIT) != visual)
        {
            level.setBlock(worldPosition, state.setValue(HotBlastStoveBlock.LIT, visual), Block.UPDATE_ALL);
        }
    }

    public ItemStackHandler getInventory()
    {
        return inventory;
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
        return Component.translatable("block.vaporeora.hot_blast_stove");
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new HotBlastStoveMenu(containerId, playerInventory, this);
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
        tag.putBoolean("Lit", lit);
        tag.putInt("BurnTicks", burnTicks);
        tag.putInt("BurnDuration", burnDuration);
        tag.putFloat("BurnTemperature", burnTemperature);
        tag.putInt("AirTicks", airTicks);
        tag.putFloat("Temperature", temperature);
        tag.putInt("Valve", valve);
        tag.putInt("BurnAccumulator", burnAccumulator);
        tag.putInt("MeltProgress", meltProgress);
        tag.put("Inventory", inventory.serializeNBT(registries));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        lit = tag.getBoolean("Lit");
        burnTicks = Math.max(0, tag.getInt("BurnTicks"));
        burnDuration = Math.max(0, tag.getInt("BurnDuration"));
        burnTemperature = Math.max(0f, tag.getFloat("BurnTemperature"));
        airTicks = Math.max(0, Math.min(AIR_CAP, tag.getInt("AirTicks")));
        temperature = Math.max(0f, tag.getFloat("Temperature"));
        valve = Mth.clamp(tag.contains("Valve") ? tag.getInt("Valve") : VALVE_MAX / 2, 0, VALVE_MAX);
        burnAccumulator = Math.max(0, tag.getInt("BurnAccumulator"));
        meltProgress = Math.max(0, tag.getInt("MeltProgress"));
        if (tag.contains("Inventory"))
        {
            inventory.deserializeNBT(registries, tag.getCompound("Inventory"));
        }
    }
}
