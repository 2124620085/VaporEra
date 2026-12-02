package com.vaporeora.vaporeoramod.mixin;

import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseManager;
import net.dries007.tfc.util.calendar.ICalendar;
import net.dries007.tfc.util.climate.Climate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies the greenhouse current temperature to TFC climate queries.
 *
 * <p>Ordinary crops use {@link Climate#getInstantTemperature(Level, BlockPos, ICalendar, long)}.
 * Fruit trees and berry bushes use {@link Climate#getAverageTemperature(Level, BlockPos)},
 * so both are overridden. The seasonal lifecycle of fruit trees/bushes is still
 * driven by the TFC calendar; the greenhouse only changes the climate check.</p>
 */
@Mixin(Climate.class)
public abstract class ClimateMixin
{
    @Inject(
        method = "getInstantTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/dries007/tfc/util/calendar/ICalendar;J)F",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$greenhouseTemperature(Level level, BlockPos pos, ICalendar calendar, long calendarTick, CallbackInfoReturnable<Float> cir)
    {
        final GreenhouseManager manager = GreenhouseManager.get(level);
        if (manager.isEmpty())
        {
            return;
        }
        final float base = Climate.get(level).getInstantTemperature(level, pos, calendarTick, calendar.getCalendarDaysInMonth());
        final float modified = manager.applyTemperature(pos, base);
        if (modified != base)
        {
            cir.setReturnValue(modified);
        }
    }

    @Inject(
        method = "getInstantTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;JI)F",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$greenhouseTemperatureDirect(Level level, BlockPos pos, long calendarTick, int daysInMonth, CallbackInfoReturnable<Float> cir)
    {
        final GreenhouseManager manager = GreenhouseManager.get(level);
        if (manager.isEmpty())
        {
            return;
        }
        final float base = Climate.get(level).getInstantTemperature(level, pos, calendarTick, daysInMonth);
        final float modified = manager.applyTemperature(pos, base);
        if (modified != base)
        {
            cir.setReturnValue(modified);
        }
    }

    /**
     * The 3-argument overload is used by tooltips and by some TFC code. It is
     * an independent implementation in TFC 4.2.12, so it needs its own inject.
     */
    @Inject(
        method = "getInstantTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/dries007/tfc/util/calendar/ICalendar;)F",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$greenhouseTemperatureCalendar(Level level, BlockPos pos, ICalendar calendar, CallbackInfoReturnable<Float> cir)
    {
        final GreenhouseManager manager = GreenhouseManager.get(level);
        if (manager.isEmpty())
        {
            return;
        }
        final float base = Climate.get(level).getInstantTemperature(level, pos, calendar.getCalendarTicks(), calendar.getCalendarDaysInMonth());
        final float modified = manager.applyTemperature(pos, base);
        if (modified != base)
        {
            cir.setReturnValue(modified);
        }
    }

    /**
     * The 2-argument overload is what TFC's crop/farmland tooltips call.
     */
    @Inject(
        method = "getInstantTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)F",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$greenhouseTemperatureSimple(Level level, BlockPos pos, CallbackInfoReturnable<Float> cir)
    {
        final GreenhouseManager manager = GreenhouseManager.get(level);
        if (manager.isEmpty())
        {
            return;
        }
        final float base = Climate.get(level).getInstantTemperature(level, pos);
        final float modified = manager.applyTemperature(pos, base);
        if (modified != base)
        {
            cir.setReturnValue(modified);
        }
    }

    /**
     * Fruit trees and berry bushes use the average temperature for their
     * climate suitability checks. Returning the greenhouse current temperature
     * here lets them survive and grow in otherwise unsuitable climates.
     */
    @Inject(
        method = "getAverageTemperature(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;)F",
        at = @At("HEAD"),
        cancellable = true
    )
    private static void vaporeora$greenhouseAverageTemperature(Level level, BlockPos pos, CallbackInfoReturnable<Float> cir)
    {
        final GreenhouseManager manager = GreenhouseManager.get(level);
        if (manager.isEmpty())
        {
            return;
        }
        final float base = Climate.get(level).getAverageTemperature(level, pos);
        final float modified = manager.applyTemperature(pos, base);
        if (modified != base)
        {
            cir.setReturnValue(modified);
        }
    }
}
