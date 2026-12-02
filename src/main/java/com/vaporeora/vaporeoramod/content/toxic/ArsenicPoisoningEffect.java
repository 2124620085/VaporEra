package com.vaporeora.vaporeoramod.content.toxic;

import com.vaporeora.vaporeoramod.registry.ModDamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

/**
 * Arsenic poisoning damage. It uses its own damage type so any death can be
 * attributed to arsenic rather than the generic "magic", but it stops at one
 * heart: the long hunger and weakness are the real price of skipping medicine.
 */
public class ArsenicPoisoningEffect extends MobEffect
{
    private static final float MIN_HEALTH = 2.0F;

    public ArsenicPoisoningEffect()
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

        final float health = entity.getHealth();
        if (health > MIN_HEALTH)
        {
            entity.hurt(entity.damageSources().source(ModDamageTypes.ARSENIC_POISONING),
                Math.min(1.0F, health - MIN_HEALTH));
        }
        return true;
    }

    @Override
    public boolean shouldApplyEffectTickThisTick(int duration, int amplifier)
    {
        final int interval = 25 >> amplifier;
        return interval <= 0 || duration % interval == 0;
    }
}
