package com.vaporeora.vaporeoramod.content.minesupport;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock;
import net.dries007.tfc.util.events.CollapseEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Watches for the second trigger that turns a broken support into a warning,
 * and for fake/real collapses that leave nearby supports disturbed.
 *
 * <p>The countdown only starts when a natural rock / ore is mined nearby, or a
 * real TFC collapse starts nearby. A static guard suppresses warnings caused by
 * our own {@code CollapseRecipe.startCollapse} call so one collapse does not
 * immediately restart every broken support.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class MineSupportEvents
{
    private MineSupportEvents() {}

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event)
    {
        if (!(event.getLevel() instanceof ServerLevel level) || MineSupportHelper.isSuppressingCollapseWarnings())
        {
            return;
        }
        final BlockState state = level.getBlockState(event.getPos());
        if (!state.is(TFCTags.Blocks.CAN_TRIGGER_COLLAPSE))
        {
            return;
        }
        warnBrokenSupportsNear(level, event.getPos());
    }

    @SubscribeEvent
    public static void onCollapse(CollapseEvent event)
    {
        if (!(event.getLevel() instanceof ServerLevel level) || MineSupportHelper.isSuppressingCollapseWarnings())
        {
            return;
        }
        disturbSupportsNear(level, event.getCenterPos());
        if (!event.isFake())
        {
            warnBrokenSupportsNear(level, event.getCenterPos());
        }
    }

    private static void disturbSupportsNear(ServerLevel level, BlockPos center)
    {
        final int horizontal = (int) Math.ceil(Config.MINESUPPORT_COUNT_RADIUS.get());
        final int vertical = Config.MINESUPPORT_COUNT_VERTICAL.get();
        final Set<BlockPos> seen = new HashSet<>();
        boolean notified = false;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-horizontal, -vertical, -horizontal), center.offset(horizontal, vertical, horizontal)))
        {
            final BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TieredSupportBeamBlock)
            {
                if (seen.contains(pos))
                {
                    continue;
                }
                final List<BlockPos> span = MineSupportHelper.collectSpan(level, pos, state);
                seen.addAll(span);
                for (BlockPos spanPos : span)
                {
                    if (level.getBlockEntity(spanPos) instanceof TieredSupportBeamBlockEntity be)
                    {
                        be.setDisturbed(level, Config.MINESUPPORT_DISTURB_TICKS.get());
                    }
                }
                if (!notified)
                {
                    notified = true;
                    MineSupportHelper.playWarningEffects(level, pos);
                    MineSupportHelper.notifyNearby(level, pos, Component.translatable("message.vaporeora.mine_support.disturbed"));
                }
            }
            else if (state.getBlock() instanceof HorizontalSupportBlock)
            {
                if (seen.contains(pos))
                {
                    continue;
                }
                final List<BlockPos> span = MineSupportHelper.collectVanillaWoodSpan(level, pos, state);
                seen.addAll(span);
                for (BlockPos spanPos : span)
                {
                    if (level.getBlockEntity(spanPos) instanceof VanillaWoodSupportBeamBlockEntity be)
                    {
                        be.setDisturbed(level, Config.MINESUPPORT_DISTURB_TICKS.get());
                    }
                }
                if (!notified)
                {
                    notified = true;
                    MineSupportHelper.playWarningEffects(level, pos);
                    MineSupportHelper.notifyNearby(level, pos, Component.translatable("message.vaporeora.mine_support.disturbed"));
                }
            }
        }
    }

    private static void warnBrokenSupportsNear(ServerLevel level, BlockPos center)
    {
        final int horizontal = (int) Math.ceil(Config.MINESUPPORT_COUNT_RADIUS.get());
        final int vertical = Config.MINESUPPORT_COUNT_VERTICAL.get();
        final Set<BlockPos> seen = new HashSet<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-horizontal, -vertical, -horizontal), center.offset(horizontal, vertical, horizontal)))
        {
            final BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof TieredSupportBeamBlock block) || !block.isBroken())
            {
                continue;
            }
            if (seen.contains(pos))
            {
                continue;
            }
            // Only start one countdown per span, not once per broken beam block.
            final List<BlockPos> span = MineSupportHelper.collectSpan(level, pos, state);
            seen.addAll(span);
            if (level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity be)
            {
                be.startWarning(level, center.immutable());
            }
        }
    }
}
