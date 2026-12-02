package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.tool.treatment.ToolTreatmentHelper;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.component.heat.Heat;
import net.dries007.tfc.common.component.heat.HeatCapability;
import net.dries007.tfc.common.component.heat.HeatDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
 * Barrel long-press quenching for knives that do not carry an active tool
 * treatment. Knives with a clay layer or an in-progress carburizing state are
 * left to {@code ToolBarrelQuenchEvents}.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class KnifeBarrelQuenchEvents
{
    private static final Map<Player, Session> SESSIONS = new WeakHashMap<>();

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event)
    {
        if (event.getLevel().isClientSide || event.isCanceled())
        {
            return;
        }

        final Player player = event.getEntity();
        if (player.isSpectator())
        {
            return;
        }

        final Level level = event.getLevel();
        final BlockPos pos = event.getPos();
        final ItemStack stack = event.getItemStack();
        if (!stack.is(ModTags.Items.KNIVES) || !HeatCapability.has(stack))
        {
            return;
        }

        // Clay coating and carburizing states are handled by the tool handler.
        if (ToolTreatmentHelper.hasActiveTreatment(stack))
        {
            return;
        }

        final KnifeQuenchMedium medium = BarrelQuenchHelper.mediumInBarrel(level, pos);
        if (medium == null)
        {
            return;
        }

        final HeatDefinition definition = HeatCapability.getDefinition(stack);
        final float required = Config.KNIFE_QUENCH_REQUIRES_FORGING_TEMPERATURE.get()
            ? definition.forgingTemperature()
            : Heat.HOT.getMin();
        final long now = level.getGameTime();
        final Session session = SESSIONS.get(player);
        final boolean continuing = session != null && session.matches(pos, medium, now);
        final float temperature = HeatCapability.getTemperature(stack);

        if (!continuing && temperature < required)
        {
            return;
        }

        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);

        final float cooling = (float) (medium.coolingPerClick()
            * Config.KNIFE_BARREL_QUENCH_COOLING_MULTIPLIER.get());
        final float newTemperature = Math.max(0.0f, temperature - cooling);
        HeatCapability.setTemperature(stack, newTemperature);

        if (continuing && session.completed())
        {
            if (temperature > 0.0f)
            {
                BarrelQuenchHelper.playCoolingEffects(level, pos, medium);
            }
            SESSIONS.put(player, session.completed(now));
            return;
        }

        SESSIONS.put(player, new Session(pos.immutable(), medium, now, false));
        BarrelQuenchHelper.playCoolingEffects(level, pos, medium);

        if (newTemperature <= Config.KNIFE_QUENCH_COMPLETE_TEMPERATURE.get())
        {
            final KnifeTrait current = KnifeTraits.get(stack);
            final KnifeTrait trait = medium.trait();
            final boolean canApply = current == KnifeTrait.NONE || Config.KNIFE_QUENCH_ALLOW_REQUENCH.get();
            if (canApply)
            {
                KnifeTraits.set(stack, trait);
                player.displayClientMessage(Component.translatable("message.vaporeora.knife_quench.success",
                    Component.translatable(trait.nameKey()).withStyle(trait.color())), true);
                BarrelQuenchHelper.playCompletionEffects(level, pos, medium);
            }
            SESSIONS.put(player, new Session(pos.immutable(), medium, now, true));
        }
    }

    private record Session(BlockPos pos, KnifeQuenchMedium medium, long lastClickTick, boolean completed)
    {
        boolean matches(BlockPos otherPos, KnifeQuenchMedium otherMedium, long now)
        {
            return pos.equals(otherPos) && medium == otherMedium
                && now - lastClickTick <= BarrelQuenchHelper.HOLD_TIMEOUT_TICKS;
        }

        Session completed(long now)
        {
            return new Session(pos, medium, now, true);
        }
    }

    private KnifeBarrelQuenchEvents() {}
}
