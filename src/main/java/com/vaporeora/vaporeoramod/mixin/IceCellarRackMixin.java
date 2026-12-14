package com.vaporeora.vaporeoramod.mixin;

import java.util.HashSet;
import java.util.Set;

import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import com.eerussianguy.firmalife.common.blockentities.HangerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import net.dries007.tfc.common.component.food.FoodTrait;
import net.minecraft.core.Holder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Both Firmalife racks implement their own trait selection and removal lists.
 */
@Mixin({FoodShelfBlockEntity.class, HangerBlockEntity.class})
public abstract class IceCellarRackMixin
{
    @Inject(method = "getFoodTrait", at = @At("HEAD"), cancellable = true)
    private void vaporeora$useIceCellarTrait(CallbackInfoReturnable<Holder<FoodTrait>> cir)
    {
        final FoodShelfBlockEntity shelf = (FoodShelfBlockEntity) (Object) this;
        final Level level = shelf.getLevel();
        if (level != null)
        {
            final Holder<FoodTrait> trait = IceCellarPreservation.traitFor(level, shelf.getBlockPos());
            if (trait != null)
            {
                cir.setReturnValue(trait);
            }
        }
    }

    @Inject(method = "getPossibleTraits", at = @At("RETURN"), cancellable = true)
    private void vaporeora$includeIceCellarTraits(CallbackInfoReturnable<Set<DeferredHolder<FoodTrait, FoodTrait>>> cir)
    {
        final Set<DeferredHolder<FoodTrait, FoodTrait>> combined = new HashSet<>(cir.getReturnValue());
        combined.addAll(ModFoodTraits.ICE_CELLAR_TRAIT_SET);
        combined.addAll(ModFoodTraits.ICE_CELLAR_CONTAINER_TRAIT_SET);
        cir.setReturnValue(combined);
    }
}
