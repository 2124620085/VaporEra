package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.plant.fruit.Lifecycle;
import net.dries007.tfc.common.blocks.plant.fruit.SeasonalPlantBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Removes the month-based lifecycle restriction for fruit trees and berry
 * bushes inside a powered electric greenhouse.
 *
 * <p>{@code getLifecycleForCurrentMonth} is forced to FRUITING, so the plant
 * never enters its dormant month. If the climate check still fails and TFC
 * writes DORMANT into the lifecycle local, the local is changed back to
 * FRUITING. The result is year-round flowering/fruiting.</p>
 */
@Mixin(SeasonalPlantBlock.class)
public abstract class SeasonalPlantSeasonMixin
{
    @Inject(method = "getLifecycleForCurrentMonth", at = @At("RETURN"), cancellable = true)
    private void vaporeora$electricLifecycle(Level level, BlockPos pos, CallbackInfoReturnable<Lifecycle> cir)
    {
        if (GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            cir.setReturnValue(Lifecycle.FRUITING);
        }
    }

    @ModifyVariable(
        method = "onUpdate",
        at = @At("STORE"),
        name = "currentLifecycle"
    )
    private Lifecycle vaporeora$electricForceFruiting(Lifecycle lifecycle, Level level, BlockPos pos, BlockState state)
    {
        if (lifecycle == Lifecycle.DORMANT && GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            return Lifecycle.FRUITING;
        }
        return lifecycle;
    }
}
