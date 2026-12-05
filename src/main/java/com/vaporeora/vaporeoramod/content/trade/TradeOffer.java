package com.vaporeora.vaporeoramod.content.trade;

import net.minecraft.resources.ResourceLocation;

public record TradeOffer(ResourceLocation item, int count, int coins, long day)
{
}