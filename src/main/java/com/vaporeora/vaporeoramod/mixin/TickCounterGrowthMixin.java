package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseArea;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blockentities.TickCounterBlockEntity;
import net.dries007.tfc.common.blockentities.TickingPlantBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Accelerates the internal tick counter of fruit tree saplings and growing
 * fruit tree branches inside a valid greenhouse. Other TFC tick counters
 * (kilns, compost, etc.) are not affected because only
 * {@link TickingPlantBlockEntity} instances are modified.
 */
@Mixin(TickCounterBlockEntity.class)
public abstract class TickCounterGrowthMixin
{
    @Inject(method = "getTicksSinceUpdate", at = @At("RETURN"), cancellable = true)
    private void vaporeora$greenhousePlantTicks(CallbackInfoReturnable<Long> cir)
    {
        if (!(((Object) this) instanceof TickingPlantBlockEntity))
        {
            return;
        }
        final BlockEntity self = (BlockEntity) (Object) this;
        final Level level = self.getLevel();
        final BlockPos pos = self.getBlockPos();
        if (level == null)
        {
            return;
        }
        final GreenhouseArea area = GreenhouseManager.get(level).areaAtNearby(pos);
        if (area == null)
        {
            return;
        }
        final long ticks = cir.getReturnValue();
        final long modified = Math.round(ticks * area.effects().growthMultiplier());
        if (modified != ticks)
        {
            cir.setReturnValue(modified);
        }
    }
}
