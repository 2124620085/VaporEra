package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.plant.fruit.GrowingFruitTreeBranchBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Skips the climate death check on growing fruit tree branches inside a
 * powered electric greenhouse. The branch still advances its tick counter at
 * the electric growth multiplier through {@code TickCounterGrowthMixin}.
 */
@Mixin(GrowingFruitTreeBranchBlock.class)
public abstract class FruitTreeBranchSeasonMixin
{
    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void vaporeora$electricBranchTick(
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

        ((GrowingFruitTreeBranchBlock) (Object) this).tick(state, level, pos, random);
        ci.cancel();
    }
}
