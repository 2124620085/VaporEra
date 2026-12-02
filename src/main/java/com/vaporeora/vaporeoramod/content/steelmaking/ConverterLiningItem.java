package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Replaceable refractory lining for the Bessemer converter. Durability is only
 * consumed when a batch is tapped, so a lining will never break mid-blow.
 */
public class ConverterLiningItem extends Item
{
    private final ConverterLiningTier tier;

    public ConverterLiningItem(ConverterLiningTier tier, Properties properties)
    {
        super(properties.durability(tier.maxUses()));
        this.tier = tier;
    }

    public ConverterLiningTier tier()
    {
        return tier;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable(
            tier.isBasic()
                ? "tooltip.vaporeora.converter_lining.basic"
                : "tooltip.vaporeora.converter_lining.acid")
            .withStyle(tier.isBasic() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        if (tier.refiningSpeedMultiplier() > 1.0f)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.converter_lining.speed",
                String.format("%.1f", tier.refiningSpeedMultiplier())).withStyle(ChatFormatting.AQUA));
        }
        if (tier.coolingMultiplier() < 1.0f)
        {
            tooltip.add(Component.translatable("tooltip.vaporeora.converter_lining.insulation",
                Math.round((1.0f - tier.coolingMultiplier()) * 100f)).withStyle(ChatFormatting.GRAY));
        }
        final int remaining = Math.max(0, stack.getMaxDamage() - stack.getDamageValue());
        tooltip.add(Component.translatable("tooltip.vaporeora.converter_lining.uses",
            remaining, stack.getMaxDamage()).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.converter_lining.safe")
            .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
