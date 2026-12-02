package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import org.jetbrains.annotations.Nullable;

import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.blockentities.FarmlandBlockEntity.NutrientType;
import net.dries007.tfc.common.blockentities.IFarmland;
import net.dries007.tfc.common.blocks.crop.CropHelpers;
import net.dries007.tfc.common.blocks.crop.DoubleCropBlock;
import net.dries007.tfc.common.blocks.crop.ICropBlock;
import net.dries007.tfc.util.data.Fertilizer;

/**
 * Server-side drip emitter logic.
 *
 * Every scan: collect valid farmland first, then walk the pipe network to a
 * tank, drain once for the whole batch, and apply the nutrients. This avoids
 * doing a network walk when there is nothing to fertilize.
 */
public class DripEmitterBlockEntity extends BlockEntity
{
    /**
     * A farmland is skipped only when N, P and K are all at or above this
     * level. Mixed liquid fertilizer feeds all three at once, so stopping on a
     * single full nutrient would starve the other two; per-nutrient saving
     * needs single-nutrient liquids.
     */
    private static final float DEFICIT_FULL_LEVEL = 0.98f;
    private static final float PRECISE_TARGET_LEVEL = 1.0f;

    // Fractional mB carried between pulses so low per-farmland rates do not
    // get rounded down to zero. Normal emitters use one source, so one number
    // is enough; smart emitters may use several sources and keep one per tank.
    private double drainRemainder;
    private final Map<BlockPos, Double> smartDrainRemainders = new LinkedHashMap<>();
    private final boolean smart;

