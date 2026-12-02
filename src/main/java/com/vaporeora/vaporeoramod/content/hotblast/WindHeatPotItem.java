package com.vaporeora.vaporeoramod.content.hotblast;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The hot blast stove's dedicated pot. It is placed on top of the stove by
 * right-clicking the stove's top face; the placed block is Firmalife's
 * stovetop pot, which inherits all TFC and Firmalife pot recipes.
 */
public class WindHeatPotItem extends Item
{
    public WindHeatPotItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.wind_heat_pot").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
