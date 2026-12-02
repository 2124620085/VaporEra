package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.common.blocks.soil.FarmlandBlock;
import net.dries007.tfc.util.climate.Climate;
import net.dries007.tfc.util.climate.ClimateRange;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The electric greenhouse deliberately bypasses crop temperature and
 * hydration checks while powered. TFC's hoe overlay would still show the
 * outdoor-style "too cold / too hot / too dry" verdicts, which makes players
 * think the crop is unhealthy even though it grows normally.
 *
 * <p>Replace those verdict lines with an explicit "powered, not limited"
 * message for any position inside a powered electric greenhouse.</p>
 */
@Mixin(FarmlandBlock.class)
public abstract class FarmlandTooltipMixin
{
    @Inject(
        method = "getInstantTemperatureTooltip(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/dries007/tfc/util/climate/ClimateRange;Z)Lnet/minecraft/network/chat/Component;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$electricInstantTemperature(
        Level level,
        BlockPos pos,
        ClimateRange range,
        boolean allowWiggle,
        CallbackInfoReturnable<Component> cir
    )
    {
        if (GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            cir.setReturnValue(Component.translatable(
                "tooltip.vaporeora.electric_greenhouse.temperature",
                String.format("%.1f", Climate.getInstantTemperature(level, pos))
            ).withStyle(ChatFormatting.AQUA));
        }
    }

    @Inject(
        method = "getAverageTemperatureTooltip(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/dries007/tfc/util/climate/ClimateRange;Z)Lnet/minecraft/network/chat/Component;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$electricAverageTemperature(
        Level level,
        BlockPos pos,
        ClimateRange range,
        boolean allowWiggle,
        CallbackInfoReturnable<Component> cir
    )
    {
        if (GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            cir.setReturnValue(Component.translatable(
                "tooltip.vaporeora.electric_greenhouse.temperature_average",
                String.format("%.1f", Climate.getAverageTemperature(level, pos))
            ).withStyle(ChatFormatting.AQUA));
        }
    }

    @Inject(
        method = "getHydrationTooltip(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/dries007/tfc/util/climate/ClimateRange;Z)Lnet/minecraft/network/chat/Component;",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$electricHydration(
        Level level,
        BlockPos pos,
        ClimateRange range,
        boolean allowWiggle,
        CallbackInfoReturnable<Component> cir
    )
    {
        if (GreenhouseManager.get(level).isElectricPoweredAt(pos))
        {
            cir.setReturnValue(Component.translatable(
                "tooltip.vaporeora.electric_greenhouse.hydration",
                FarmlandBlock.getInstantHydration(level, pos)
            ).withStyle(ChatFormatting.AQUA));
        }
    }
}
