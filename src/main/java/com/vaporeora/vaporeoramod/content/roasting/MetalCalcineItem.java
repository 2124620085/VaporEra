package com.vaporeora.vaporeoramod.content.roasting;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Intermediate produced by the roasting furnace: a metal-bearing calcine.
 *
 * The smelting furnace is not implemented yet, so the item is intentionally
 * inert for now. It is kept as a distinct item per metal so the future smelter
 * can use ordinary item-based recipes.
 */
public class MetalCalcineItem extends Item
{
    public MetalCalcineItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.metal_calcine").withStyle(ChatFormatting.GRAY));
    }
}
