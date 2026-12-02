package com.vaporeora.vaporeoramod.recipe;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * Kind of flue dust carried out of a roasting recipe.
 *
 * The chamber stores the dust as a mixture, not as separate item slots, so
 * several furnaces running different recipes can share one chamber without
 * blocking each other. The mixture is exported as one NBT-tagged
 * {@code vaporeora:flue_dust} item; a future ash can / separator will split it
 * into the individual dusts.
 */
public enum DustKind implements StringRepresentable
{
    NONE("none", RoastingHazard.NONE),
    ARSENIC("arsenic", RoastingHazard.ARSENIC),
    ZINC("zinc", RoastingHazard.ZINC_FUME),
    IRON("iron", RoastingHazard.SULFUR_DIOXIDE);

    public static final Codec<DustKind> CODEC = StringRepresentable.fromEnum(DustKind::values);

    /** Kinds that can actually be stored; NONE is only a recipe sentinel. */
    public static final DustKind[] STORED = { ARSENIC, ZINC, IRON };

    private final String name;
    private final RoastingHazard hazard;

    DustKind(String name, RoastingHazard hazard)
    {
        this.name = name;
        this.hazard = hazard;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }

    /**
     * Hazard released when the dust is disturbed (for example while emptying
     * the settling chamber).
     */
    public RoastingHazard getHazard()
    {
        return hazard;
    }

    public boolean isNone()
    {
        return this == NONE;
    }

    public static DustKind fromName(String name)
    {
        for (DustKind kind : values())
        {
            if (kind.name.equals(name))
            {
                return kind;
            }
        }
        return NONE;
    }
}
