package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.Locale;

/**
 * Why the refining additive is or is not removing impurities during the
 * current blow. The GUI uses this so the player can see the requirement
 * instead of guessing.
 */
public enum DephosphorizerStatus
{
    NONE,
    IDLE,
    NO_AIR,
    TOO_COLD,
    TOO_HIGH_CARBON,
    NEED_BASIC_LINING,
    ACTIVE;

    public String translationKey()
    {
        return "gui.vaporeora.bessemer_converter.dephos." + name().toLowerCase(Locale.ROOT);
    }

    public static DephosphorizerStatus byOrdinal(int ordinal)
    {
        final DephosphorizerStatus[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
    }
}
