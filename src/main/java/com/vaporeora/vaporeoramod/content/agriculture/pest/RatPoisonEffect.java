package com.vaporeora.vaporeoramod.content.agriculture.pest;

import com.vaporeora.vaporeoramod.registry.ModDamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Delayed arsenic death for pests that ate poison bait. Damage is ticked
 * slowly so the animal has time to stagger away before it dies.
 */
public class RatPoisonEffect extends MobEffect
{
    public RatPoisonEffect()
    {
        super(MobEffectCategory.HARMFUL, 0x6B7F3A);
    }

    @Override
    public boolean applyEffectTick(LivingEntity entity, int amplifier)
    {
        if (entity.level().isClientSide() || !entity.isAlive())
        {
            return true;
        }
        entity.hurt(entity.damageSources().source(ModDamageTypes.ARSENIC_POISONING), 1.0F);
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier)
    {
        return duration % 10 == 0;
    }
}
