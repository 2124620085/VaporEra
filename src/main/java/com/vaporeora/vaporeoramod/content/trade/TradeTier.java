package com.vaporeora.vaporeoramod.content.trade;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

public enum TradeTier implements StringRepresentable
{
    WILD("wild", 300),
    COPPER("copper", 200),
    IRON("iron", 150),
    STEEL("steel", 100);

    public static final Codec<TradeTier> CODEC = StringRepresentable.fromEnum(TradeTier::values);

    private final String id;
    private final int defaultMarkup;

    TradeTier(String id, int defaultMarkup)
    {
        this.id = id;
        this.defaultMarkup = defaultMarkup;
    }

    public int defaultMarkup()
    {
        return defaultMarkup;
    }

    public int exchangeCount(TradeQuality quality)
    {
        if (quality == TradeQuality.NONE) return 0;
        return switch (this)
        {
            case WILD -> 0;
            case COPPER -> 2;
            case IRON -> quality == TradeQuality.COPPER ? 2 : 3;
            case STEEL -> quality == TradeQuality.COPPER ? 2 : quality == TradeQuality.IRON ? 3 : 4;
        };
    }

    @Override
    public String getSerializedName()
    {
        return id;
    }
}
