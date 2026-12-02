package com.vaporeora.vaporeoramod.content.food.canning;

import com.mojang.serialization.Codec;

/**
 * Canning acid class. The class decides which sterilization line a food must
 * use and which spoilage appears when the can runs out of its safe window.
 */
public enum AcidClass
{
    LOW,
    NEUTRAL,
    HIGH;

    public static final Codec<AcidClass> CODEC = Codec.STRING.xmap(AcidClass::valueOf, AcidClass::name);

    public static AcidClass byOrdinal(int ordinal)
    {
        final AcidClass[] values = values();
        return ordinal >= 0 && ordinal < values.length ? values[ordinal] : LOW;
    }

    /** HIGH foods only need boiling water; NEUTRAL and LOW need pressure. */
    public int requiredTraits()
    {
        return this == HIGH ? 1 : 2;
    }

    /** LOW foods grow botulism; the other classes bulge. */
    public boolean botulismRisk()
    {
        return this == LOW;
    }
}
