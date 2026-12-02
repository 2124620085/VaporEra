package com.vaporeora.vaporeoramod.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.vaporeora.vaporeoramod.content.animal.CarcassEvents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public abstract class CarcassPlayerAttackMixin
{
    @WrapOperation(method = "attack", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private int vaporeora$skipDuplicateDamageParticles(ServerLevel level, ParticleOptions particle, double x, double y,
        double z, int count, double xOffset, double yOffset, double zOffset, double speed, Operation<Integer> original,
        @Local(argsOnly = true) Entity target)
    {
        if (particle == ParticleTypes.DAMAGE_INDICATOR && target instanceof LivingEntity living
            && CarcassEvents.convertedToCarcass(living))
        {
            return 0;
        }
        return original.call(level, particle, x, y, z, count, xOffset, yOffset, zOffset, speed);
    }
}
