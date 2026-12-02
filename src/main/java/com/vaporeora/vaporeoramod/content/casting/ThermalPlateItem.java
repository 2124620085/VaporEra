package com.vaporeora.vaporeoramod.content.casting;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A reusable thermal plate for the metal condenser. The plate's temperature
 * is stored by TFC's heat component; the block entity adds heat when metal is
 * poured and destroys the plate when it reaches its melting point.
 */
public class ThermalPlateItem extends Item
{
    private final ThermalPlateTier tier;

    public ThermalPlateItem(ThermalPlateTier tier, Properties properties)
    {
        super(properties);
        this.tier = tier;
    }

    public ThermalPlateTier tier()
    {
        return tier;
    }

    public float multiplier()
    {
        return tier.multiplier();
    }

    public float meltTemperature()
    {
        return tier.meltTemperature();
    }

    public boolean isIndestructible()
    {
        return tier.indestructible();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.thermal_plate.multiplier",
            (int) tier.multiplier()).withStyle(ChatFormatting.GRAY));
        if (tier.indestructible())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.thermal_plate.indestructible")
                .withStyle(ChatFormatting.GRAY));
        }
        else
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.thermal_plate.melt",
                Math.round(tier.meltTemperature())).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
