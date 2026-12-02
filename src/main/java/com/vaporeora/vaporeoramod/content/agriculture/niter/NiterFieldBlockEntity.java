package com.vaporeora.vaporeoramod.content.agriculture.niter;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.dries007.tfc.util.calendar.Calendars;
import net.dries007.tfc.util.calendar.ICalendar;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Simplified niter field. Production is bound to a three-day care cycle:
 * the field works for three TFC calendar days, then pauses until the player
 * applies one urine container and turns the soil once. Completing both resets
 * the cycle and restores all internal values to their best state.
 *
 * The old continuous moisture/aeration/alkalinity/nutrient maintenance is gone;
 * those values are now derived from the elapsed fraction of the care cycle.
 */
public class NiterFieldBlockEntity extends BlockEntity
{
    public static final int CARE_INTERVAL_DAYS = 3;
    private static final float MOISTURE_START = 50f;
    private static final float MOISTURE_END = 20f;
    private static final float AERATION_START = 100f;
    private static final float AERATION_END = 30f;
    private static final float ALKALINITY_START = 60f;
    private static final float ALKALINITY_END = 40f;
    private static final float NUTRIENT_START = 50f;
    private static final float NUTRIENT_END = 40f;

    private float nitrate;
    private int checks;
    private long lastCareTick = -1L;
    private boolean urineDone;
    private boolean turned;

    public NiterFieldBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.NITER_FIELD.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (level.getGameTime() % Config.NITER_FIELD_TICK_INTERVAL.get() != 0)
        {
            return;
        }

        if (lastCareTick < 0L)
        {
            lastCareTick = calendarTicks();
        }

        final BlockPos topPos = worldPosition.above();
        final BlockState topState = level.getBlockState(topPos);
        final int richLayers = topState.getBlock() instanceof RichNitrateSoilBlock
            ? topState.getValue(RichNitrateSoilBlock.LAYERS) : 0;
        final boolean topBlocked = !topState.isAir() && !(topState.getBlock() instanceof RichNitrateSoilBlock);

        if (checks >= Config.NITER_FIELD_MAX_CHECKS.get())
        {
            NiterFieldBlock.convertToDirt(level, worldPosition);
            return;
        }
        if (!hasValidWalls() || richLayers >= 8 || topBlocked || progress() >= 1f)
        {
            syncState(false);
            setChanged();
            return;
        }

        // Shade replaces rain: with no rich soil on top, direct light > 6
        // stops work and light 5-6 reduces output. A rich soil layer shades
        // the field, so the check is skipped once it exists.
        final int light = richLayers == 0 ? level.getMaxLocalRawBrightness(topPos) : 0;
        if (richLayers == 0 && light > 6)
        {
            syncState(false);
            setChanged();
            return;
        }
        final double lightMultiplier = richLayers == 0 && light > 4 ? 0.5 : 1.0;

        final int neighbors = countNeighbors();
        final double efficiency = efficiency(progress()) * lightMultiplier;
        final double rate = Config.NITER_FIELD_NITRATE_PER_TICK.get()
            * efficiency
            * (1.0 + neighbors * Config.NITER_FIELD_NEIGHBOR_RATE_BONUS.get());
        nitrate = Math.min(100f, nitrate + (float) rate);

        if (nitrate >= Config.NITER_FIELD_NITRATE_THRESHOLD.get() && checks < Config.NITER_FIELD_MAX_CHECKS.get())
        {
            performCheck(level, neighbors);
            if (level.getBlockState(worldPosition).getBlock() != ModBlocks.NITER_FIELD.get())
            {
                return;
            }
        }

