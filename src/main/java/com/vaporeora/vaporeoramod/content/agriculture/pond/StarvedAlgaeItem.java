package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

public final class StarvedAlgaeItem extends Item
{
    public StarvedAlgaeItem(Properties properties)
    {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flags)
    {
        final String nutrient = stack.get(ModDataComponents.ALGAE_DEFICIENCY.get());
        if ("phosphorus".equals(nutrient) || "potassium".equals(nutrient))
        {
            tooltip.add(Component.translatable("message.vaporeora.algae_pond.deficiency." + nutrient));
        }
    }
}
