package com.vaporeora.vaporeoramod.content.breath;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Named air-quality bands used by the HUD, messages and the pathology page.
 * The oxygen drain itself is interpolated between the band boundaries so
 * crossing a boundary never causes a sudden jump.
 */
public enum BreathEnvironment
{
    SAFE("safe", 0x7BC96F),
    THIN("thin", 0xE0C060),
    LOW("low", 0xE08A3C),
    ANOXIC("anoxic", 0xD04A3C);

    private final String id;
    private final int color;

    BreathEnvironment(String id, int color)
    {
        this.id = id;
        this.color = color;
    }

    public String id()
    {
        return id;
    }

    public int color()
    {
        return color;
    }

    public String translationKey()
    {
        return "breath.vaporeora." + id;
    }

    public MutableComponent displayName()
    {
        return Component.translatable(translationKey());
    }

    public static BreathEnvironment byOrdinal(int ordinal)
    {
        final BreathEnvironment[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : SAFE;
    }
}
