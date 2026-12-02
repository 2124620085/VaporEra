package com.vaporeora.vaporeoramod.content.common;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Plain item with a single translated tooltip line. Used by the smelting chain
 * for intermediates (copper oxide, copper matte, nickel matte) and sponge
 * metals, so each item can explain its next step without a dedicated class.
 */
public class TooltipItem extends Item
{
    private final String tooltipKey;
    private final ChatFormatting color;

    public TooltipItem(Properties properties, String tooltipKey, ChatFormatting color)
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
