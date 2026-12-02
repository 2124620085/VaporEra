package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import java.util.List;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Core of the advanced ice cellar.
 *
 * <p>Temperature and humidity are simulated as first-order systems: the cellar
 * drifts toward the outside values, while an adjacent cold water tank removes
 * heat and an adjacent dryer removes moisture. The preservation multiplier is
 * a blend of coldness and dryness, so both a cold source and a dry source are
 * needed for the full 8x. Polar/dry climates can reach 8x passively; hot/humid
 * climates need continuous cold water and fuel.</p>
 */
public class IceCellarControllerBlockEntity extends BlockEntity
{
    private static final int UPDATE_INTERVAL = 20;

    private boolean valid;
    @Nullable
    private IceCellarScanner.Failure failure;
    @Nullable
    private BlockPos failurePos;
    private LongSet interior = new LongOpenHashSet();
    private List<BlockPos> shelves = List.of();
    private List<BlockPos> containers = List.of();
    private int volume;
    private float cellarTemperature;
    private float cellarHumidity;
    private float ambientTemperature;
    private float ambientHumidity;
    private float coldScore;
    private float dryScore;
    private float preservationMultiplier;
    private double appliedTierMultiplier;
    private boolean initializedClimate;
    private boolean scanRequested = true;
    private long nextScanTick;

