package com.vaporeora.vaporeoramod.content.agriculture.potassium;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Potassium fertilizer / intermediate. The item is a plain TFC fertilizer;
 * this class only carries the usage hint shown in the tooltip.
 */
public class PotassiumItem extends Item
{
    private final String tooltipKey;

    public PotassiumItem(Properties properties, String tooltipKey)
    {
        super(properties);
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
