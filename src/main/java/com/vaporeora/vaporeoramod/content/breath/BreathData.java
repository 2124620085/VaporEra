package com.vaporeora.vaporeoramod.content.breath;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/**
 * Persistent per-player breath state. Oxygen is stored as a float so the
 * interpolated drain rates can be applied smoothly even though the manager
 * only ticks once per second.
 */
public final class BreathData
{
    public static final String ROOT = "vaporeora_breath";

    private static final String OXYGEN = "oxygen";
    private static final String LAST_ENVIRONMENT = "last_environment";
    private static final String LAST_WARNING = "last_warning";
    private static final String GRACE_UNTIL = "grace_until";
    private static final String LAST_DAMAGE = "last_damage";

    private final CompoundTag root;

    private BreathData(CompoundTag root)
    {
        this.root = root;
    }

    public static BreathData get(Player player)
    {
        final CompoundTag persistent = player.getPersistentData();
        if (!persistent.contains(ROOT, Tag.TAG_COMPOUND))
        {
            persistent.put(ROOT, new CompoundTag());
        }
        return new BreathData(persistent.getCompound(ROOT));
    }

    public float getOxygen(float fallback)
    {
        return root.contains(OXYGEN) ? root.getFloat(OXYGEN) : fallback;
    }

    public void setOxygen(float oxygen)
    {
        root.putFloat(OXYGEN, Math.max(0.0F, oxygen));
    }

    public int getLastEnvironment()
    {
        return root.contains(LAST_ENVIRONMENT) ? root.getInt(LAST_ENVIRONMENT) : -1;
    }

    public void setLastEnvironment(int ordinal)
    {
        root.putInt(LAST_ENVIRONMENT, ordinal);
    }

    public int getLastWarning()
    {
        return root.contains(LAST_WARNING) ? root.getInt(LAST_WARNING) : 0;
    }

    public void setLastWarning(int warning)
    {
        root.putInt(LAST_WARNING, warning);
    }

    public long getGraceUntil()
    {
        return root.contains(GRACE_UNTIL) ? root.getLong(GRACE_UNTIL) : 0L;
    }

    public void setGraceUntil(long gameTime)
    {
        root.putLong(GRACE_UNTIL, Math.max(0L, gameTime));
    }

    public long getLastDamage()
    {
        return root.contains(LAST_DAMAGE) ? root.getLong(LAST_DAMAGE) : 0L;
    }

    public void setLastDamage(long gameTime)
    {
        root.putLong(LAST_DAMAGE, Math.max(0L, gameTime));
    }

    public void reset(float oxygen, long graceUntil)
    {
        setOxygen(oxygen);
        setGraceUntil(graceUntil);
        setLastDamage(0L);
        setLastWarning(0);
        setLastEnvironment(-1);
    }
}
