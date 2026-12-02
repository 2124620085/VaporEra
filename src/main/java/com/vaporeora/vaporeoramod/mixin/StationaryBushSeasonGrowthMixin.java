package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.plant.fruit.Lifecycle;
import net.dries007.tfc.common.blocks.plant.fruit.StationaryBerryBushBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TFC's berry bush growth simulation re-reads the calendar month for every
 * missed growth cycle and skips dormant months. Forcing only the visible
 * lifecycle to FRUITING is not enough: a bush would visibly have fruit but
 * stop increasing its STAGE / propagating during its dormant months.
 *
 * <p>This mixin replaces the DORMANT result of that month lookup with FRUITING
 * inside a powered electric greenhouse, so the bush keeps growing and
 * propagating year-round. Spreading bushes inherit the same tick method.</p>
 */
@Mixin(StationaryBerryBushBlock.class)
public abstract class StationaryBushSeasonGrowthMixin
{
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void vaporeora$electricBushTick(
        BlockState state,
        ServerLevel level,
        BlockPos pos,
        RandomSource random,
        CallbackInfo ci
    )
    {
        if (!GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            return;
        }
        // Skip TFC's outdoor climate check (which would make the bush dormant
        // or dead) and run its normal growth/update step directly.
        ((StationaryBerryBushBlock) (Object) this).tick(state, level, pos, random);
        ci.cancel();
    }

    @ModifyVariable(
        method = "tick",
        at = @At("STORE"),
        name = "lifecycle"
    )
    private Lifecycle vaporeora$electricBushCycle(
        Lifecycle lifecycle,
        BlockState state,
        ServerLevel level,
        BlockPos pos,
        RandomSource random
    )
    {
        if (lifecycle == Lifecycle.DORMANT && GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            return Lifecycle.FRUITING;
        }
        return lifecycle;
    }
}
