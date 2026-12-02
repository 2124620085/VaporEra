package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseArea;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.plant.fruit.SeasonalPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Gives seasonal fruit trees and berry bushes an extra lifecycle update chance
 * inside a valid greenhouse. The expected lifecycle still comes from the
 * calendar month, so this accelerates reaching the current stage but does not
 * create out-of-season fruit.
 */
@Mixin(SeasonalPlantBlock.class)
public abstract class SeasonalPlantGrowthMixin
{
    @Inject(method = "randomTick", at = @At("RETURN"))
    private void vaporeora$greenhouseSeasonalGrowth(
        SeasonalPlantBlock plant,
        BlockState state,
        ServerLevel level,
        BlockPos pos,
        RandomSource random,
        CallbackInfo ci
    )
    {
        final GreenhouseArea area = GreenhouseManager.get(level).areaAtNearby(pos);
        if (area == null)
        {
            return;
        }
        final float multiplier = (float) area.effects().growthMultiplier();
        if (multiplier > 1f && random.nextFloat() < multiplier - 1f)
        {
            plant.onUpdate(level, pos, state);
        }
    }
}
