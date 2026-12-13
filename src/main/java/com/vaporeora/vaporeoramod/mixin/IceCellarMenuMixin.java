package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import net.minecraft.core.NonNullList;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Removes ice cellar traits from stacks carried by the player and from stacks
 * shift-clicked into the player inventory.
 */
@Mixin(AbstractContainerMenu.class)
public abstract class IceCellarMenuMixin
{
    @Shadow
    @Final
    public NonNullList<Slot> slots;

    @Inject(method = "setCarried", at = @At("HEAD"))
    private void vaporeora$sanitizeCarried(ItemStack stack, CallbackInfo ci)
    {
        IceCellarPreservation.sanitizeTakenStack(stack);
    }

    @Inject(method = "moveItemStackTo", at = @At("RETURN"))
    private void vaporeora$sanitizeShiftClickedPlayerStacks(ItemStack stack, int startIndex, int endIndex,
                                                            boolean reverseDirection, CallbackInfoReturnable<Boolean> cir)
    {
        if (!cir.getReturnValueZ())
        {
            return;
        }
        // The source can be empty after a successful move. Only inspect destination slots.
        for (int index = startIndex; index < endIndex; index++)
        {
            final Slot slot = slots.get(index);
            if (slot.container instanceof Inventory && IceCellarPreservation.sanitizeTakenStack(slot.getItem()))
            {
                slot.setChanged();
            }
        }
    }
}
