package com.vaporeora.vaporeoramod.content.breath;

import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * High-pressure air cylinder for the oxygen tent. Its durability bar is the
 * stored air: full damage means empty, zero damage means full. The hand fan's
 * pump fills it; the tent consumes it later.
 */
public class GasCylinderItem extends Item
{
    /** 6000 units = 5 minutes at the tent's default 20 units/s. */
    public static final int MAX_AIR = 6000;
    /** One extra point so an empty cylinder is not treated as a broken item. */
    public static final int DURABILITY = MAX_AIR + 1;

    public GasCylinderItem(Properties properties)
    {
        super(properties);
    }

    public static int getAir(ItemStack stack)
    {
        if (!(stack.getItem() instanceof GasCylinderItem))
        {
            return 0;
        }
        return Math.max(0, Math.min(MAX_AIR, MAX_AIR - stack.getDamageValue()));
    }

    public static void setAir(ItemStack stack, int air)
    {
        if (!(stack.getItem() instanceof GasCylinderItem))
        {
            return;
        }
        final int clamped = Math.max(0, Math.min(MAX_AIR, air));
        stack.setDamageValue(MAX_AIR - clamped);
    }

    @Override
    public boolean isBarVisible(ItemStack stack)
    {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack)
    {
        return Math.round(13.0F * getAir(stack) / MAX_AIR);
    }

    @Override
    public int getBarColor(ItemStack stack)
    {
        return 0xE0A040;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        final int air = getAir(stack);
        final int percent = Math.round(100.0F * air / MAX_AIR);
        final int tentSeconds = Math.max(1, Config.OXYGEN_CYLINDER_TENT_SECONDS.get());
        final int seconds = Math.round(air / (float) MAX_AIR * tentSeconds);

        tooltip.add(Component.translatable("tooltip.vaporeora.gas_cylinder").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.gas_cylinder.air",
            percent, seconds).withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.vaporeora.gas_cylinder.pump").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
