package com.vaporeora.vaporeoramod.content.qol.thermos;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.qol.container.ThermosContents;
import com.vaporeora.vaporeoramod.content.qol.container.ThermosSlot;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.IHeat;
import net.dries007.tfc.config.TFCConfig;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.world.item.ItemStack;

/**
 * Insulation math for the thermos.
 *
 * <p>TFC computes heat lazily from a stored temperature + tick. We do the same
 * per slot: the item only loses the fraction of heat that is not insulated.
 * Because the history is stored on the thermos, this also works while the
 * thermos sits in a chest and never receives a tick.</p>
 */
public final class ThermosHeat
{
    private ThermosHeat() {}

    public static void refreshAll(ItemStack thermosStack)
    {
        final ThermosContents contents = thermosStack.getOrDefault(ModDataComponents.THERMOS_CONTENTS, ThermosContents.EMPTY);
        final ThermosContents refreshed = refreshContents(contents);
        if (!refreshed.equals(contents))
        {
            thermosStack.set(ModDataComponents.THERMOS_CONTENTS, refreshed);
        }
    }

    public static ThermosContents refreshContents(ThermosContents contents)
    {
        ThermosContents result = contents;
        for (int i = 0; i < ThermosContents.SLOTS; i++)
        {
            result = refreshSlot(result, i);
        }
        return result;
    }

    private static ThermosContents refreshSlot(ThermosContents contents, int slot)
    {
        final ThermosSlot slotData = contents.get(slot);
        if (slotData.isEmpty())
        {
            return contents;
        }

        final ItemStack stack = slotData.stack();
        final IHeat heat = HeatCapability.get(stack);
        if (heat == null)
        {
            return contents;
        }

        final long now = Calendars.get().getTicks();
        final long elapsed = now - slotData.tick();
        if (elapsed <= 0)
        {
            return contents;
        }

        final float heatCapacity = heat.getHeatCapacity();
        if (!Float.isFinite(heatCapacity) || heatCapacity <= 0f)
        {
            return contents.with(slot, new ThermosSlot(stack, slotData.temperature(), now));
        }

        final double normalCooling = elapsed * TFCConfig.SERVER.itemCoolingModifier.get();
        final double insulatedCooling = normalCooling * (1.0 - Config.THERMOS_INSULATION.get());
        final float current = Math.max(0f, slotData.temperature() - (float) (insulatedCooling / heatCapacity));

        HeatCapability.setTemperature(stack, current);
        return contents.with(slot, new ThermosSlot(stack, current, now));
    }
}
