package com.vaporeora.vaporeoramod.content.breath;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

/**
 * Leather respirator worn in the Curios mask slot. The item's durability bar
 * is repurposed as its stored air: full damage means empty, zero damage means
 * full. The manager consumes it before the player's own breath meter. It only
 * refills after it has been taken off and the player is in fresh air.
 */
public class RespiratorItem extends Item implements ICurioItem
{
    public static final int MAX_AIR = 1200;
    /** One extra point so an empty respirator is not treated as a broken item. */
    public static final int DURABILITY = MAX_AIR + 1;

    public RespiratorItem(Properties properties)
    {
        super(properties);
    }

    public static int getAir(ItemStack stack)
    {
        if (!(stack.getItem() instanceof RespiratorItem))
        {
            return 0;
        }
        return Math.max(0, Math.min(MAX_AIR, MAX_AIR - stack.getDamageValue()));
    }

    public static void setAir(ItemStack stack, int air)
    {
        if (!(stack.getItem() instanceof RespiratorItem))
        {
            return;
        }
        final int clamped = Math.max(0, Math.min(MAX_AIR, air));
        stack.setDamageValue(MAX_AIR - clamped);
    }

    @Override
    public boolean canEquipFromUse(SlotContext slotContext, ItemStack stack)
    {
        return true;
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
        return 0x4FC3F7;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag)
    {
        tooltip.add(Component.translatable("tooltip.vaporeora.respirator").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.respirator.air",
            Math.round(100.0F * getAir(stack) / MAX_AIR)).withStyle(ChatFormatting.DARK_AQUA));
        tooltip.add(Component.translatable("tooltip.vaporeora.respirator.smoke").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.vaporeora.respirator.empty").withStyle(ChatFormatting.DARK_GRAY));
        super.appendHoverText(stack, context, tooltip, flag);
    }
}
