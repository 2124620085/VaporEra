package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.Locale;

/**
 * Coarse machine state shown in the converter GUI. The actual batch is
 * continuous (carbon / temperature); this enum only drives the status line.
 */
public enum BessemerConverterStatus
{
    IDLE,
    NO_STRUCTURE,
    NO_LINING,
    NO_INPUT,
    NO_AIR,
    TOO_COLD,
    READY,
    BLOWING,
    OUTPUT_FULL,
    FROZEN,
    TAPPING,
    ALLOYING,
    ALLOYED;

    public String translationKey()
    {
        return "gui.vaporeora.bessemer_converter.status." + name().toLowerCase(Locale.ROOT);
    }

    public static BessemerConverterStatus byOrdinal(int ordinal)
    {
        final BessemerConverterStatus[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : IDLE;
    }
}
