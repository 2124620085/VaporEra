package com.vaporeora.vaporeoramod.content.smelting;

import java.util.Locale;

public enum SmeltingFurnaceStatus
{
    IDLE,
    INVALID_INPUT,
    NO_AIR,
    TOO_COLD,
    MISSING_MATERIAL,
    OUTPUT_FULL,
    RUNNING,
    READY,
    NO_CRUCIBLE,
    INCOMPLETE;

    public String translationKey()
    {
        return "gui.vaporeora.smelting_furnace.status." + name().toLowerCase(Locale.ROOT);
    }

    public static SmeltingFurnaceStatus byOrdinal(int ordinal)
    {
        final SmeltingFurnaceStatus[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : IDLE;
    }
}
