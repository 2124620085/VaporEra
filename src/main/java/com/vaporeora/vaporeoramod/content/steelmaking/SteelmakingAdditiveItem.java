package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * Auxiliary steelmaking additives for sulfur removal, silicon heating and
 * manganese deoxidation.
 */
public class SteelmakingAdditiveItem extends Item
{
    public enum Role
    {
        DESULFURIZER("desulfurizer"),
        FERROSILICON("ferrosilicon"),
        FERROMANGANESE("ferromanganese");

        private final String key;

        Role(String key)
        {
            this.key = key;
        }

        public String key()
        {
            return key;
        }
    }

    private final Role role;

    public SteelmakingAdditiveItem(Role role, Properties properties)
    {
        super(properties);
        this.role = role;
    }

    public Role role()
    {
        return role;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora." + role.key())
            .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora." + role.key() + ".slot")
            .withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
