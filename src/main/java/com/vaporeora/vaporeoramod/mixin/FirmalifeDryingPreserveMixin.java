package com.vaporeora.vaporeoramod.mixin;

import com.eerussianguy.firmalife.common.blockentities.SimpleItemRecipeBlockEntity;
import com.vaporeora.vaporeoramod.content.food.canning.CanningHelper;
import net.dries007.tfc.common.blockentities.InventoryBlockEntity;
import net.dries007.tfc.common.recipes.ItemRecipe;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Firmalife's drying mat/solar drier finish() uses whichever drying recipe
 * wins the item cache. A vinegared + sugared fruit also matches the normal
 * fruit drying recipe, so force the 果脯 result here and clear the cached
 * recipe to prevent a second drying pass.
 */
@Mixin(SimpleItemRecipeBlockEntity.class)
public abstract class FirmalifeDryingPreserveMixin
{
    @Shadow
    @Nullable
    protected ItemRecipe cachedRecipe;

    @Shadow
    protected boolean needsRecipeUpdate;

    @Shadow
    public abstract ItemStack readStack();

    @Shadow
    public abstract void resetCounter();

    @Inject(method = "finish", at = @At("HEAD"), cancellable = true)
    private void vaporeora$finishCandiedFruit(CallbackInfo ci)
    {
        final ItemStack input = readStack();
        if (!CanningHelper.isPreservedFruitForCandying(input))
        {
            return;
        }
        final ItemStack output = CanningHelper.createCandiedFruit(input);
        output.setCount(1);
        final IItemHandlerModifiable inventory = ((InventoryBlockEntity<?>) (Object) this).getInventory();
        inventory.setStackInSlot(0, output);
        cachedRecipe = null;
        needsRecipeUpdate = true;
        resetCounter();
        ci.cancel();
    }
}