        syncState(true);
        setChanged();
    }

    public boolean applyUrine()
    {
        if (urineDone)
        {
            return false;
        }
        urineDone = true;
        setChanged();
        completeCareIfReady();
        return true;
    }

    public boolean applyTurn()
    {
        if (turned)
        {
            return false;
        }
        turned = true;
        setChanged();
        completeCareIfReady();
        return true;
    }

    public boolean isUrineDone()
    {
        return urineDone;
    }

    public boolean isTurned()
    {
        return turned;
    }

    private void completeCareIfReady()
    {
        if (urineDone && turned && level != null && !level.isClientSide)
        {
            lastCareTick = calendarTicks();
            urineDone = false;
            turned = false;
            setChanged();
            syncState(true);
        }
    }

    public Component getStatus()
    {
        if (level == null)
        {
            return Component.translatable("message.vaporeora.niter_field.working", 0);
        }

        if (!hasValidWalls())
        {
            return Component.translatable("message.vaporeora.niter_field.walls");
        }

        final BlockPos topPos = worldPosition.above();
        final BlockState topState = level.getBlockState(topPos);
        final int richLayers = topState.getBlock() instanceof RichNitrateSoilBlock
            ? topState.getValue(RichNitrateSoilBlock.LAYERS) : 0;
        if (richLayers >= 8)
        {
            return Component.translatable("message.vaporeora.niter_field.full");
        }
        if (!topState.isAir() && !(topState.getBlock() instanceof RichNitrateSoilBlock))
        {
            return Component.translatable("message.vaporeora.niter_field.blocked");
        }

        final float progress = progress();
        if (progress >= 1f)
        {
            if (!urineDone && !turned)
            {
                return Component.translatable("message.vaporeora.niter_field.care_both");
            }
            if (!urineDone)
            {
                return Component.translatable("message.vaporeora.niter_field.care_urine");
            }
            return Component.translatable("message.vaporeora.niter_field.care_turn");
        }

        final int days = daysUntilCare();
        if (richLayers == 0)
        {
            final int light = level.getMaxLocalRawBrightness(topPos);
            if (light > 6)
            {
                return Component.translatable("message.vaporeora.niter_field.light");
            }
            if (light > 4)
            {
                return Component.translatable("message.vaporeora.niter_field.working_reduced", days);
            }
        }
        return Component.translatable("message.vaporeora.niter_field.working", days);
    }

    private void performCheck(Level level, int neighbors)
    {
        checks++;
        nitrate = Math.max(0f, nitrate - Config.NITER_FIELD_CHECK_COST.get().floatValue());

        final double chance = Math.min(0.95,
            Config.NITER_FIELD_CHAIN_CHANCE.get()
                + neighbors * Config.NITER_FIELD_NEIGHBOR_CHANCE_BONUS.get());
        if (level.random.nextDouble() < chance)
        {
            addRichSoilLayer(level);
        }

        if (checks >= Config.NITER_FIELD_MAX_CHECKS.get())
        {
            NiterFieldBlock.convertToDirt(level, worldPosition);
            return;
        }
        setChanged();
    }

    private void addRichSoilLayer(Level level)
    {
        final BlockPos topPos = worldPosition.above();
        final BlockState top = level.getBlockState(topPos);
        if (top.isAir())
        {
            level.setBlockAndUpdate(topPos,
                ModBlocks.RICH_NITRATE_SOIL.get().defaultBlockState()
                    .setValue(RichNitrateSoilBlock.LAYERS, 1));
        }
        else if (top.getBlock() instanceof RichNitrateSoilBlock)
        {
            final int layers = top.getValue(RichNitrateSoilBlock.LAYERS);
            if (layers < 8)
            {
                level.setBlockAndUpdate(topPos, top.setValue(RichNitrateSoilBlock.LAYERS, layers + 1));
            }
        }
        else
        {
            return;
        }
        level.playSound(null, worldPosition, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.7f, 1.0f);
    }

    private int countNeighbors()
    {
        if (level == null)
        {
            return 0;
        }
        int neighbors = 0;
        for (Direction direction : Direction.Plane.HORIZONTAL)
        {
            if (level.getBlockState(worldPosition.relative(direction)).getBlock() instanceof NiterFieldBlock)
            {
                neighbors++;
            }
        }
        return neighbors;
    }

    private boolean hasValidWalls()
    {
        if (level == null)
        {
            return false;
        }
        for (Direction direction : Direction.Plane.HORIZONTAL)
        {
            final BlockPos neighborPos = worldPosition.relative(direction);
            final BlockState neighbor = level.getBlockState(neighborPos);
            if (!neighbor.isCollisionShapeFullBlock(level, neighborPos) || !neighbor.getFluidState().isEmpty())
            {
                return false;
            }
        }
        return true;
    }

    private int daysUntilCare()
    {
        final long interval = careIntervalTicks();
        final long since = lastCareTick < 0L ? 0L : Math.max(0L, calendarTicks() - lastCareTick);
        final long remaining = Math.max(0L, interval - since);
        return (int) Math.ceil(remaining / (double) ICalendar.CALENDAR_TICKS_IN_DAY);
    }

    private float progress()
    {
        if (lastCareTick < 0L)
        {
            return 0f;
        }
        final long interval = careIntervalTicks();
        if (interval <= 0L)
        {
            return 1f;
        }
        final long elapsed = Math.max(0L, calendarTicks() - lastCareTick);
        return Math.min(1f, elapsed / (float) interval);
    }

    private long careIntervalTicks()
    {
        return (long) Config.NITER_FIELD_CARE_INTERVAL_DAYS.get() * ICalendar.CALENDAR_TICKS_IN_DAY;
    }

    private long calendarTicks()
    {
        return level == null ? 0L : Calendars.get(level).getCalendarTicks();
    }

    private double efficiency(float progress)
    {
        final float moisture = lerp(MOISTURE_START, MOISTURE_END, progress);
        final float aeration = lerp(AERATION_START, AERATION_END, progress);
        final float alkalinity = lerp(ALKALINITY_START, ALKALINITY_END, progress);
        final float nutrient = lerp(NUTRIENT_START, NUTRIENT_END, progress);
        return rangeFactor(moisture, 40f, 60f, 20f, 80f)
            * (aeration >= 60f ? 1.0 : aeration >= 30f ? 0.6 : 0.0)
            * rangeFactor(alkalinity, 40f, 70f, 20f, 80f)
            * rangeFactor(nutrient, 40f, 60f, 20f, 80f);
    }

    private static float lerp(float start, float end, float progress)
    {
        return start + (end - start) * progress;
    }

    private static double rangeFactor(float value, float min, float max, float outerMin, float outerMax)
    {
        if (value >= min && value <= max)
        {
            return 1.0;
        }
        if ((value >= outerMin && value < min) || (value > max && value <= outerMax))
        {
            return 0.6;
        }
        return 0.0;
    }

    private void syncState(boolean working)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (!(state.getBlock() instanceof NiterFieldBlock))
        {
            return;
        }
        final int nitrateLevel = nitrate >= 75f ? 3 : nitrate >= 50f ? 2 : nitrate >= 25f ? 1 : 0;
        if (state.getValue(NiterFieldBlock.NITRATE) != nitrateLevel || state.getValue(NiterFieldBlock.WORKING) != working)
        {
            level.setBlock(worldPosition,
                state.setValue(NiterFieldBlock.NITRATE, nitrateLevel).setValue(NiterFieldBlock.WORKING, working),
                Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        nitrate = tag.getFloat("Nitrate");
        checks = tag.getInt("Checks");
        lastCareTick = tag.contains("LastCare") ? tag.getLong("LastCare") : -1L;
        urineDone = tag.getBoolean("UrineDone");
        turned = tag.getBoolean("Turned");
    }

    @Override
    public void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putFloat("Nitrate", nitrate);
        tag.putInt("Checks", checks);
        tag.putLong("LastCare", lastCareTick);
        tag.putBoolean("UrineDone", urineDone);
        tag.putBoolean("Turned", turned);
    }
}
