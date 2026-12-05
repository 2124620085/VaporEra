package com.vaporeora.vaporeoramod.content.trade;

import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.minecraft.world.entity.LivingEntity;

@FunctionalInterface
public interface AnimalQualityRule
{
    TradeQuality evaluate(TFCAnimalProperties animal, LivingEntity entity);
}
