package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseArea;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blockentities.CropBlockEntity;
import net.dries007.tfc.common.blocks.crop.CropHelpers;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Speeds up the whole crop growth step inside a valid greenhouse by scaling
 * the local {@code tickDelta}. This scales growth, nutrient consumption,
 * nutrient requirements and expiry together, so a crop cannot mature "before
 * having time to absorb nutrients"; it simply needs the same nutrients per
 * unit of growth, delivered faster in real time.
 */
@Mixin(CropHelpers.class)
public abstract class CropHelpersGrowthMixin
{
    @ModifyVariable(
        method = "growthTickStep",
        at = @At("STORE"),
        name = "tickDelta"
    )
    private static long vaporeora$greenhouseTickDelta(
        long tickDelta,
        Level level,
        BlockPos pos,
        BlockState state,
        RandomSource random,
        long fromTick,
        long toTick,
        CropBlockEntity crop
    )
    {
        final GreenhouseArea area = GreenhouseManager.get(level).areaAtNearby(pos);
        if (area == null)
        {
            return tickDelta;
        }
        return Math.round(tickDelta * area.effects().growthMultiplier());
    }
}