    public DripEmitterBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.DRIP_EMITTER.get(), pos, state);
        this.smart = state.getBlock() instanceof DripEmitterBlock emitter && emitter.isSmart();
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (!FertilizerNetwork.hasAdjacentNode(level, worldPosition))
        {
            setActive(false);
            return;
        }

        final int interval = Math.max(1, Config.DRIP_EMITTER_INTERVAL.get());
        if (Math.floorMod(level.getGameTime() + worldPosition.hashCode(), (long) interval) != 0)
        {
            return;
        }

        final List<FarmlandTarget> targets = collectFarmland();
        if (targets.isEmpty())
        {
            setActive(false);
            return;
        }

        final List<FertilizerNetwork.Source> sources = FertilizerNetwork.findSources(
            level, worldPosition, Math.max(1, Config.FERTIGATION_MAX_PIPE_LENGTH.get()));
        if (sources.isEmpty())
        {
            setActive(false);
            return;
        }
        if (smart)
        {
            serverTickSmart(targets, sources);
            return;
        }
        // A normal emitter cannot choose between different fertilizers. The
        // smart emitter is the only block allowed to run on such a network.
        if (hasMultipleFertilizerKinds(sources))
        {
            setActive(false);
            return;
        }
        final FertilizerNetwork.Source source = nearestSource(sources);
        final IFluidHandler handler = source.handler();
        final FluidStack tankFluid = source.fluid();
        final LiquidFertilizerKind kind = source.kind();
        final LiquidFertilizerProfile.Profile profile = source.profile();
        setLiquidKind(kind);

        final DripEmitterBlock.Mode mode = getBlockState().getValue(DripEmitterBlock.MODE);
        final double mbPerFarmland = mbPerFarmland(mode);

        final boolean deficitMode = Config.DRIP_DEFICIT_FERTILIZATION.get();
        final List<DoseTarget> doses = new ArrayList<>();
        double totalDrainExact = 0;
        for (FarmlandTarget target : targets)
        {
            final double dose = deficitMode
                ? deficitDose(target, mbPerFarmland)
                : mbPerFarmland;
            if (dose <= 0)
            {
                continue;
            }
            // Inside a greenhouse the same nutrient dose costs less liquid.
            totalDrainExact += dose * FertilizerEfficiency.consumptionMultiplier(level, target.pos());
            doses.add(new DoseTarget(target, dose));
        }
        if (doses.isEmpty())
        {
            drainRemainder = 0;
            setActive(false);
            return;
        }

        final double requestedDrain = totalDrainExact + drainRemainder;
        final int drainAmount = (int) Math.floor(requestedDrain);
        drainRemainder = requestedDrain - drainAmount;
        if (drainAmount <= 0)
        {
            setActive(false);
            return;
        }

        final FluidStack drained = handler.drain(
            new FluidStack(tankFluid.getFluid(), drainAmount), IFluidHandler.FluidAction.EXECUTE);
        if (drained.isEmpty())
        {
            setActive(false);
            return;
        }

        // Apply nutrients for the liquid actually drained. The carried
        // fraction makes the average over several pulses match the requested
        // dose exactly, even when one pulse is rounded down to 0 mB.
        final double appliedFraction = drained.getAmount() / totalDrainExact;
        final Fertilizer fertilizer = LiquidFertilizerProfile.asFertilizer(profile);
        for (DoseTarget doseTarget : doses)
        {
            final FarmlandTarget target = doseTarget.target();
            final float amount = (float) (doseTarget.dose() * appliedFraction / 1000.0 * target.bonus());
            target.farmland().addNutrients(fertilizer, amount);
        }

        if (level instanceof ServerLevel serverLevel)
        {
            // Drip mode has one target; spray and side modes cover several
            // adjacent blocks, so every target gets its own nutrient effect.
            if (mode != DripEmitterBlock.Mode.DRIP)
            {
                for (DoseTarget doseTarget : doses)
                {
                    spawnNutrientEffect(serverLevel, doseTarget.target(), fertilizer);
                }
            }
            else
            {
                spawnNutrientEffect(serverLevel, nearestTarget(doses).target(), fertilizer);
            }
        }
        level.playSound(null, worldPosition, TFCSounds.FERTILIZER_USE.get(),
            net.minecraft.sounds.SoundSource.BLOCKS, 0.35f, 1f);
        setActive(true);
    }

    /**
     * Smart emitter: every farmland independently picks the source that best
     * fills its lowest nutrient for this pulse. Different farmlands may pick
     * different tanks in the same pulse; the drained amounts are grouped per
     * tank so no liquid is mixed.
     */
    private void serverTickSmart(List<FarmlandTarget> targets, List<FertilizerNetwork.Source> sources)
    {
        final DripEmitterBlock.Mode mode = getBlockState().getValue(DripEmitterBlock.MODE);
        final double cap = mbPerFarmland(mode);
        final Map<BlockPos, List<SmartDose>> bySource = new LinkedHashMap<>();
        for (FarmlandTarget target : targets)
        {
            final SmartChoice choice = chooseSmartSource(target, sources, cap);
            if (choice == null)
            {
                continue;
            }
            final double efficiency = FertilizerEfficiency.consumptionMultiplier(level, target.pos());
            bySource.computeIfAbsent(choice.source().pos(), ignored -> new ArrayList<>())
                .add(new SmartDose(target, choice.dose(), efficiency, choice.source()));
        }
        if (bySource.isEmpty())
        {
            setActive(false);
            return;
        }

        boolean appliedAny = false;
        LiquidFertilizerKind lastKind = null;
        for (List<SmartDose> doses : bySource.values())
        {
            final FertilizerNetwork.Source source = doses.get(0).source();
            double exactDrain = 0;
            for (SmartDose dose : doses)
            {
                exactDrain += dose.dose() * dose.efficiency();
            }
            if (exactDrain <= 0)
            {
                continue;
            }

            final double carried = smartDrainRemainders.getOrDefault(source.pos(), 0.0);
            final double requested = exactDrain + carried;
            final int drainAmount = (int) Math.floor(requested);
            smartDrainRemainders.put(source.pos(), requested - drainAmount);
            if (drainAmount <= 0)
            {
                continue;
            }

            final FluidStack drained = source.handler().drain(
                new FluidStack(source.fluid().getFluid(), drainAmount),
                IFluidHandler.FluidAction.EXECUTE);
            if (drained.isEmpty())
            {
                continue;
            }

            final double appliedFraction = drained.getAmount() / exactDrain;
            final Fertilizer fertilizer = LiquidFertilizerProfile.asFertilizer(source.profile());
            for (SmartDose dose : doses)
            {
                final float amount = (float) (dose.dose() * appliedFraction / 1000.0 * dose.target().bonus());
                dose.target().farmland().addNutrients(fertilizer, amount);
                if (level instanceof ServerLevel serverLevel)
                {
                    spawnNutrientEffect(serverLevel, dose.target(), fertilizer);
                }
            }
            appliedAny = true;
            if (lastKind == null)
            {
                lastKind = source.kind();
            }
        }

        if (lastKind != null)
        {
            setLiquidKind(lastKind);
        }
        if (appliedAny)
        {
            level.playSound(null, worldPosition, TFCSounds.FERTILIZER_USE.get(),
                net.minecraft.sounds.SoundSource.BLOCKS, 0.35f, 1f);
            setActive(true);
        }
        else
        {
            setActive(false);
        }
    }

    /**
     * Picks one source for this farmland's most deficient nutrient and returns
     * the amount of liquid to drain this pulse. The amount is capped by the
     * normal mode dose, so precise filling takes several pulses instead of
     * suddenly draining a large volume.
     */
    @Nullable
    private SmartChoice chooseSmartSource(FarmlandTarget target, List<FertilizerNetwork.Source> sources, double cap)
    {
        final IFarmland farmland = target.farmland();
        final float n = nutrient(farmland, NutrientType.NITROGEN);
        final float p = nutrient(farmland, NutrientType.PHOSPHOROUS);
        final float k = nutrient(farmland, NutrientType.POTASSIUM);
        if (n >= DEFICIT_FULL_LEVEL && p >= DEFICIT_FULL_LEVEL && k >= DEFICIT_FULL_LEVEL)
        {
            return null;
        }

        final NutrientType limiting = n <= p && n <= k
            ? NutrientType.NITROGEN
            : p <= k ? NutrientType.PHOSPHOROUS : NutrientType.POTASSIUM;
        final float deficit = PRECISE_TARGET_LEVEL - nutrient(farmland, limiting);
        if (deficit <= 0)
        {
            return null;
        }

        SmartChoice best = null;
        double bestScore = -Double.MAX_VALUE;
        double bestDistance = Double.MAX_VALUE;
        for (FertilizerNetwork.Source source : sources)
        {
            final double rate = nutrient(source.profile(), limiting) * target.bonus() / 1000.0;
            if (rate <= 0)
            {
                continue;
            }
            final double dose = Math.min(cap, deficit / rate);
            if (dose <= 0)
            {
                continue;
            }

            // How much of the limiting nutrient this pulse can actually add,
            // minus a penalty for overflowing the other two nutrients.
            final double primary = Math.min(deficit, dose * rate);
            double waste = 0;
            for (NutrientType other : NutrientType.values())
            {
                if (other == limiting)
                {
                    continue;
                }
                final double added = nutrient(source.profile(), other) * target.bonus() / 1000.0 * dose;
                waste += Math.max(0, nutrient(farmland, other) + added - PRECISE_TARGET_LEVEL);
            }
            final double score = primary - waste * 0.5;
            final double distance = source.pos().distSqr(worldPosition);
            if (score > bestScore + 1e-9
                || (Math.abs(score - bestScore) <= 1e-9 && distance < bestDistance))
            {
                bestScore = score;
                bestDistance = distance;
                best = new SmartChoice(source, dose, limiting);
            }
        }
        return best;
    }

    private static double mbPerFarmland(DripEmitterBlock.Mode mode)
    {
        return switch (mode)
        {
            case SPRAY -> Config.SPRAY_MB_PER_FARMLAND.get();
            case SIDE -> Config.SIDE_MB_PER_FARMLAND.get();
            case DRIP -> Config.DRIP_MB_PER_FARMLAND.get();
        };
    }

    private static float nutrient(IFarmland farmland, NutrientType type)
    {
        return farmland.getNutrient(type);
    }

    private static float nutrient(LiquidFertilizerProfile.Profile profile, NutrientType type)
    {
        return switch (type)
        {
            case NITROGEN -> profile.nitrogen();
            case PHOSPHOROUS -> profile.phosphorus();
            case POTASSIUM -> profile.potassium();
        };
    }

    private DripEmitterStatus getSmartStatus()
    {
        if (level == null || !FertilizerNetwork.hasAdjacentNode(level, worldPosition))
        {
            return DripEmitterStatus.NO_PIPE;
        }
        final List<FarmlandTarget> targets = collectFarmland();
        if (targets.isEmpty())
        {
            return DripEmitterStatus.NO_TARGET;
        }
        final List<FertilizerNetwork.Source> sources = FertilizerNetwork.findSources(
            level, worldPosition, Math.max(1, Config.FERTIGATION_MAX_PIPE_LENGTH.get()));
        if (sources.isEmpty())
        {
            return DripEmitterStatus.NO_SOURCE;
        }

        final double cap = mbPerFarmland(getBlockState().getValue(DripEmitterBlock.MODE));
        boolean hasDeficit = false;
        for (FarmlandTarget target : targets)
        {
            final IFarmland farmland = target.farmland();
            if (farmland.getNutrient(NutrientType.NITROGEN) >= DEFICIT_FULL_LEVEL
                && farmland.getNutrient(NutrientType.PHOSPHOROUS) >= DEFICIT_FULL_LEVEL
                && farmland.getNutrient(NutrientType.POTASSIUM) >= DEFICIT_FULL_LEVEL)
            {
                continue;
            }
            hasDeficit = true;
            if (chooseSmartSource(target, sources, cap) != null)
            {
                return DripEmitterStatus.WORKING;
            }
        }
        return hasDeficit ? DripEmitterStatus.NO_USABLE_SOURCE : DripEmitterStatus.ALL_FULL;
    }

    private List<FarmlandTarget> collectFarmland()
    {
        final List<FarmlandTarget> targets = new ArrayList<>();
        if (level == null)
        {
            return targets;
        }

        final BlockState current = getBlockState();
        final DripEmitterBlock.Mode mode = current.getValue(DripEmitterBlock.MODE);
        final int radius = switch (mode)
        {
            case SPRAY -> Math.max(0, Config.SPRAY_EMITTER_RADIUS.get());
            case SIDE -> Math.max(1, Config.SIDE_EMITTER_RADIUS.get());
            case DRIP -> Math.max(0, Config.DRIP_EMITTER_RADIUS.get());
        };
        final int depth = switch (mode)
        {
            case SPRAY -> Math.max(1, Config.SPRAY_EMITTER_DEPTH.get());
            case SIDE -> Math.max(1, Config.SIDE_EMITTER_DEPTH.get());
            case DRIP -> Math.max(1, Config.DRIP_EMITTER_DEPTH.get());
        };
        final BlockPos min = worldPosition.offset(-radius, -depth, -radius);
        final BlockPos max = worldPosition.offset(radius, -1, radius);

        for (BlockPos pos : BlockPos.betweenClosed(min, max))
        {
            if (mode == DripEmitterBlock.Mode.SIDE)
            {
                // Side mode is a ring around the emitter at the same level:
                // the four directly adjacent columns when radius is 1. Never
                // include the emitter's own column.
                final int dx = Math.abs(pos.getX() - worldPosition.getX());
                final int dz = Math.abs(pos.getZ() - worldPosition.getZ());
                if (dx + dz == 0 || dx + dz > radius)
                {
                    continue;
                }
            }
            if (!level.isLoaded(pos))
            {
                continue;
            }
            final BlockEntity be = level.getBlockEntity(pos);
            if (!(be instanceof IFarmland farmland) || farmland.isMaxedOut())
            {
                continue;
            }
            if (Config.DRIP_ONLY_WITH_CROP.get()
                && !(level.getBlockState(pos.above()).getBlock() instanceof ICropBlock))
            {
                continue;
            }
            final BlockState farmlandState = level.getBlockState(pos);
            targets.add(new FarmlandTarget(pos.immutable(), farmland,
                CropHelpers.getSoilModifier(farmlandState)));
        }
        return targets;
    }

    /**
     * Returns 0 only when all three nutrients are at or above the full
     * threshold; otherwise returns the normal per-farmland dose. Because every
     * liquid fertilizer carries all three nutrients, dosing by a single
     * missing nutrient would throttle the others; mixed fertilizer only saves
     * by stopping entirely once the soil is full.
     */
    private static double deficitDose(FarmlandTarget target, double cap)
    {
        if (target.bonus() <= 0)
        {
            return 0;
        }
        final IFarmland farmland = target.farmland();
        final boolean allFull =
            farmland.getNutrient(NutrientType.NITROGEN) >= DEFICIT_FULL_LEVEL
                && farmland.getNutrient(NutrientType.PHOSPHOROUS) >= DEFICIT_FULL_LEVEL
                && farmland.getNutrient(NutrientType.POTASSIUM) >= DEFICIT_FULL_LEVEL;
        return allFull ? 0 : cap;
    }

    private DoseTarget nearestTarget(List<DoseTarget> targets)
    {
        DoseTarget nearest = targets.get(0);
        double bestDistance = Double.MAX_VALUE;
        for (DoseTarget target : targets)
        {
            final double distance = target.target().pos().distSqr(worldPosition);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                nearest = target;
            }
        }
        return nearest;
    }

    private void spawnNutrientEffect(ServerLevel serverLevel, FarmlandTarget target, Fertilizer fertilizer)
    {
        BlockPos effectPos = target.pos().above();
        final BlockState cropState = level.getBlockState(effectPos);
        if (cropState.getBlock() instanceof DoubleCropBlock
            && cropState.getValue(DoubleCropBlock.PART) == DoubleCropBlock.Part.BOTTOM)
        {
            final BlockPos topPos = effectPos.above();
            final BlockState topState = level.getBlockState(topPos);
            if (topState.getBlock() instanceof DoubleCropBlock
                && topState.getValue(DoubleCropBlock.PART) == DoubleCropBlock.Part.TOP)
            {
                effectPos = topPos;
            }
        }
        IFarmland.addNutrientParticles(serverLevel, effectPos, fertilizer);
    }

    public DripEmitterStatus getStatus()
    {
        if (smart)
        {
            return getSmartStatus();
        }
        if (level == null || !FertilizerNetwork.hasAdjacentNode(level, worldPosition))
        {
            return DripEmitterStatus.NO_PIPE;
        }
        if (collectFarmland().isEmpty())
        {
            return DripEmitterStatus.NO_TARGET;
        }
        final List<FertilizerNetwork.Source> sources = FertilizerNetwork.findSources(
            level, worldPosition, Math.max(1, Config.FERTIGATION_MAX_PIPE_LENGTH.get()));
        if (sources.isEmpty())
        {
            return DripEmitterStatus.NO_SOURCE;
        }
        if (hasMultipleFertilizerKinds(sources))
        {
            return DripEmitterStatus.MULTIPLE_FERTILIZER_TYPES;
        }
        return DripEmitterStatus.WORKING;
    }

    private static boolean hasMultipleFertilizerKinds(List<FertilizerNetwork.Source> sources)
    {
        final LiquidFertilizerKind first = sources.get(0).kind();
        for (FertilizerNetwork.Source source : sources)
        {
            if (source.kind() != first)
            {
                return true;
            }
        }
        return false;
    }

    private FertilizerNetwork.Source nearestSource(List<FertilizerNetwork.Source> sources)
    {
        FertilizerNetwork.Source nearest = sources.get(0);
        double bestDistance = Double.MAX_VALUE;
        for (FertilizerNetwork.Source source : sources)
        {
            final double distance = source.pos().distSqr(worldPosition);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                nearest = source;
            }
        }
        return nearest;
    }

    /**
     * Stores the liquid type on the block state so the client can tint the
     * drip particles. Only sends a block update when the type actually changes.
     */
    private void setLiquidKind(LiquidFertilizerKind kind)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.getBlock() instanceof DripEmitterBlock && state.getValue(DripEmitterBlock.LIQUID) != kind)
        {
            level.setBlock(worldPosition, state.setValue(DripEmitterBlock.LIQUID, kind), Block.UPDATE_CLIENTS);
        }
    }

    private void setActive(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.getBlock() instanceof DripEmitterBlock && state.getValue(DripEmitterBlock.ACTIVE) != active)
        {
            level.setBlock(worldPosition, state.setValue(DripEmitterBlock.ACTIVE, active), Block.UPDATE_CLIENTS);
        }
    }

    private record FarmlandTarget(BlockPos pos, IFarmland farmland, float bonus) {}

    private record DoseTarget(FarmlandTarget target, double dose) {}

    private record SmartChoice(FertilizerNetwork.Source source, double dose, NutrientType nutrient) {}

    private record SmartDose(FarmlandTarget target, double dose, double efficiency, FertilizerNetwork.Source source) {}
}
