package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Removes ice cellar traits from TFC container contents before they are
 * dropped by breaking the block.
 */
@Mixin(InventoryBlockEntity.class)
public abstract class IceCellarInventoryDropMixin
{
    @Inject(method = "ejectInventory", at = @At("HEAD"))
    private void vaporeora$sanitizeDroppedInventory(CallbackInfo ci)
    {
        IceCellarPreservation.sanitizeInventory((InventoryBlockEntity<?>) (Object) this);
    }
}
