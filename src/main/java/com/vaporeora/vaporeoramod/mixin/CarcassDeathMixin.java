package com.vaporeora.vaporeoramod.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.vaporeora.vaporeoramod.content.animal.CarcassEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class CarcassDeathMixin
{
    @WrapMethod(method = "hurt")
    private boolean vaporeora$showFatalDamage(DamageSource source, float amount, Operation<Boolean> original)
    {
        final LivingEntity entity = (LivingEntity) (Object) this;
        if (!(entity.level() instanceof ServerLevel level) || source.is(DamageTypes.GENERIC_KILL))
        {
            return original.call(source, amount);
        }

        final float health = entity.getHealth();
        final boolean damaged = original.call(source, amount);
        if (health > 0 && entity.isRemoved() && CarcassEvents.convertedToCarcass(entity))
        {
            CarcassEvents.showFatalDamage(level, entity, health - entity.getHealth());
        }
        return damaged;
    }

    @Inject(method = "die", at = @At("TAIL"))
    private void vaporeora$finishCarcassDeath(DamageSource source, CallbackInfo callback)
    {
        CarcassEvents.finishDeath((LivingEntity) (Object) this);
    }
}
