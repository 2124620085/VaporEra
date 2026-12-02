package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.Codec;

/** The two failed-can states. Both make the contents rotten when opened. */
public enum Spoilage
{
    NONE,
    BOTULISM,
    BULGING;

    public static final Codec<Spoilage> CODEC = Codec.STRING.xmap(Spoilage::valueOf, Spoilage::name);

    public static Spoilage byOrdinal(int ordinal)
    {
        final Spoilage[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : NONE;
    }
}
