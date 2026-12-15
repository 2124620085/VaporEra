package com.vaporeora.vaporeoramod.content.converting;

import java.util.Locale;

public enum ConvertingFurnaceStatus
{
    IDLE,
    INVALID_INPUT,
    NO_AIR,
    TOO_COLD,
    MISSING_INPUT,
    MISSING_FLUX,
    OUTPUT_FULL,
    RUNNING,
    READY,
    INCOMPLETE;

    public String translationKey()
    {
        return "gui.vaporeora.converting_furnace.status." + name().toLowerCase(Locale.ROOT);
    }

    public static ConvertingFurnaceStatus byOrdinal(int ordinal)
    {
        final ConvertingFurnaceStatus[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : IDLE;
    }
}
