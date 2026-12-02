package com.vaporeora.vaporeoramod.content.hammer;

import java.util.List;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.recipe.HammerAnvilRecipe;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blockentities.AnvilBlockEntity;
import net.dries007.tfc.common.blockentities.rotation.TripHammerBlockEntity;
import net.dries007.tfc.common.blocks.TripHammerBlock;
import net.dries007.tfc.common.component.forge.ForgeRule;
import net.dries007.tfc.common.component.forge.ForgingBonus;
import net.dries007.tfc.common.component.forge.ForgingBonusComponent;
import net.dries007.tfc.common.component.forge.ForgingCapability;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.common.recipes.AnvilRecipe;
import net.dries007.tfc.common.recipes.RecipeHelpers;
import net.dries007.tfc.common.recipes.TFCRecipeTypes;
import net.dries007.tfc.common.recipes.WeldingRecipe;
import net.dries007.tfc.util.Helpers;
import net.dries007.tfc.util.data.Fuel;
import net.dries007.tfc.util.rotation.Rotation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Mechanical hammer: an automatic anvil that heats, welds and forges.
 *
 * It is placed facing an anvil (TFC rock/metal anvil or the VaporEora hammer
 * anvil). TFC recipes are completed after a fixed number of strikes instead of
 * simulating the anvil step rules; the output is guaranteed to be at least
 * Well Forged. Welding is performed automatically with flux from this machine.
 * The machine heats the anvil's workpieces with TFC fuel while striking.
 */
public class MechanicalHammerBlockEntity extends TripHammerBlockEntity
{
    private static final int SLOT_HAMMER = 0;
    private static final int SLOT_FUEL = 0;
    private static final int SLOT_FLUX = 0;
    private static final int FUEL_LIMIT = 8;
    private static final int FLUX_LIMIT = 64;

