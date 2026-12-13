package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import net.dries007.tfc.common.container.slot.CallbackSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Removes ice cellar traits from food taken out of TFC container UIs.
 */
@Mixin(CallbackSlot.class)
public abstract class IceCellarSlotMixin
{
    @Inject(method = "onTake", at = @At("HEAD"))
    private void vaporeora$sanitizeTakenStack(Player player, ItemStack stack, CallbackInfo ci)
    {
        // TFC quickMoveStack passes the remainder to onTake after a partial transfer.
        if (stack != ((CallbackSlot) (Object) this).getItem())
        {
            IceCellarPreservation.sanitizeTakenStack(stack);
        }
    }
}
