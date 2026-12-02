package com.vaporeora.vaporeoramod.mixin;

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
 * A powered electric greenhouse removes temperature and season checks for
 * ordinary TFC crops. The growth step still consumes nutrients, uses
 * hydration and respects light, but the crop can never die or stop growing
 * because of the outdoor climate.
 */
@Mixin(CropHelpers.class)
public abstract class CropClimateBypassMixin
{
    @ModifyVariable(
        method = "growthTickStep",
        at = @At("STORE"),
        name = "growing"
    )
    private static boolean vaporeora$electricGrowing(
        boolean growing,
        Level level,
        BlockPos pos,
        BlockState state,
        RandomSource random,
        long fromTick,
        long toTick,
        CropBlockEntity crop
    )
    {
        return growing || GreenhouseManager.get(level).isElectricPoweredAt(pos);
    }

    @ModifyVariable(
        method = "growthTickStep",
        at = @At("STORE"),
        name = "healthy"
    )
    private static boolean vaporeora$electricHealthy(
        boolean healthy,
        Level level,
        BlockPos pos,
        BlockState state,
        RandomSource random,
        long fromTick,
        long toTick,
        CropBlockEntity crop
    )
    {
        return healthy || GreenhouseManager.get(level).isElectricPoweredAt(pos);
    }
}
