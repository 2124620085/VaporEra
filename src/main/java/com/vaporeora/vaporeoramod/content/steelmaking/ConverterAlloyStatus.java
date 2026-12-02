package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.Locale;

/**
 * Why the alloy button is (or is not) usable. Synced to the GUI so the player
 * gets a concrete reason instead of a silently grey button.
 */
public enum ConverterAlloyStatus
{
    READY,
    NO_STRUCTURE,
    NO_LINING,
    NO_BATCH,
    BUSY,
    ALREADY_ALLOYED,
    OUTPUT_FULL,
    CARBON_TOO_HIGH,
    CARBON_TOO_LOW,
    TOO_COLD,
    NO_AIR,
    RATIO,
    OUTPUT_CAPACITY;

    public String translationKey()
    {
        return "gui.vaporeora.bessemer_converter.alloy.reason." + name().toLowerCase(Locale.ROOT);
    }

    public static ConverterAlloyStatus byOrdinal(int ordinal)
    {
        final ConverterAlloyStatus[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : READY;
    }
}
