package com.vaporeora.vaporeoramod.content.toxic;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Saturated mask. It cannot be worn; the player has to wash it in a barrel of
 * water to get a fresh {@link ClothMaskItem} back.
 */
public class DirtyClothMaskItem extends Item
{
    public DirtyClothMaskItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.dirty_cloth_mask").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
