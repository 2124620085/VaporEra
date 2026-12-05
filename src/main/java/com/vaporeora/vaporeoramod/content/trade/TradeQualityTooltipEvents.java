package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class TradeQualityTooltipEvents
{
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        final TradeQuality quality = event.getItemStack().getOrDefault(ModDataComponents.QUALITY, TradeQuality.NONE);
        if (quality == TradeQuality.NONE)
        {
            return;
        }
        final int color = switch (quality)
        {
            case COPPER -> 0xCD895E;
            case IRON -> 0xE1E5EA;
            case STEEL -> 0x87B8E7;
            case NONE -> 0xFFFFFF;
        };
        event.getToolTip().add(Component.translatable("tooltip.vaporeora.quality." + quality.getSerializedName())
            .withColor(color));
    }

    private TradeQualityTooltipEvents() {}
}
