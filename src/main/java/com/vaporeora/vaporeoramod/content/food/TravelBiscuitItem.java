package com.vaporeora.vaporeoramod.content.food;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Travel biscuit. TFC food data supplies the nutrition and the negative water
 * value (thirst cost); the vanilla tooltip only shows positive water, so this
 * item adds an explicit thirst warning.
 */
public class TravelBiscuitItem extends Item
{
    private final String tooltipKey;

    public TravelBiscuitItem(Properties properties, String tooltipKey)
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
