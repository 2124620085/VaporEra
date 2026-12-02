package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blockentities.TickingPlantBlockEntity;
import net.dries007.tfc.common.blocks.plant.fruit.FruitTreeSaplingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Lets fruit tree saplings grow in any month inside a powered electric
 * greenhouse. TFC normally gates sapling growth on the current month's
 * lifecycle stage; this mixin performs the same growth without that gate and
 * also skips the climate death check.
 */
@Mixin(FruitTreeSaplingBlock.class)
public abstract class FruitTreeSaplingSeasonMixin
{
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void vaporeora$electricSaplingTick(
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

        final FruitTreeSaplingBlock self = (FruitTreeSaplingBlock) (Object) this;
        if (level.getBlockEntity(pos) instanceof TickingPlantBlockEntity counter)
        {
            final long elapsed = counter.getTicksSinceUpdate();
            final long required = self.getTicksToGrow();
            if (elapsed > required)
            {
                self.createTree(level, pos, state, random, elapsed - required, counter.getStemPos());
            }
        }
        ci.cancel();
    }
}
