package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.animal.CarcassEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class CarcassDeathMixin
{
    @Inject(method = "die", at = @At("TAIL"))
    private void vaporeora$finishCarcassDeath(DamageSource source, CallbackInfo callback)
    {
        CarcassEvents.finishDeath((LivingEntity) (Object) this);
    }
}
