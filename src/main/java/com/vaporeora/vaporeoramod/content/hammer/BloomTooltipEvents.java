package com.vaporeora.vaporeoramod.content.hammer;

import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Shows the remaining hammering rounds and the current round's hit progress on
 * partially worked blooms.
 */
@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class BloomTooltipEvents
{
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        final BloomProgress progress = event.getItemStack().get(ModDataComponents.BLOOM_PROGRESS);
        if (progress == null || progress.maxIntegrity() <= 0)
        {
            return;
        }

        event.getToolTip().add(Component.translatable("tooltip.vaporeora.bloom_progress",
                progress.integrity(), progress.maxIntegrity(), progress.progress(), progress.hitsPerRound())
            .withStyle(ChatFormatting.GRAY));
    }

    private BloomTooltipEvents() {}
}
