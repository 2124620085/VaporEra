package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

final class CompostCrisisState
{
    static final int GAP_TICKS = 2_000;
    static final int MAX_CRISIS_COUNT = 3;

    private final CompostCrisis type;
    private final int triggerTick;
    private final int tolerance;
    private int warningTicks;
    private int remaining;
    private int stableTicks;
    private boolean revealed;

    private CompostCrisisState(CompostCrisis type, int triggerTick, int tolerance)
    {
        this.type = type;
        this.triggerTick = triggerTick;
        this.tolerance = tolerance;
        remaining = tolerance;
    }

    static List<CompostCrisisState> roll(RandomSource random, double ambient, int batchTicks)
    {
        return roll(random, ambient, batchTicks, false);
    }

    static List<CompostCrisisState> roll(RandomSource random, double ambient, int batchTicks, boolean powered)
    {
        return roll(random, ambient, batchTicks, powered, MAX_CRISIS_COUNT);
    }

    static List<CompostCrisisState> roll(RandomSource random, double ambient, int batchTicks, boolean powered, int maxCrises)
    {
        final int count = random.nextInt((powered ? Math.min(1, maxCrises) : maxCrises) + 1);
        final EnumSet<CompostCrisis> types = powered
            ? EnumSet.of(CompostCrisis.HEAT_WAVE, CompostCrisis.DROUGHT)
            : EnumSet.allOf(CompostCrisis.class);
        final List<CompostCrisisState> plan = new ArrayList<>(count);
        final int[] min = {20, 45, 70};
        final int[] max = {30, 60, 85};
        final double low = Config.COMPOST_TOWER_CRISIS_TOLERANCE_MIN.get();
        final double high = Math.max(low, Config.COMPOST_TOWER_CRISIS_TOLERANCE_MAX.get());
        for (int index = 0; index < count; index++)
        {
            int weight = 0;
            for (CompostCrisis type : types)
            {
                weight += type.weight(ambient);
            }
            int choice = random.nextInt(weight);
            CompostCrisis selected = null;
            for (CompostCrisis type : types)
            {
                choice -= type.weight(ambient);
                if (choice < 0)
                {
                    selected = type;
                    break;
                }
            }
            types.remove(selected);
            final int percent = min[index] + random.nextInt(max[index] - min[index] + 1);
            final int tolerance = Math.max(1, (int) Math.round(batchTicks * Mth.lerp(random.nextDouble(), low, high)));
            plan.add(new CompostCrisisState(selected, batchTicks * percent / 100, tolerance));
        }
        return List.copyOf(plan);
    }

    CompostCrisis type() { return type; }
    int remaining() { return remaining; }
    int remainingPercent() { return (int) (100L * remaining / tolerance); }
    int warningTicks() { return warningTicks; }
    boolean revealed() { return revealed; }
    boolean influencing() { return revealed && warningTicks == 0; }

    boolean reveal(int progress)
    {
        if (revealed || progress < triggerTick)
        {
            return false;
        }
        revealed = true;
        warningTicks = Config.COMPOST_TOWER_CRISIS_WARNING_TICKS.get();
        return true;
    }

    boolean advanceWarning()
    {
        return --warningTicks == 0;
    }

    boolean inRange(double value)
    {
        return value >= type.lower() && value <= type.upper();
    }

    Result advanceImpact(double value)
    {
        if (inRange(value))
        {
            return ++stableTicks >= Config.COMPOST_TOWER_CRISIS_STABLE_TICKS.get() ? Result.RESOLVED : Result.NONE;
        }
        stableTicks = 0;
        final int previous = remaining--;
        if (remaining == 0) return Result.FAILED;
        if (previous * 4L > tolerance && remaining * 4L <= tolerance) return Result.QUARTER;
        if (previous * 2L > tolerance && remaining * 2L <= tolerance) return Result.HALF;
        return Result.NONE;
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putString("Type", type.name());
        tag.putInt("Trigger", triggerTick);
        tag.putInt("Tolerance", tolerance);
        tag.putInt("Remaining", remaining);
        tag.putInt("Warning", warningTicks);
        tag.putInt("Stable", stableTicks);
        tag.putBoolean("Revealed", revealed);
        return tag;
    }

    static CompostCrisisState load(CompoundTag tag)
    {
        final CompostCrisis type = CompostCrisis.valueOf(tag.getString("Type"));
        final CompostCrisisState state = new CompostCrisisState(type, Math.max(0, tag.getInt("Trigger")),
            Math.max(1, tag.getInt("Tolerance")));
        state.remaining = Mth.clamp(tag.getInt("Remaining"), 1, state.tolerance);
        state.warningTicks = Math.max(0, tag.getInt("Warning"));
        state.stableTicks = Math.max(0, tag.getInt("Stable"));
        state.revealed = tag.getBoolean("Revealed");
        return state;
    }

    enum Result
    {
        NONE, RESOLVED, HALF, QUARTER, FAILED
    }
}
