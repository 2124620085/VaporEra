package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.animal.environment.AnimalEnvironmentEvents;
import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TFCAnimalProperties.class)
public interface AnimalHeatBreedingMixin
{
    @Inject(method = "isReadyToMate", at = @At("RETURN"), cancellable = true, remap = false)
    private void vaporeora$delayMatingInHeat(CallbackInfoReturnable<Boolean> cir)
    {
        if (cir.getReturnValue() && (Object) this instanceof Mob mob && AnimalEnvironmentEvents.heatBlocksMating(mob))
            cir.setReturnValue(false);
    }
}
