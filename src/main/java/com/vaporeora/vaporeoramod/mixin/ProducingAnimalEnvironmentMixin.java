package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.animal.environment.AnimalEnvironmentEvents;
import net.dries007.tfc.common.entities.livestock.ProducingAnimal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ProducingAnimal.class)
public abstract class ProducingAnimalEnvironmentMixin
{
    @Inject(method = "setProductsCooldown", at = @At("TAIL"), remap = false)
    private void vaporeora$extendColdCooldown(CallbackInfo ci)
    {
        final ProducingAnimal animal = (ProducingAnimal) (Object) this;
        final long extra = AnimalEnvironmentEvents.productionDelay(animal, animal.getProductsCooldown());
        if (extra > 0) animal.setProducedTick(animal.getProducedTick() + extra);
    }
}
