package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import net.dries007.tfc.common.container.Container;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Removes ice cellar traits from stacks carried in TFC container menus.
 */
@Mixin(Container.class)
public abstract class IceCellarContainerMixin
{
    @Inject(method = "setCarried", at = @At("HEAD"))
    private void vaporeora$sanitizeCarried(ItemStack stack, CallbackInfo ci)
    {
        IceCellarPreservation.sanitizeTakenStack(stack);
    }
}
