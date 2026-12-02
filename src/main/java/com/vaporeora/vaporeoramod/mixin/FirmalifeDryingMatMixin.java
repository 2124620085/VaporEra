package com.vaporeora.vaporeoramod.mixin;

import com.eerussianguy.firmalife.common.blockentities.DryingMatBlockEntity;
import com.eerussianguy.firmalife.common.recipes.DryingRecipe;
import com.vaporeora.vaporeoramod.content.food.canning.CanningHelper;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.recipes.outputs.ItemStackProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Firmalife's drying mat / solar drier asks its item cache for a DryingRecipe
 * before it will accept an item. The sugared-fruit recipe uses trait-based
 * matching, which the item-keyed cache does not reliably index, so the mat
 * rejects the stack before finish() ever runs.
 *
 * <p>Allow the sugared fruit through isItemValid and give it a harmless
 * item-keyed placeholder recipe so start()/serverTick() can count down. The
 * existing finish() mixin replaces the final output with 果脯 and clears the
 * cache; CANDIED fruit is explicitly refused so it cannot dry a second time.</p>
 */
@Mixin(DryingMatBlockEntity.class)
public abstract class FirmalifeDryingMatMixin
{
    @Inject(method = "isItemValid", at = @At("HEAD"), cancellable = true)
    private void vaporeora$allowSugaredFruit(int slot, ItemStack stack, CallbackInfoReturnable<Boolean> cir)
    {
        if (FoodCapability.hasTrait(stack, ModFoodTraits.CANDIED))
        {
            cir.setReturnValue(false);
            return;
        }
        if (CanningHelper.isPreservedFruitForCandying(stack))
        {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "updateCache", at = @At("TAIL"))
    private void vaporeora$cacheCandiedFruit(CallbackInfo ci)
    {
        final DryingMatBlockEntity mat = (DryingMatBlockEntity) (Object) this;
        final ItemStack stack = mat.readStack();
        final FirmalifeSimpleItemRecipeAccessor accessor =
            (FirmalifeSimpleItemRecipeAccessor) (Object) this;

        if (FoodCapability.hasTrait(stack, ModFoodTraits.CANDIED))
        {
            // The finished 果脯 must never be picked up as a new drying input.
            accessor.vaporeora$setCachedRecipe(null);
            return;
        }

        if (CanningHelper.isPreservedFruitForCandying(stack)
            && accessor.vaporeora$getCachedRecipe() == null)
        {
            // The result is ignored by FirmalifeDryingPreserveMixin.finish();
            // this recipe only lets the mat start and count down.
            accessor.vaporeora$setCachedRecipe(new DryingRecipe(
                Ingredient.of(stack.getItem()),
                ItemStackProvider.of(stack.copy())
            ));
        }
    }
}
