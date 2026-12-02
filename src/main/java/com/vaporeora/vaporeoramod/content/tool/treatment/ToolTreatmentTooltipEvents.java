package com.vaporeora.vaporeoramod.content.tool.treatment;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/**
 * Progress lines for the three treatment systems. The actual Unbreaking,
 * Sharpness and Efficiency lines come from vanilla's enchantment tooltip.
 */
@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class ToolTreatmentTooltipEvents
{
    @SubscribeEvent
    public static void onItemTooltip(ItemTooltipEvent event)
    {
        final ItemStack stack = event.getItemStack();
        if (!ToolTreatmentHelper.isTreatableTool(stack))
        {
            return;
        }

        final CarbonTreatment carbon = ToolTreatmentHelper.getCarbon(stack);
        if (carbon != null)
        {
            switch (carbon.stage())
            {
                case CARBURIZED -> event.getToolTip().add(Component.translatable(
                    "tooltip.vaporeora.tool.carbon.carburized").withStyle(ChatFormatting.DARK_GRAY));
                case HARDENED -> event.getToolTip().add(Component.translatable(
                    "tooltip.vaporeora.tool.carbon.hardened",
                    carbon.tempers(), Config.TOOL_UNBREAKING_MAX_LEVEL.get() - 1)
                    .withStyle(ChatFormatting.DARK_GRAY));
                case COMPLETE -> event.getToolTip().add(Component.translatable(
                    "tooltip.vaporeora.tool.carbon.complete",
                    Config.TOOL_UNBREAKING_MAX_LEVEL.get()).withStyle(ChatFormatting.GOLD));
            }
        }

        final int coldWork = ToolTreatmentHelper.getColdWork(stack);
        if (coldWork > 0)
        {
            event.getToolTip().add(Component.translatable("tooltip.vaporeora.tool.cold_work",
                coldWork, Config.TOOL_COLD_WORK_MAX_STEPS.get(),
                ToolTreatmentHelper.coldWorkBonusPercent(coldWork)).withStyle(ChatFormatting.AQUA));
        }

        final Player player = event.getEntity();
        if (player != null
            && coldWork < Config.TOOL_COLD_WORK_MAX_STEPS.get()
            && ToolTreatmentHelper.isCopperAlloyTool(stack)
            && player.getOffhandItem().is(ModTags.Items.HAMMERS)
            && stack.getMaxDamage() > 0
            && stack.getDamageValue() < ToolTreatmentHelper.coldWorkRequiredDamage(stack))
        {
            final int threshold = Math.round(100f
                - Config.TOOL_COLD_WORK_REQUIRED_DAMAGE_PERCENT.get().floatValue());
            final int current = Math.round(100f * (stack.getMaxDamage() - stack.getDamageValue())
                / stack.getMaxDamage());
            event.getToolTip().add(Component.translatable(
                "tooltip.vaporeora.tool.cold_work.need_damage", threshold, current)
                .withStyle(ChatFormatting.DARK_GRAY));
        }

        final ClayCoating clay = ToolTreatmentHelper.getClay(stack);
        if (clay != null)
        {
            event.getToolTip().add(Component.translatable("tooltip.vaporeora.tool.clay",
                Component.translatable(clay.type().nameKey()),
                Component.translatable(clay.quenched()
                    ? "tooltip.vaporeora.tool.clay.quenched"
                    : "tooltip.vaporeora.tool.clay.coated"))
                .withStyle(ChatFormatting.GRAY));
        }
    }

    private ToolTreatmentTooltipEvents() {}
}