    private final ItemStackHandler fuelInventory = new ItemStackHandler(1)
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
            return !stack.isEmpty() && Fuel.get(stack) != null;
        }
    };

    private final ItemStackHandler fluxInventory = new ItemStackHandler(1)
    {
        @Override
        protected void onContentsChanged(int slot)
        {
            setChanged();
        }

        @Override
        public int getSlotLimit(int slot)
        {
            return FLUX_LIMIT;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack)
        {
            return !stack.isEmpty() && stack.is(TFCTags.Items.WELDING_FLUX);
        }
    };

    private boolean lit;
    private int burnTicks;
    private int burnDuration;
    private float burnTemperature;
    private int progress;
    private int totalStrikes;
    private int cooldownTicks;
    private float lastAngle = Float.NEGATIVE_INFINITY;
    private int temperature;
    private MechanicalHammerStatus status = MechanicalHammerStatus.IDLE;
    private ItemStack trackedMain = ItemStack.EMPTY;
    private ItemStack trackedSecondary = ItemStack.EMPTY;

    public MechanicalHammerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.MECHANICAL_HAMMER.get(), pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, BlockEntity machine)
    {
        if (!level.isClientSide && machine instanceof MechanicalHammerBlockEntity hammer)
        {
            hammer.tick();
        }
    }

    private void tick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        if (cooldownTicks > 0)
        {
            cooldownTicks--;
        }

        final Direction facing = getBlockState().getValue(TripHammerBlock.FACING);
        final BlockPos anvilPos = worldPosition.relative(facing);
        final BlockEntity target = level.getBlockEntity(anvilPos);
        final AnvilBlockEntity tfcAnvil = target instanceof AnvilBlockEntity anvil ? anvil : null;
        final HammerAnvilBlockEntity ourAnvil = target instanceof HammerAnvilBlockEntity anvil ? anvil : null;
        if (tfcAnvil == null && ourAnvil == null)
        {
            fail(MechanicalHammerStatus.NO_ANVIL);
            return;
        }

        final ItemStack main;
        final ItemStack secondary;
        final int tier;
        if (tfcAnvil != null)
        {
            final AnvilBlockEntity.AnvilInventory inventory = tfcAnvil.getInventory();
            main = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
            secondary = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_SECOND);
            tier = tfcAnvil.getTier();
        }
        else
        {
            main = ourAnvil.getStoredItem();
            secondary = ItemStack.EMPTY;
            tier = 0;
        }

        if (!sameWorkpiece(main, trackedMain) || !sameWorkpiece(secondary, trackedSecondary))
        {
            trackedMain = main.copy();
            trackedSecondary = secondary.copy();
            resetProgress();
        }

        final Rotation rotation = getRotation();
        if (rotation == null)
        {
            fail(MechanicalHammerStatus.NO_POWER);
            return;
        }
        if (rotation.positiveDirection() != facing.getClockWise())
        {
            fail(MechanicalHammerStatus.WRONG_ROTATION);
            return;
        }
        final float speed = rotation.positiveSpeed();
        if (speed < minSpeed())
        {
            fail(MechanicalHammerStatus.NO_POWER);
            return;
        }

        final ItemStack hammer = getInventory().getStackInSlot(SLOT_HAMMER);
        if (hammer.isEmpty())
        {
            fail(MechanicalHammerStatus.NO_HAMMER);
            return;
        }

        // Recipe resolution. Welding wins over forging; briquette crushing is
        // the fallback for the VaporEora hammer anvil.
        final WeldingRecipe weldRecipe = tfcAnvil != null && !main.isEmpty() && !secondary.isEmpty()
            ? RecipeHelpers.unbox(RecipeHelpers.getHolder(level, TFCRecipeTypes.WELDING, tfcAnvil.getInventory()))
            : null;
        final HammerAnvilRecipe briquetteRecipe = !main.isEmpty()
            ? HammerAnvilRecipe.find(level, main, hammer)
            : null;
        // Hot bloom recipes (sponge iron) must win over TFC's native anvil
        // recipe so the machine uses the multi-round slag-separation path.
        // Welding still has priority when a secondary workpiece is present.
        final boolean hotBloom = weldRecipe == null
            && briquetteRecipe != null
            && briquetteRecipe.getMinTemperature() > 0f;

        AnvilRecipe anvilRecipe = null;
        if (tfcAnvil != null && !main.isEmpty() && weldRecipe == null && !hotBloom)
        {
            // Reuse TFC's anvil recipe selection stored on the workpiece. If
            // the player has not chosen one and several recipes match (e.g. a
            // steel ingot can become a pickaxe/axe/hammer head), wait for a
            // selection instead of silently picking one.
            final AnvilRecipe selected = ForgingCapability.get(main).getRecipe();
            if (selected != null)
            {
                if (!selected.isCorrectTier(tier))
                {
                    fail(MechanicalHammerStatus.ANVIL_TIER_TOO_LOW);
                    return;
                }
                anvilRecipe = selected;
            }
            else
            {
                final List<RecipeHolder<AnvilRecipe>> recipes = AnvilRecipe.getAll(level, main, tier);
                if (recipes.size() == 1)
                {
                    anvilRecipe = recipes.get(0).value();
                }
                else if (recipes.size() > 1)
                {
                    fail(MechanicalHammerStatus.SELECT_RECIPE);
                    return;
                }
            }
        }

        final boolean welding = weldRecipe != null;
        final boolean forging = !welding && !hotBloom && anvilRecipe != null;
        final boolean crushing = !welding && !forging && briquetteRecipe != null;

        if (hotBloom && briquetteRecipe.getMinAnvilTier() > tier)
        {
            fail(MechanicalHammerStatus.ANVIL_TIER_TOO_LOW);
            return;
        }

        if (!welding && !forging && !crushing)
        {
            if (main.isEmpty())
            {
                fail(MechanicalHammerStatus.NO_WORKPIECE);
            }
            else if (tfcAnvil != null && !AnvilRecipe.getAll(level, main, Integer.MAX_VALUE).isEmpty())
            {
                fail(MechanicalHammerStatus.ANVIL_TIER_TOO_LOW);
            }
            else
            {
                fail(MechanicalHammerStatus.NO_RECIPE);
            }
            return;
        }

        // Update the strike target for the current recipe.
        final int newTotal = welding
            ? Math.max(1, Config.MECHANICAL_HAMMER_WELD_STRIKES.get())
            : forging
                ? Math.max(3, ForgeRule.calculateOptimalStepsToTarget(
                    anvilRecipe.computeTarget(tfcAnvil.getInventory()), anvilRecipe.getRules()))
                : 1;
        if (newTotal != totalStrikes)
        {
            totalStrikes = newTotal;
            if (progress > totalStrikes)
            {
                progress = totalStrikes;
            }
        }

        if (crushing && !hotBloom)
        {
            // Cold briquette crushing: no fuel, fire or temperature check.
            temperature = 0;
            status = MechanicalHammerStatus.FORGING;
            if (strikeReady(rotation, speed))
            {
                performBriquette(ourAnvil, tfcAnvil, hammer, anvilPos);
                finishStrike(rotation, speed, false);
            }
            return;
        }

        // TFC forging and welding need a lit firebox.
        if (!lit)
        {
            fail(MechanicalHammerStatus.UNLIT);
            return;
        }

        final IHeat mainHeat = HeatCapability.get(main);
        final IHeat secondaryHeat = welding && tfcAnvil != null ? HeatCapability.get(secondary) : null;
        final boolean hotEnough;
        if (welding)
        {
            hotEnough = (mainHeat != null && mainHeat.canWeld())
                && (secondaryHeat == null || secondaryHeat.canWeld());
        }
        else if (forging)
        {
            hotEnough = mainHeat != null && mainHeat.canWork();
        }
        else
        {
            hotEnough = mainHeat != null && mainHeat.getTemperature() >= briquetteRecipe.getMinTemperature();
        }

        // Keep the firebox going while a TFC workpiece is present. If the fuel
        // runs out the fire goes out; the player must refuel and relight it.
        if (burnTicks <= 0 && !consumeFuel())
        {
            lit = false;
            setChanged();
            markForSync();
            temperature = currentTemperature(mainHeat, secondaryHeat);
            fail(MechanicalHammerStatus.NO_FUEL);
            return;
        }
        if (burnTicks > 0)
        {
            burnTicks--;
            if (mainHeat != null)
            {
                HeatCapability.addTemp(mainHeat, burnTemperature, heatModifier());
            }
            if (secondaryHeat != null)
            {
                HeatCapability.addTemp(secondaryHeat, burnTemperature, heatModifier());
            }
            if (tfcAnvil != null)
            {
                tfcAnvil.setChanged();
                if (level.getGameTime() % 10 == 0)
                {
                    tfcAnvil.markForSync();
                }
            }
            else if (ourAnvil != null)
            {
                ourAnvil.setChanged();
            }
        }
        temperature = currentTemperature(mainHeat, secondaryHeat);

        if (!hotEnough)
        {
            status = burnTicks > 0 ? MechanicalHammerStatus.HEATING : MechanicalHammerStatus.TOO_COLD;
            if (strikeReady(rotation, speed))
            {
                // Do not strike cold metal; just keep the angle in sync.
                lastAngle = getRealRotationDegrees(rotation, 1f);
            }
            return;
        }

        if (hotBloom)
        {
            // Sponge-iron blooms use the same multi-round logic as kiln
            // briquettes; progress is stored on the item. Tool damage is
            // applied once per completed round inside performBriquette.
            status = MechanicalHammerStatus.FORGING;
            if (strikeReady(rotation, speed))
            {
                performBriquette(ourAnvil, tfcAnvil, hammer, anvilPos);
                finishStrike(rotation, speed, false);
            }
            return;
        }

        if (welding)
        {
            if (!hasFlux())
            {
                fail(MechanicalHammerStatus.NO_FLUX);
                return;
            }
            if (!weldRecipe.isCorrectTier(tier))
            {
                fail(MechanicalHammerStatus.ANVIL_TIER_TOO_LOW);
                return;
            }
            status = MechanicalHammerStatus.WELDING;
        }
        else
        {
            status = MechanicalHammerStatus.FORGING;
        }

        if (strikeReady(rotation, speed))
        {
            progress++;
            if (progress >= totalStrikes)
            {
                if (welding)
                {
                    performWeld(tfcAnvil, weldRecipe, anvilPos);
                }
                else
                {
                    performForge(tfcAnvil, anvilRecipe, anvilPos);
                }
                resetProgress();
            }
            finishStrike(rotation, speed, true);
        }
    }

    private void performWeld(AnvilBlockEntity anvil, WeldingRecipe recipe, BlockPos anvilPos)
    {
        final AnvilBlockEntity.AnvilInventory inventory = anvil.getInventory();
        final ItemStack left = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        final ItemStack right = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_SECOND);
        final IHeat leftHeat = HeatCapability.get(left);
        final IHeat rightHeat = HeatCapability.get(right);
        final ItemStack result = recipe.assemble(inventory);
        final IHeat resultHeat = HeatCapability.get(result);

        inventory.setStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN, result);
        inventory.setStackInSlot(AnvilBlockEntity.SLOT_INPUT_SECOND, ItemStack.EMPTY);
        if (resultHeat != null)
        {
            resultHeat.setTemperatureIfWarmer(leftHeat);
            resultHeat.setTemperatureIfWarmer(rightHeat);
        }
        consumeFlux();
        anvil.markForSync();

        // If the welded result cannot be forged further, it is the final output.
        if (AnvilRecipe.getAll(level, result, anvil.getTier()).isEmpty())
        {
            upgradeQuality(result);
            inventory.setStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN, ItemStack.EMPTY);
            anvil.markForSync();
            routeOutput(anvilPos, result);
        }
    }

    private void performForge(AnvilBlockEntity anvil, AnvilRecipe recipe, BlockPos anvilPos)
    {
        final AnvilBlockEntity.AnvilInventory inventory = anvil.getInventory();
        final ItemStack input = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        final IHeat inputHeat = HeatCapability.get(input);
        final ItemStack output = recipe.assemble(inventory, level.registryAccess());
        final IHeat outputHeat = HeatCapability.get(output);
        if (outputHeat != null)
        {
            outputHeat.setTemperatureIfWarmer(inputHeat);
        }
        upgradeQuality(output);
        inventory.setStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN, ItemStack.EMPTY);
        anvil.markForSync();
        routeOutput(anvilPos, output);
    }

    private void performBriquette(@Nullable HammerAnvilBlockEntity ourAnvil, @Nullable AnvilBlockEntity tfcAnvil,
                                  ItemStack hammer, BlockPos anvilPos)
    {
        if (ourAnvil != null)
        {
            final BloomHammering.Strike strike = ourAnvil.strikeWithTool(hammer);
            if (strike == null)
            {
                return;
            }
            for (ItemStack output : strike.outputs())
            {
                routeOutput(anvilPos, output);
            }
            if (strike.roundCompleted() && level instanceof ServerLevel server)
            {
                hammer.hurtAndBreak(strike.toolDamage(), server, null, item -> {});
            }
            BloomHammering.spawnSparks(level, anvilPos);
            return;
        }
        if (tfcAnvil == null)
        {
            return;
        }

        final AnvilBlockEntity.AnvilInventory inventory = tfcAnvil.getInventory();
        final ItemStack main = inventory.getStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN);
        final HammerAnvilRecipe recipe = HammerAnvilRecipe.find(level, main, hammer);
        if (recipe == null)
        {
            return;
        }
        final BloomHammering.Strike strike = BloomHammering.strike(main, recipe, level.random);
        inventory.setStackInSlot(AnvilBlockEntity.SLOT_INPUT_MAIN, strike.stack());
        for (ItemStack output : strike.outputs())
        {
            routeOutput(anvilPos, output);
        }
        if (strike.roundCompleted() && level instanceof ServerLevel server)
        {
            hammer.hurtAndBreak(strike.toolDamage(), server, null, item -> {});
        }
        BloomHammering.spawnSparks(level, anvilPos);
        tfcAnvil.markForSync();
    }

    private boolean strikeReady(Rotation rotation, float speed)
    {
        final float angle = getRealRotationDegrees(rotation, 1f);
        if (lastAngle == Float.NEGATIVE_INFINITY)
        {
            lastAngle = angle;
            return false;
        }
        final float min = Math.min(angle, lastAngle);
        final float max = Math.max(angle, lastAngle);
        final boolean crossed = angle > 90 && angle < 270 && min > 0 && min < 180 && max > 180;
        if (!crossed)
        {
            lastAngle = angle;
            return false;
        }
        if (cooldownTicks > 0)
        {
            lastAngle = angle;
            return false;
        }
        return true;
    }

    private void finishStrike(Rotation rotation, float speed, boolean damageHammer)
    {
        if (damageHammer)
        {
            final ItemStack hammer = getInventory().getStackInSlot(SLOT_HAMMER);
            if (!hammer.isEmpty())
            {
                Helpers.damageItem(hammer, level);
            }
        }
        level.playSound(null, worldPosition, TFCSounds.ANVIL_HIT.get(), SoundSource.BLOCKS, 0.4f, 0.2f);
        markForSync();

        final double factor = Config.MECHANICAL_HAMMER_STRIKE_INTERVAL_FACTOR.get();
        cooldownTicks = Math.max(1, Mth.ceil((float) (0.8 * Mth.TWO_PI / Math.max(speed, 0.001f) * factor)));
        lastAngle = getRealRotationDegrees(rotation, 1f);
    }

    private void routeOutput(BlockPos anvilPos, ItemStack stack)
    {
        if (stack.isEmpty() || level == null)
        {
            return;
        }
        ItemStack remainder = stack.copy();

        final IItemHandler belowAnvil = level.getCapability(Capabilities.ItemHandler.BLOCK, anvilPos.below(), Direction.UP);
        if (belowAnvil != null)
        {
            remainder = ItemHandlerHelper.insertItem(belowAnvil, remainder, false);
        }
        if (!remainder.isEmpty())
        {
            final IItemHandler belowMachine = level.getCapability(Capabilities.ItemHandler.BLOCK, worldPosition.below(), Direction.UP);
            if (belowMachine != null)
            {
                remainder = ItemHandlerHelper.insertItem(belowMachine, remainder, false);
            }
        }
        if (!remainder.isEmpty())
        {
            Block.popResource(level, anvilPos.above(), remainder);
        }
    }

    private boolean consumeFuel()
    {
        final ItemStack stack = fuelInventory.getStackInSlot(SLOT_FUEL);
        final Fuel fuel = Fuel.get(stack);
        if (fuel == null)
        {
            return false;
        }
        stack.shrink(1);
        if (stack.isEmpty())
        {
            fuelInventory.setStackInSlot(SLOT_FUEL, ItemStack.EMPTY);
        }
        burnTicks = Math.max(1, fuel.duration());
        burnDuration = burnTicks;
        burnTemperature = fuel.temperature();
        setChanged();
        return true;
    }

    private boolean hasFlux()
    {
        final ItemStack flux = fluxInventory.getStackInSlot(SLOT_FLUX);
        return !flux.isEmpty() && flux.is(TFCTags.Items.WELDING_FLUX);
    }

    private void consumeFlux()
    {
        final ItemStack flux = fluxInventory.getStackInSlot(SLOT_FLUX);
        if (flux.isEmpty())
        {
            return;
        }
        flux.shrink(1);
        if (flux.isEmpty())
        {
            fluxInventory.setStackInSlot(SLOT_FLUX, ItemStack.EMPTY);
        }
        setChanged();
    }

    private static void upgradeQuality(ItemStack stack)
    {
        if (ForgingBonusComponent.get(stack).ordinal() < ForgingBonus.WELL.ordinal())
        {
            ForgingBonusComponent.set(stack, ForgingBonus.WELL);
        }
    }

    private static int currentTemperature(@Nullable IHeat mainHeat, @Nullable IHeat secondaryHeat)
    {
        float temperature = 0;
        if (mainHeat != null)
        {
            temperature = Math.max(temperature, mainHeat.getTemperature());
        }
        if (secondaryHeat != null)
        {
            temperature = Math.max(temperature, secondaryHeat.getTemperature());
        }
        return Math.max(0, Math.min(2000, Math.round(temperature)));
    }

    private static float heatModifier()
    {
        return (float) Config.MECHANICAL_HAMMER_HEAT_MODIFIER.get().doubleValue();
    }

    private static float minSpeed()
    {
        return (float) (Mth.TWO_PI * Config.MECHANICAL_HAMMER_MIN_RPM.get() / (20.0 * 60.0));
    }

    private void fail(MechanicalHammerStatus newStatus)
    {
        status = newStatus;
    }

    private void resetProgress()
    {
        progress = 0;
        totalStrikes = 0;
    }

    /**
     * Compares the workpiece identity without the heat component, which changes
     * every tick while the machine heats it.
     */
    private static boolean sameWorkpiece(ItemStack a, ItemStack b)
    {
        return a.getItem() == b.getItem() && a.getCount() == b.getCount();
    }

    /**
     * Lights the firebox. Requires at least one valid fuel item; consumes one.
     * Flint and steel, the TFC firestarter's completed hold and StartFireEvent
     * all route here.
     */
    public boolean ignite(@Nullable Player player)
    {
        if (lit)
        {
            message(player, "message.vaporeora.mechanical_hammer.already_lit");
            return false;
        }
        if (fuelInventory.getStackInSlot(SLOT_FUEL).isEmpty() || !consumeFuel())
        {
            message(player, "message.vaporeora.mechanical_hammer.need_fuel");
            return false;
        }
        lit = true;
        setChanged();
        markForSync();
        message(player, "message.vaporeora.mechanical_hammer.ignited");
        return true;
    }

    private void message(@Nullable Player player, String key)
    {
        if (player != null)
        {
            player.displayClientMessage(Component.translatable(key), true);
        }
    }

    public boolean isLit()
    {
        return lit;
    }

    public ItemStackHandler getFuelInventory()
    {
        return fuelInventory;
    }

    public ItemStackHandler getFluxInventory()
    {
        return fluxInventory;
    }

    public MechanicalHammerStatus getStatus()
    {
        return status;
    }

    public int getProgress()
    {
        return progress;
    }

    public int getTotalStrikes()
    {
        return totalStrikes;
    }

    public int getBurnTicks()
    {
        return burnTicks;
    }

    public int getBurnDuration()
    {
        return Math.max(1, burnDuration);
    }

    public int getTemperature()
    {
        return temperature;
    }

    public void dropAuxContents()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        dropHandler(fuelInventory);
        dropHandler(fluxInventory);
    }

    private void dropHandler(ItemStackHandler handler)
    {
        final ItemStack stack = handler.getStackInSlot(0);
        if (!stack.isEmpty())
        {
            Block.popResource(level, worldPosition, stack);
            handler.setStackInSlot(0, ItemStack.EMPTY);
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player)
    {
        return new MechanicalHammerMenu(containerId, playerInventory, this);
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer)
    {
        buffer.writeBlockPos(worldPosition);
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.put("FuelInventory", fuelInventory.serializeNBT(registries));
        tag.put("FluxInventory", fluxInventory.serializeNBT(registries));
        tag.putBoolean("Lit", lit);
        tag.putInt("BurnTicks", burnTicks);
        tag.putInt("BurnDuration", burnDuration);
        tag.putFloat("BurnTemperature", burnTemperature);
        tag.putInt("Progress", progress);
        tag.putInt("TotalStrikes", totalStrikes);
        tag.putInt("Status", status.ordinal());
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        if (tag.contains("FuelInventory"))
        {
            fuelInventory.deserializeNBT(registries, tag.getCompound("FuelInventory"));
        }
        if (tag.contains("FluxInventory"))
        {
            fluxInventory.deserializeNBT(registries, tag.getCompound("FluxInventory"));
        }
        lit = tag.getBoolean("Lit");
        burnTicks = Math.max(0, tag.getInt("BurnTicks"));
        burnDuration = Math.max(1, tag.getInt("BurnDuration"));
        burnTemperature = Math.max(0f, tag.getFloat("BurnTemperature"));
        progress = Math.max(0, tag.getInt("Progress"));
        totalStrikes = Math.max(0, tag.getInt("TotalStrikes"));
        final int statusOrdinal = Math.max(0, Math.min(tag.getInt("Status"), MechanicalHammerStatus.values().length - 1));
        status = MechanicalHammerStatus.values()[statusOrdinal];
    }
}
