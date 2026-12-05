package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.minecraft.world.entity.LivingEntity;

/** Temporary quality rule based on the animal's TFC familiarity. */
public final class FamiliarityQualityRule implements AnimalQualityRule
{
    @Override
    public TradeQuality evaluate(TFCAnimalProperties animal, LivingEntity entity)
    {
        final float familiarity = animal.getFamiliarity();
        if (familiarity >= Config.TRADE_QUALITY_STEEL_FAMILIARITY.get().floatValue()) return TradeQuality.STEEL;
        if (familiarity >= Config.TRADE_QUALITY_IRON_FAMILIARITY.get().floatValue()) return TradeQuality.IRON;
        if (familiarity >= Config.TRADE_QUALITY_COPPER_FAMILIARITY.get().floatValue()) return TradeQuality.COPPER;
        return TradeQuality.NONE;
    }
}
