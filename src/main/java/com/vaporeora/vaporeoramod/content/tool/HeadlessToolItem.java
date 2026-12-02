package com.vaporeora.vaporeoramod.content.tool;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Broken powered-tool body. It keeps the handle and brass mechanism but has no
 * head, so it cannot be used; a new forged head restores the tool.
 */
public class HeadlessToolItem extends Item
{
    private final String tooltipKey;

    public HeadlessToolItem(Properties properties, String tooltipKey)
    {
        super(properties);
        this.tooltipKey = tooltipKey;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable(tooltipKey).withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
