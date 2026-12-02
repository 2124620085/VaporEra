package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.Codec;

/** Can body material. Zinc is reserved for the galvanizing branch. */
public enum CanMetal
{
    TIN,
    ZINC;

    public static final Codec<CanMetal> CODEC = Codec.STRING.xmap(CanMetal::valueOf, CanMetal::name);

    public static CanMetal byOrdinal(int ordinal)
    {
        final CanMetal[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : TIN;
    }
}
