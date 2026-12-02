package com.vaporeora.vaporeoramod.content.tool.treatment;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The anvil is the shared bench for all three tool treatment lines.
 *
 * <p>Only main-hand, non-sneaking right-clicks with a matching tool state are
 * cancelled; every other anvil interaction falls through to TFC's normal
 * forging GUI. The offhand decides which step runs:</p>
 * <ul>
 *     <li>clay-quenched tool, no material needed -> finish the edge</li>
 *     <li>hot iron/steel tool + charcoal -> carburize</li>
 *     <li>metal tool + clay -> coat the edge</li>
 *     <li>cold copper-alloy tool + hammer -> cold forge</li>
 * </ul>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class ToolTreatmentEvents
{
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
    {
        if (event.getLevel().isClientSide
            || event.isCanceled()
            || event.getHand() != InteractionHand.MAIN_HAND
            || !(event.getLevel() instanceof ServerLevel level))
        {
            return;
        }

        final Player player = event.getEntity();
        if (player.isShiftKeyDown() || player.isSpectator())
        {
            return;
        }

        final BlockPos pos = event.getPos();
        final BlockState state = level.getBlockState(pos);
        if (!state.is(TFCTags.Blocks.ANVILS))
        {
            return;
        }

        final ItemStack tool = event.getItemStack();
        if (!ToolTreatmentHelper.isTreatableTool(tool))
        {
            return;
        }

        final ItemStack offhand = player.getOffhandItem();
        final boolean handled = finishEdge(level, player, tool)
            || carburize(level, player, tool, offhand)
            || coat(level, player, tool, offhand)
            || coldWork(level, player, tool, offhand, pos);

        if (handled)
        {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    private static boolean finishEdge(ServerLevel level, Player player, ItemStack tool)
    {
        final ClayCoating clay = ToolTreatmentHelper.getClay(tool);
        if (clay == null || !clay.quenched())
        {
            return false;
        }
        if (HeatCapability.getTemperature(tool) > Config.TOOL_EDGE_FINISH_MAX_TEMPERATURE.get())
        {
            return false;
        }

        final int enchantmentLevel = ToolTreatmentHelper.applyEdgeEnchantment(tool, clay.type().level(), level);
        if (enchantmentLevel <= 0)
        {
            return false;
        }

        ToolTreatmentHelper.clearClay(tool);
        final String key = ToolTreatmentHelper.isSharpTool(tool)
            ? "message.vaporeora.tool.edge_finished.sharpness"
            : "message.vaporeora.tool.edge_finished.efficiency";
        player.displayClientMessage(Component.translatable(key, enchantmentLevel), true);

        level.playSound(null, player.blockPosition(), SoundEvents.ANVIL_USE, SoundSource.PLAYERS, 0.8f, 1.2f);
        level.sendParticles(ParticleTypes.CRIT,
            player.getX(), player.getY() + 1.0, player.getZ(),
            8, 0.3, 0.2, 0.3, 0.1);
        return true;
    }

    private static boolean carburize(ServerLevel level, Player player, ItemStack tool, ItemStack offhand)
    {
        if (!ToolTreatmentHelper.isIronSteelTool(tool)
            || !ToolTreatmentHelper.isHeatTreatable(tool)
            || ToolTreatmentHelper.getCarbon(tool) != null
            || ToolTreatmentHelper.getClay(tool) != null
            || !ToolTreatmentHelper.isCarburizingMaterial(offhand))
        {
            return false;
        }

        if (Config.TOOL_CARBURIZE_REQUIRES_FORGING_TEMPERATURE.get()
            && HeatCapability.getTemperature(tool) < ToolTreatmentHelper.forgingTemperature(tool))
        {
            return false;
        }

        if (!player.getAbilities().instabuild)
        {
            offhand.shrink(1);
        }
        ToolTreatmentHelper.setCarbon(tool, new CarbonTreatment(CarbonTreatment.Stage.CARBURIZED, 0));
        final int unbreaking = ToolTreatmentHelper.applyUnbreaking(tool, 1, level);
        player.displayClientMessage(Component.translatable("message.vaporeora.tool.carburized", unbreaking), true);

        level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.6f, 0.8f);
        level.sendParticles(ParticleTypes.LARGE_SMOKE,
            player.getX(), player.getY() + 1.0, player.getZ(),
            10, 0.25, 0.2, 0.25, 0.01);
        return true;
    }

    private static boolean coat(ServerLevel level, Player player, ItemStack tool, ItemStack offhand)
    {
        final ClayCoating.ClayType type = ToolTreatmentHelper.clayType(offhand);
        if (type == null
            || !ToolTreatmentHelper.isHeatTreatable(tool)
            || ToolTreatmentHelper.getClay(tool) != null)
        {
            return false;
        }

        final CarbonTreatment carbon = ToolTreatmentHelper.getCarbon(tool);
        if (carbon != null && carbon.active())
        {
            return false;
        }

        if (!player.getAbilities().instabuild)
        {
            offhand.shrink(1);
        }
        ToolTreatmentHelper.setClay(tool, new ClayCoating(type, false));
        player.displayClientMessage(Component.translatable("message.vaporeora.tool.coated",
            Component.translatable(type.nameKey())), true);

        level.playSound(null, player.blockPosition(), SoundEvents.GRAVEL_PLACE, SoundSource.PLAYERS, 0.6f, 1.1f);
        level.sendParticles(ParticleTypes.CLOUD,
            player.getX(), player.getY() + 1.0, player.getZ(),
            6, 0.2, 0.15, 0.2, 0.01);
        return true;
    }

    private static boolean coldWork(ServerLevel level, Player player, ItemStack tool, ItemStack offhand,
        BlockPos pos)
    {
        if (!ToolTreatmentHelper.isCopperAlloyTool(tool)
            || ToolTreatmentHelper.getClay(tool) != null
            || !offhand.is(ModTags.Items.HAMMERS))
        {
            return false;
        }

        final int current = ToolTreatmentHelper.getColdWork(tool);
        if (current >= Config.TOOL_COLD_WORK_MAX_STEPS.get())
        {
            return false;
        }
        if (HeatCapability.getTemperature(tool) >= Heat.HOT.getMin())
        {
            return false;
        }

        // The tool must be worn down first: cold working straightens the deformed metal.
        if (tool.getMaxDamage() <= 0
            || tool.getDamageValue() < ToolTreatmentHelper.coldWorkRequiredDamage(tool))
        {
            return false;
        }

        ToolTreatmentHelper.applyColdWork(tool, current + 1);
        final int repaired = Math.min(tool.getDamageValue(), ToolTreatmentHelper.coldWorkRepairAmount(tool));
        if (repaired > 0)
        {
            tool.setDamageValue(tool.getDamageValue() - repaired);
        }
        if (!player.getAbilities().instabuild && Config.TOOL_COLD_WORK_HAMMER_DAMAGE.get() > 0)
        {
            offhand.hurtAndBreak(Config.TOOL_COLD_WORK_HAMMER_DAMAGE.get(), player, EquipmentSlot.OFFHAND);
        }

        final int percent = ToolTreatmentHelper.coldWorkBonusPercent(current + 1);
        player.displayClientMessage(Component.translatable("message.vaporeora.tool.cold_worked", percent,
            repaired), true);

        level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.8f, 1.0f);
        level.sendParticles(ParticleTypes.CRIT,
            pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
            6, 0.25, 0.15, 0.25, 0.08);
        return true;
    }

    private ToolTreatmentEvents() {}
}
