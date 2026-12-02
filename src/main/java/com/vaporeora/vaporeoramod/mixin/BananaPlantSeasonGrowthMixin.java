package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.plant.fruit.BananaPlantBlock;
import net.dries007.tfc.common.blocks.plant.fruit.Lifecycle;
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
 * Same year-round growth fix as {@link StationaryBushSeasonGrowthMixin}, for
 * the banana plant's own month-based growth simulation.
 */
@Mixin(BananaPlantBlock.class)
public abstract class BananaPlantSeasonGrowthMixin
{
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void vaporeora$electricBananaTick(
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
        ((BananaPlantBlock) (Object) this).tick(state, level, pos, random);
        ci.cancel();
    }

    @ModifyVariable(
        method = "tick",
        at = @At("STORE"),
        name = "lifecycle"
    )
    private Lifecycle vaporeora$electricBananaCycle(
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
