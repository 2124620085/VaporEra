package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import java.util.List;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class CommercialMilkItem extends Item
{
    public CommercialMilkItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final PerishableGoods freshness = stack.get(ModDataComponents.PERISHABLE_GOODS);
        if (freshness == null)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.commercial_milk.undated").withStyle(ChatFormatting.GRAY));
            return;
        }
        final long today = Calendars.CLIENT.getTotalCalendarDays();
        if (freshness.isExpired(today))
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.commercial_milk.spoiled").withStyle(ChatFormatting.RED));
        }
        else
        {
            final long days = freshness.remainingDays(today);
            tooltip.add(Component.translatable("tooltip.vaporeora.commercial_milk.remaining", days)
                .withStyle(days == 1 ? ChatFormatting.YELLOW : ChatFormatting.GREEN));
        }
    }
}
