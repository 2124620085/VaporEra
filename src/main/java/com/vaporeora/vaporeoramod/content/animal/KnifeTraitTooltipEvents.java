package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.HeatDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Shows the quenched trait on TFC knives. The trait is stored on the stack, so
 * this works for every item in the knife tag without modifying TFC itself.
 */
@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class KnifeTraitTooltipEvents
{
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        final ItemStack stack = event.getItemStack();
        if (!stack.is(ModTags.Items.KNIVES))
        {
            return;
        }

        final KnifeTrait trait = KnifeTraits.get(stack);
        if (trait.isQuenched())
        {
            event.getToolTip().add(Component.translatable(trait.tooltipKey()).withStyle(trait.color()));
            event.getToolTip().add(Component.translatable(trait.descriptionKey())
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
        }

        // When the knife is hot enough, tell the player how to quench it. This
        // is the only in-game hint for the throw-into-liquid action.
        if (HeatCapability.has(stack))
        {
            final HeatDefinition definition = HeatCapability.getDefinition(stack);
            final float required = Config.KNIFE_QUENCH_REQUIRES_FORGING_TEMPERATURE.get()
                ? definition.forgingTemperature()
                : Heat.HOT.getMin();
            if (HeatCapability.getTemperature(stack) >= required)
            {
                event.getToolTip().add(Component.translatable("tooltip.vaporeora.knife_quench.ready")
                    .withStyle(ChatFormatting.GOLD));
            }
        }
    }

    private KnifeTraitTooltipEvents() {}
}
