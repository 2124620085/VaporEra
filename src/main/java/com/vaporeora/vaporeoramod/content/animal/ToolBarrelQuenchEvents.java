package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.tool.treatment.CarbonTreatment;
import com.vaporeora.vaporeoramod.content.tool.treatment.ClayCoating;
import com.vaporeora.vaporeoramod.content.tool.treatment.ToolTreatmentHelper;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Barrel long-press quenching for tools with an active clay or carburizing
 * state. The anvil starts the state; this handler performs the heat/quench
 * step and advances the treatment when the tool cools to the completion
 * temperature.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class ToolBarrelQuenchEvents
{
    private static final Map<Player, Session> SESSIONS = new WeakHashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
    {
        if (event.getLevel().isClientSide || event.isCanceled()
            || !(event.getLevel() instanceof ServerLevel level))
        {
            return;
        }

        final Player player = event.getEntity();
        if (player.isSpectator())
        {
            return;
        }

        final BlockPos pos = event.getPos();
        final ItemStack stack = event.getItemStack();
        if (!ToolTreatmentHelper.isHeatTreatable(stack))
        {
            return;
        }

        final long now = level.getGameTime();
        final Session oldSession = SESSIONS.get(player);
        final KnifeQuenchMedium medium = BarrelQuenchHelper.mediumInBarrel(level, pos);
        if (medium == null)
        {
            return;
        }

        final boolean continuing = oldSession != null && oldSession.matches(pos, medium, now);
        final float temperature = HeatCapability.getTemperature(stack);
        final ToolTreatmentHelper.QuenchKind kind;
        final float startTemperature;
        if (continuing)
        {
            kind = oldSession.kind();
            startTemperature = oldSession.startTemperature();
        }
        else
        {
            kind = ToolTreatmentHelper.quenchKind(stack, temperature);
            if (kind == ToolTreatmentHelper.QuenchKind.NONE)
            {
                return;
            }
            startTemperature = temperature;
        }

        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);

        final float cooling = (float) (medium.coolingPerClick()
            * Config.KNIFE_BARREL_QUENCH_COOLING_MULTIPLIER.get());
        final float newTemperature = Math.max(0.0f, temperature - cooling);
        HeatCapability.setTemperature(stack, newTemperature);

        if (continuing && oldSession.completed())
        {
            if (temperature > 0.0f)
            {
                BarrelQuenchHelper.playCoolingEffects(level, pos, medium);
            }
            SESSIONS.put(player, oldSession.completed(now));
            return;
        }

        SESSIONS.put(player, new Session(pos.immutable(), medium, now, false, kind, startTemperature));
        BarrelQuenchHelper.playCoolingEffects(level, pos, medium);

        if (newTemperature > Config.KNIFE_QUENCH_COMPLETE_TEMPERATURE.get())
        {
            return;
        }

        complete(level, player, stack, kind);
        BarrelQuenchHelper.playCompletionEffects(level, pos, medium);
        SESSIONS.put(player, new Session(pos.immutable(), medium, now, true, kind, startTemperature));
    }

    private static void complete(ServerLevel level, Player player, ItemStack stack,
        ToolTreatmentHelper.QuenchKind kind)
    {
        switch (kind)
        {
            case EDGE ->
            {
                final ClayCoating clay = ToolTreatmentHelper.getClay(stack);
                if (clay != null && !clay.quenched())
                {
                    ToolTreatmentHelper.setClay(stack, clay.withQuenched());
                    player.displayClientMessage(Component.translatable(
                        "message.vaporeora.tool.edge_quenched"), true);
                }
            }
            case CARBON_HARDEN ->
            {
                final CarbonTreatment carbon = ToolTreatmentHelper.getCarbon(stack);
                if (carbon != null && carbon.stage() == CarbonTreatment.Stage.CARBURIZED)
                {
                    ToolTreatmentHelper.setCarbon(stack, carbon.withStage(CarbonTreatment.Stage.HARDENED));
                    player.displayClientMessage(Component.translatable(
                        "message.vaporeora.tool.carbon_hardened"), true);
                }
            }
            case CARBON_TEMPER ->
            {
                final CarbonTreatment carbon = ToolTreatmentHelper.getCarbon(stack);
                if (carbon != null && carbon.stage() == CarbonTreatment.Stage.HARDENED)
                {
                    final int newLevel = ToolTreatmentHelper.applyUnbreaking(stack,
                        carbon.tempers() + 2, level);
                    final int maxLevel = Config.TOOL_UNBREAKING_MAX_LEVEL.get();
                    final boolean complete = newLevel >= maxLevel;
                    final int tempers = carbon.tempers() + 1;
                    ToolTreatmentHelper.setCarbon(stack, new CarbonTreatment(
                        complete ? CarbonTreatment.Stage.COMPLETE : CarbonTreatment.Stage.HARDENED,
                        tempers));
                    player.displayClientMessage(Component.translatable(complete
                        ? "message.vaporeora.tool.carbon_tempered_complete"
                        : "message.vaporeora.tool.carbon_tempered", newLevel), true);
                }
            }
            case CARBON_REHARDEN -> player.displayClientMessage(Component.translatable(
                "message.vaporeora.tool.carbon_rehardened"), true);
            case NONE ->
            {
            }
        }
    }

    private record Session(BlockPos pos, KnifeQuenchMedium medium, long lastClickTick, boolean completed,
        ToolTreatmentHelper.QuenchKind kind, float startTemperature)
    {
        boolean matches(BlockPos otherPos, KnifeQuenchMedium otherMedium, long now)
        {
            return pos.equals(otherPos) && medium == otherMedium
                && now - lastClickTick <= BarrelQuenchHelper.HOLD_TIMEOUT_TICKS;
        }

        Session completed(long now)
        {
            return new Session(pos, medium, now, true, kind, startTemperature);
        }
    }

    private ToolBarrelQuenchEvents() {}
}
