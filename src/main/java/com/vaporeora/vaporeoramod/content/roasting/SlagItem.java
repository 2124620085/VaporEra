package com.vaporeora.vaporeoramod.content.roasting;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Simple byproduct item with one tooltip line. Iron slag and arsenic slag use
 * different keys; the arsenic variant is a hazardous waste item.
 */
public class SlagItem extends Item
{
    private final String tooltipKey;
    private final ChatFormatting color;

    public SlagItem(Properties properties, String tooltipKey, ChatFormatting color)
    {
        super(properties);
        this.tooltipKey = tooltipKey;
        this.color = color;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable(tooltipKey).withStyle(color));
    }
}
