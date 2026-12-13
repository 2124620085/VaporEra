package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.pest.CompostRatRaid;
import net.dries007.tfc.common.entities.ai.prey.PestFeastBehavior;
import net.dries007.tfc.common.entities.prey.Pest;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PestFeastBehavior.class)
public abstract class CompostRatFeastMixin
{
    @Inject(method = "afterReached(Lnet/dries007/tfc/common/entities/prey/Pest;)V", at = @At("HEAD"),
        cancellable = true, remap = false)
    private void vaporeora$useRaidTheftCap(Pest pest, CallbackInfo ci)
    {
        if (CompostRatRaid.isRaidRat(pest))
        {
            ci.cancel();
        }
    }
}
