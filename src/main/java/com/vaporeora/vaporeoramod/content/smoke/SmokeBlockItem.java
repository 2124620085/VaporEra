package com.vaporeora.vaporeoramod.content.smoke;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;

/**
 * Block item with a short usage hint, used by the smoke pipe and vent.
 */
public class SmokeBlockItem extends BlockItem
{
    private final String[] tooltipKeys;

    public SmokeBlockItem(Block block, Item.Properties properties, String... tooltipKeys)
    {
        super(block, properties);
        this.tooltipKeys = tooltipKeys;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        for (String key : tooltipKeys)
        {
            tooltip.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
