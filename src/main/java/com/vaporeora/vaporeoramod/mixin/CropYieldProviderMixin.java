package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseArea;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blockentities.CropBlockEntity;
import net.dries007.tfc.util.loot.CropYieldProvider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Multiplies the normal crop harvest drop count inside a powered electric
 * greenhouse. TFC's crop loot tables use {@code tfc:crop_yield_uniform}, which
 * reads the crop block entity's yield; scaling the provider output scales the
 * final item count without touching the stored crop data.
 */
@Mixin(CropYieldProvider.class)
public abstract class CropYieldProviderMixin
{
    @Inject(method = "getFloat", at = @At("RETURN"), cancellable = true)
    private void vaporeora$electricYield(LootContext context, CallbackInfoReturnable<Float> cir)
    {
        final BlockEntity entity = context.getParamOrNull(LootContextParams.BLOCK_ENTITY);
        if (!(entity instanceof CropBlockEntity crop))
        {
            return;
        }
        final Level level = crop.getLevel();
        if (level == null)
        {
            return;
        }
        final GreenhouseArea area = GreenhouseManager.get(level).areaAtNearby(crop.getBlockPos());
        if (area == null || !area.effects().hasElectricBoost())
        {
            return;
        }
        cir.setReturnValue(cir.getReturnValue() * (float) area.effects().yieldMultiplier());
    }
}