    public IceCellarControllerBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.ICE_CELLAR_CONTROLLER.get(), pos, state);
    }

    public void serverTick()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }

        final long now = serverLevel.getGameTime();
        if (scanRequested || now >= nextScanTick)
        {
            rescan(serverLevel, now);
        }

        if (!valid || now % UPDATE_INTERVAL != 0)
        {
            return;
        }

        tickClimate(serverLevel);
        updatePreservationTargets();
        setChanged();
    }

    private void rescan(ServerLevel level, long now)
    {
        scanRequested = false;
        nextScanTick = now + Math.max(20, Config.ICE_CELLAR_RESCAN_INTERVAL.get());
        final boolean wasValid = valid;

        final IceCellarScanner.ScanOutcome outcome = IceCellarScanner.scan(level, worldPosition);
        if (!outcome.success())
        {
            if (valid)
            {
                clearPreservationTargets();
            }
            valid = false;
            failure = outcome.failure();
            failurePos = outcome.failurePos();
            interior = new LongOpenHashSet();
            shelves = List.of();
            containers = List.of();
            volume = 0;
            setChanged();
            return;
        }

        final IceCellarScanner.Result result = outcome.result();
        final List<BlockPos> oldShelves = shelves;
        final List<BlockPos> oldContainers = containers;
        valid = true;
        failure = null;
        failurePos = null;
        interior = result.interior();
        shelves = result.shelves();
        containers = result.containers();
        volume = result.volume();

        ambientTemperature = IceCellarClimate.ambientTemperature(level, worldPosition);
        ambientHumidity = IceCellarClimate.ambientHumidity(level, worldPosition);
        if (!wasValid || !initializedClimate)
        {
            // A newly formed (or repaired) cellar starts wetter than the outside.
            // The dryer has to work for a while before the top preservation tier.
            cellarTemperature = ambientTemperature;
            final float initialMultiplier = (float) (double) Config.ICE_CELLAR_INITIAL_HUMIDITY_MULTIPLIER.get();
            cellarHumidity = Mth.clamp(ambientHumidity * initialMultiplier, 0.0f, 100.0f);
            initializedClimate = true;
        }

        // Racks/containers that were removed from the room must lose the cellar trait.
        for (BlockPos oldPos : oldShelves)
        {
            if (!shelves.contains(oldPos) && level.getBlockEntity(oldPos) instanceof com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity shelf)
            {
                IceCellarPreservation.clearShelf(shelf);
            }
        }
        for (BlockPos oldPos : oldContainers)
        {
            if (!containers.contains(oldPos))
            {
                final BlockEntity old = level.getBlockEntity(oldPos);
                if (old != null)
                {
                    IceCellarPreservation.clearContainer(old);
                }
            }
        }

        IceCellarManager.get(level).register(this);
        updatePreservationTargets();
        setChanged();
    }

    private void tickClimate(ServerLevel level)
    {
        ambientTemperature = IceCellarClimate.ambientTemperature(level, worldPosition);
        ambientHumidity = IceCellarClimate.ambientHumidity(level, worldPosition);

        final float load = IceCellarClimate.volumeLoad(volume);
        final float targetTemperature = (float) (double) Config.ICE_CELLAR_TARGET_TEMPERATURE.get();
        final float targetHumidity = (float) (double) Config.ICE_CELLAR_TARGET_HUMIDITY.get();

        // Temperature: drift toward the outside, then let the cold tank remove heat.
        final float heatGain = (ambientTemperature - cellarTemperature)
            * IceCellarClimate.temperatureExchangePerSecond() * load;
        cellarTemperature += heatGain;

        if (cellarTemperature > targetTemperature)
        {
            final IceCellarColdTankBlockEntity coldTank = findColdTank(level);
            if (coldTank != null)
            {
                cellarTemperature -= coldTank.coolCellar(cellarTemperature, targetTemperature);
            }
        }
        cellarTemperature = Mth.clamp(cellarTemperature, -50.0f, 70.0f);

        // Humidity: drift toward the outside, then let the dryer remove moisture.
        final float moistureGain = (ambientHumidity - cellarHumidity)
            * IceCellarClimate.humidityExchangePerSecond() * load;
        cellarHumidity += moistureGain;

        if (cellarHumidity > targetHumidity)
        {
            final IceCellarDryerBlockEntity dryer = findDryer(level);
            if (dryer != null)
            {
                cellarHumidity -= dryer.dryCellar(cellarHumidity, targetHumidity);
            }
        }
        cellarHumidity = Mth.clamp(cellarHumidity, 0.0f, 100.0f);

        coldScore = IceCellarClimate.coldScore(cellarTemperature);
        dryScore = IceCellarClimate.dryScore(cellarHumidity);
        preservationMultiplier = IceCellarClimate.preservationMultiplier(cellarTemperature, cellarHumidity);
        appliedTierMultiplier = IceCellarClimate.tierMultiplier(cellarTemperature, cellarHumidity);
    }

    private void updatePreservationTargets()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }
        final Holder<FoodTrait> shelfTrait = getPreservationTrait();
        final Holder<FoodTrait> containerTrait = getContainerPreservationTrait();
        for (BlockPos shelfPos : shelves)
        {
            if (serverLevel.getBlockEntity(shelfPos) instanceof com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity shelf)
            {
                IceCellarPreservation.syncShelf(shelf, shelfTrait);
            }
        }
        for (BlockPos containerPos : containers)
        {
            final BlockEntity container = serverLevel.getBlockEntity(containerPos);
            if (container != null)
            {
                IceCellarPreservation.syncContainer(container, containerTrait);
            }
        }
    }

    private void clearPreservationTargets()
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }
        for (BlockPos shelfPos : shelves)
        {
            if (serverLevel.getBlockEntity(shelfPos) instanceof com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity shelf)
            {
                IceCellarPreservation.clearShelf(shelf);
            }
        }
        for (BlockPos containerPos : containers)
        {
            final BlockEntity container = serverLevel.getBlockEntity(containerPos);
            if (container != null)
            {
                IceCellarPreservation.clearContainer(container);
            }
        }
    }

    @Nullable
    private IceCellarColdTankBlockEntity findColdTank(ServerLevel level)
    {
        for (Direction direction : Direction.values())
        {
            final BlockEntity blockEntity = level.getBlockEntity(worldPosition.relative(direction));
            if (blockEntity instanceof IceCellarColdTankBlockEntity coldTank)
            {
                return coldTank;
            }
        }
        return null;
    }

    @Nullable
    private IceCellarDryerBlockEntity findDryer(ServerLevel level)
    {
        for (Direction direction : Direction.values())
        {
            final BlockEntity blockEntity = level.getBlockEntity(worldPosition.relative(direction));
            if (blockEntity instanceof IceCellarDryerBlockEntity dryer)
            {
                return dryer;
            }
        }
        return null;
    }

    public boolean isValid()
    {
        return valid;
    }

    public boolean containsInterior(BlockPos pos)
    {
        return valid && interior.contains(pos.asLong());
    }

    @Nullable
    public Holder<FoodTrait> getPreservationTrait()
    {
        if (!valid || !initializedClimate)
        {
            return null;
        }
        return ModFoodTraits.iceCellarTraitFor(preservationMultiplier);
    }

    @Nullable
    public Holder<FoodTrait> getContainerPreservationTrait()
    {
        if (!valid || !initializedClimate)
        {
            return null;
        }
        final var fullTrait = ModFoodTraits.iceCellarTraitFor(preservationMultiplier);
        return ModFoodTraits.iceCellarContainerTraitFor(ModFoodTraits.iceCellarMultiplier(fullTrait));
    }

    public double getContainerPreservationMultiplier()
    {
        final Holder<FoodTrait> trait = getContainerPreservationTrait();
        if (trait == null)
        {
            return 0.0;
        }
        final double decay = trait.value().getDecayModifier();
        return decay <= 0.0 ? Double.POSITIVE_INFINITY : 1.0 / decay;
    }

    public float getCellarTemperature()
    {
        return cellarTemperature;
    }

    public float getCellarHumidity()
    {
        return cellarHumidity;
    }

    public float getAmbientTemperature()
    {
        return ambientTemperature;
    }

    public float getAmbientHumidity()
    {
        return ambientHumidity;
    }

    public float getColdScore()
    {
        return coldScore;
    }

    public float getDryScore()
    {
        return dryScore;
    }

    public float getPreservationMultiplier()
    {
        return preservationMultiplier;
    }

    public double getAppliedTierMultiplier()
    {
        return appliedTierMultiplier;
    }

    public int getVolume()
    {
        return volume;
    }

    public void requestRescan()
    {
        scanRequested = true;
    }

    public void onBlockRemoved()
    {
        clearPreservationTargets();
        if (level != null)
        {
            IceCellarManager.get(level).unregister(worldPosition);
        }
    }

    public void sendStatus(Player player)
    {
        if (!(level instanceof ServerLevel serverLevel))
        {
            return;
        }

        final String pos = worldPosition.getX() + ", " + worldPosition.getY() + ", " + worldPosition.getZ();
        if (!valid)
        {
            final String reason = failure == null ? "unknown" : failure.name();
            player.displayClientMessage(Component.translatable("message.vaporeora.ice_cellar.invalid", reason, pos)
                .withStyle(ChatFormatting.RED), false);
            return;
        }

        final float displayCold = IceCellarClimate.coldScore(cellarTemperature);
        final float displayDry = IceCellarClimate.dryScore(cellarHumidity);
        final float displayMultiplier = IceCellarClimate.preservationMultiplier(cellarTemperature, cellarHumidity);
        final double displayTier = IceCellarClimate.tierMultiplier(cellarTemperature, cellarHumidity);
        final Component header = Component.translatable(
            "message.vaporeora.ice_cellar.valid",
            volume,
            format(cellarTemperature),
            format(cellarHumidity),
            format(ambientTemperature),
            format(ambientHumidity),
            Math.round(displayCold * 100.0f),
            Math.round(displayDry * 100.0f),
            format(displayMultiplier),
            format(displayTier)
        ).withStyle(ChatFormatting.AQUA);
        player.displayClientMessage(header, false);

        final double containerTier = ModFoodTraits.iceCellarMultiplier(
            ModFoodTraits.iceCellarContainerTraitFor(displayTier));
        player.displayClientMessage(Component.translatable(
            "message.vaporeora.ice_cellar.container_tier",
            format(containerTier),
            format(displayTier)
        ).withStyle(ChatFormatting.AQUA), false);

        final Component coldTankStatus;
        final IceCellarColdTankBlockEntity coldTank = findColdTank(serverLevel);
        if (coldTank == null)
        {
            coldTankStatus = Component.translatable("message.vaporeora.ice_cellar.no_cold_tank")
                .withStyle(ChatFormatting.GRAY);
        }
        else
        {
            coldTankStatus = coldTank.statusComponent();
        }
        player.displayClientMessage(coldTankStatus, false);

        final Component dryerStatus;
        final IceCellarDryerBlockEntity dryer = findDryer(serverLevel);
        if (dryer == null)
        {
            dryerStatus = Component.translatable("message.vaporeora.ice_cellar.no_dryer")
                .withStyle(ChatFormatting.GRAY);
        }
        else
        {
            dryerStatus = dryer.statusComponent();
        }
        player.displayClientMessage(dryerStatus, false);
    }

    private static String format(double value)
    {
        return String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        scanRequested = true;
        if (level != null)
        {
            IceCellarManager.get(level).register(this);
        }
    }

    @Override
    public void setRemoved()
    {
        if (level != null)
        {
            IceCellarManager.get(level).unregister(worldPosition);
        }
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putBoolean("Valid", valid);
        tag.putBoolean("InitializedClimate", initializedClimate);
        tag.putFloat("CellarTemperature", cellarTemperature);
        tag.putFloat("CellarHumidity", cellarHumidity);
        tag.putFloat("PreservationMultiplier", preservationMultiplier);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        valid = tag.getBoolean("Valid");
        initializedClimate = tag.getBoolean("InitializedClimate");
        cellarTemperature = tag.getFloat("CellarTemperature");
        cellarHumidity = tag.getFloat("CellarHumidity");
        preservationMultiplier = tag.getFloat("PreservationMultiplier");
        scanRequested = true;
    }
}
