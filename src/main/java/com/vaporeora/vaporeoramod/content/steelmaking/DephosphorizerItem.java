package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A phosphorus-refining additive item (or the creative universal test
 * additive). Put it in the converter's phosphorus slot; its tier decides how
 * much phosphorus is removed and under what temperature/carbon/lining rules.
 */
public class DephosphorizerItem extends Item
{
    private final DephosphorizerTier tier;

    public DephosphorizerItem(DephosphorizerTier tier, Properties properties)
    {
        super(properties);
        this.tier = tier;
    }

    public DephosphorizerTier tier()
    {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.dephosphorizer", tier.removalPercent())
            .withStyle(ChatFormatting.GRAY));
        if (tier.removesAllImpurities())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.dephosphorizer.all_impurities")
                .withStyle(ChatFormatting.GRAY));
        }
        if (tier.requiresBasicLining())
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.dephosphorizer.basic_lining")
                .withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("tooltip.vaporeora.dephosphorizer.temperature",
            Math.round(tier.minTemperature())).withStyle(ChatFormatting.GRAY));
        if (tier.maxCarbon() < 90f)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.dephosphorizer.carbon",
                String.format("%.2f", tier.maxCarbon())).withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable(tier.consumed()
            ? "tooltip.vaporeora.dephosphorizer.consumed"
            : "tooltip.vaporeora.dephosphorizer.slot")
            .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
