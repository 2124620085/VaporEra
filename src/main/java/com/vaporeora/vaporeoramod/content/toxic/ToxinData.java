package com.vaporeora.vaporeoramod.content.toxic;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/**
 * Persistent per-player toxin state, stored in the player's NeoForge persistent
 * data so it survives logout, death and dimension changes.
 * <p>
 * Acute doses are the short-term toxin build-up used by the roasting furnace.
 * Chronic points are long-term damage; treatment reduces them one point per
 * daily dose, while natural recovery is deliberately very slow.
 */
public final class ToxinData
{
    public static final String ROOT = "vaporeora_toxins";

    private static final String ACUTE = "acute";
    private static final String CHRONIC = "chronic";
    private static final String LAST_EXPOSURE_DAY = "last_exposure_day";
    private static final String LAST_CHRONIC_DAY = "last_chronic_day";
    private static final String LAST_NATURAL_HEAL_DAY = "last_natural_heal_day";
    private static final String LAST_COURSE_DAY = "last_course_day";
    private static final String ACTIVE_UNTIL = "active_until";

    private final CompoundTag root;

    private ToxinData(CompoundTag root)
    {
        this.root = root;
    }

    public static ToxinData get(Player player)
    {
        final CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(ROOT, Tag.TAG_COMPOUND))
        {
            persistent.put(ROOT, new CompoundTag());
        }
        return new ToxinData(persistent.getCompound(ROOT));
    }

    private static String key(RoastingHazard hazard)
    {
        return hazard.getSerializedName();
    }

    private CompoundTag section(String name)
    {
        if (!root.contains(name, Tag.TAG_COMPOUND))
        {
            root.put(name, new CompoundTag());
        }
        return root.getCompound(name);
    }

    public int getAcute(RoastingHazard hazard)
    {
        return section(ACUTE).getInt(key(hazard));
    }

    public void setAcute(RoastingHazard hazard, int amount)
    {
        section(ACUTE).putInt(key(hazard), Math.max(0, amount));
    }

    public void addAcute(RoastingHazard hazard, int amount)
    {
        setAcute(hazard, getAcute(hazard) + amount);
    }

    public void multiplyAcute(RoastingHazard hazard, double factor)
    {
        setAcute(hazard, (int) Math.round(getAcute(hazard) * factor));
    }

    public void multiplyAllAcute(double factor)
    {
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (hazard != RoastingHazard.NONE)
            {
                multiplyAcute(hazard, factor);
            }
        }
    }

    public void decayAcute(int amount)
    {
        if (amount <= 0)
        {
            return;
        }
        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (hazard != RoastingHazard.NONE)
            {
                setAcute(hazard, Math.max(0, getAcute(hazard) - amount));
            }
        }
    }

    public int getChronic(RoastingHazard hazard)
    {
        return section(CHRONIC).getInt(key(hazard));
    }

    public void setChronic(RoastingHazard hazard, int points)
    {
        section(CHRONIC).putInt(key(hazard), Math.max(0, points));
    }

    public int getStage(RoastingHazard hazard)
    {
        if (!Config.CHRONIC_POISONING_ENABLED.get() || !hazard.causesChronic())
        {
            return 0;
        }
        final int points = getChronic(hazard);
        final int stage1 = Config.CHRONIC_STAGE_1_POINTS.get();
        final int stage2 = Math.max(stage1 + 1, Config.CHRONIC_STAGE_2_POINTS.get());
        final int stage3 = Math.max(stage2 + 1, Config.CHRONIC_STAGE_3_POINTS.get());
        if (points >= stage3)
        {
            return 3;
        }
        if (points >= stage2)
        {
            return 2;
        }
        return points >= stage1 ? 1 : 0;
    }

    public long getLastExposureDay(RoastingHazard hazard)
    {
        final CompoundTag tag = section(LAST_EXPOSURE_DAY);
        return tag.contains(key(hazard)) ? tag.getLong(key(hazard)) : -1L;
    }

    public void markExposure(ServerPlayer player, RoastingHazard hazard)
    {
        section(LAST_EXPOSURE_DAY).putLong(key(hazard), currentDay(player));
    }

    /**
     * Adds at most one chronic point per TFC day, so a single bad afternoon
     * cannot instantly push a player into stage III.
     */
    public boolean tryAddChronicPoint(ServerPlayer player, RoastingHazard hazard)
    {
        if (!Config.CHRONIC_POISONING_ENABLED.get() || !hazard.causesChronic())
        {
            return false;
        }
        final long day = currentDay(player);
        final CompoundTag lastDays = section(LAST_CHRONIC_DAY);
        if (lastDays.contains(key(hazard)) && lastDays.getLong(key(hazard)) >= day)
        {
            return false;
        }
        setChronic(hazard, getChronic(hazard) + 1);
        lastDays.putLong(key(hazard), day);
        return true;
    }

    /**
     * Very slow natural recovery: one chronic point per configured number of
     * TFC days, and only if the player has not been exposed recently.
     */
    public void naturalHeal(ServerPlayer player)
    {
        if (!Config.CHRONIC_POISONING_ENABLED.get())
        {
            return;
        }
        final long day = currentDay(player);
        final int healDays = Math.max(1, Config.CHRONIC_NATURAL_HEAL_DAYS.get());
        final CompoundTag lastHeal = section(LAST_NATURAL_HEAL_DAY);

        for (RoastingHazard hazard : RoastingHazard.values())
        {
            if (hazard == RoastingHazard.NONE || getChronic(hazard) <= 0)
            {
                continue;
            }
            final long lastExposure = getLastExposureDay(hazard);
            final long lastHealDay = lastHeal.contains(key(hazard)) ? lastHeal.getLong(key(hazard)) : -1L;
            if (day - lastExposure >= healDays && day - lastHealDay >= healDays)
            {
                setChronic(hazard, getChronic(hazard) - 1);
                lastHeal.putLong(key(hazard), day);
            }
        }
    }

    /**
     * Marks the exact toxin whose symptom was just applied. The symptom effects
     * themselves overlap (weakness/nausea are shared), so they cannot be used
     * to tell one fume from another; this timestamp can.
     */
    public void markSymptoms(ServerPlayer player, RoastingHazard hazard, int durationTicks)
    {
        section(ACTIVE_UNTIL).putLong(key(hazard),
            player.level().getGameTime() + Math.max(1, durationTicks));
    }

    public boolean isSymptomActive(Player player, RoastingHazard hazard)
    {
        final CompoundTag tag = section(ACTIVE_UNTIL);
        return tag.contains(key(hazard)) && player.level().getGameTime() < tag.getLong(key(hazard));
    }

    public void clearSymptoms(RoastingHazard hazard)
    {
        section(ACTIVE_UNTIL).putLong(key(hazard), 0L);
    }

    public void halveSymptoms(ServerPlayer player, RoastingHazard hazard)
    {
        final CompoundTag tag = section(ACTIVE_UNTIL);
        if (!tag.contains(key(hazard)))
        {
            return;
        }
        final long now = player.level().getGameTime();
        final long until = tag.getLong(key(hazard));
        if (until <= now)
        {
            return;
        }
        tag.putLong(key(hazard), now + Math.max(20L, (until - now) / 2L));
    }

    public boolean isCourseTakenToday(ServerPlayer player, RoastingHazard hazard)
    {
        final CompoundTag lastCourse = section(LAST_COURSE_DAY);
        return lastCourse.contains(key(hazard)) && lastCourse.getLong(key(hazard)) >= currentDay(player);
    }

    public boolean isExposedToday(ServerPlayer player, RoastingHazard hazard)
    {
        return getLastExposureDay(hazard) >= currentDay(player);
    }

    public CourseResult tryCourseDose(ServerPlayer player, RoastingHazard hazard)
    {
        if (getChronic(hazard) <= 0)
        {
            return CourseResult.NO_CHRONIC;
        }

        final long day = currentDay(player);
        final CompoundTag lastCourse = section(LAST_COURSE_DAY);
        if (lastCourse.contains(key(hazard)) && lastCourse.getLong(key(hazard)) >= day)
        {
            return CourseResult.ALREADY_TODAY;
        }
        final long lastExposure = getLastExposureDay(hazard);
        if (lastExposure >= 0 && lastExposure >= day)
        {
            return CourseResult.PAUSED_EXPOSURE;
        }

        setChronic(hazard, getChronic(hazard) - 1);
        lastCourse.putLong(key(hazard), day);
        return CourseResult.OK;
    }

    private static long currentDay(ServerPlayer player)
    {
        return Calendars.get(player.level()).getTotalCalendarDays();
    }

    public enum CourseResult
    {
        OK,
        NO_CHRONIC,
        ALREADY_TODAY,
        PAUSED_EXPOSURE
    }
}
