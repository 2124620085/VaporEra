package com.vaporeora.vaporeoramod.content.trade;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/** Stable component values used in saved items, commands and data packs. */
public enum TradeQuality implements StringRepresentable
{
    NONE("none"),
    COPPER("copper"),
    IRON("iron"),
    STEEL("steel");

    public static final Codec<TradeQuality> CODEC = StringRepresentable.fromEnum(TradeQuality::values);

    private final String id;

    TradeQuality(String id)
    {
        this.id = id;
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }
}
