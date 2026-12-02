package com.vaporeora.vaporeoramod.content.tool;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.rock.Rock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/**
 * First stage of the jackhammer: a completed break on raw rock turns the block
 * into its cobble variant instead of removing it. The listener runs at LOWEST
 * priority on purpose: TFC's normal collapse check runs first, so the centre
 * block keeps the vanilla collapse rules. In 3x3 mode the eight side blocks are
 * converted without extra collapse checks.
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class JackhammerEvents
{
    private record Conversion(BlockState cobble, Item loose)
    {
    }

    /** Built lazily after TFC blocks are registered. */
    @Nullable
    private static Map<Block, Conversion> conversions;

    /** Cobble blocks the 3x3 second pass can clear. */
    @Nullable
    private static Set<Block> cobbleBlocks;

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreak(BlockEvent.BreakEvent event)
    {
        if (!(event.getLevel() instanceof ServerLevel level))
        {
            return;
        }

        final Player player = event.getPlayer();
        final ItemStack stack = player.getMainHandItem();
        if (!(stack.getItem() instanceof JackhammerItem) || !PoweredToolHelper.isActive(stack))
        {
            return;
        }

        final BlockState state = event.getState();
        final Conversion conversion = conversions().get(state.getBlock());
        final boolean cobble = cobbleBlocks().contains(state.getBlock());
        if (conversion == null && !cobble)
        {
            return;
        }

        final int mode = PoweredToolHelper.getMode(stack);
        if (mode == PoweredToolHelper.MODE_OFF)
        {
            return;
        }

        if (mode == PoweredToolHelper.MODE_AREA)
        {
            event.setCanceled(true);
            if (conversion != null)
            {
                convertArea(level, event.getPos(), player, stack);
            }
            else
            {
                breakAreaCobble(level, event.getPos(), player, stack);
            }
            return;
        }

        // Single-block mode only special-cases raw rock. Cobble breaks normally.
        if (conversion == null)
        {
            return;
        }

        event.setCanceled(true);
        convertOne(level, event.getPos(), state, conversion, player, stack, true, true);
    }

    /**
     * Converts one block. {@code normalLoot} uses the raw block's loot table
     * (1-4 loose rocks); 3x3 mode uses one loose rock per block instead.
     */
    private static boolean convertOne(
        ServerLevel level,
        BlockPos pos,
        BlockState state,
        Conversion conversion,
        Player player,
        ItemStack stack,
        boolean normalLoot,
        boolean playSound
    )
    {
        if (!PoweredToolHelper.consumeFuel(stack, Config.POWERED_TOOL_FUEL_PER_BLOCK.get(), player))
        {
            return false;
        }

        stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        if (!player.isCreative())
        {
            // Do not use the raw block's loot table here: an isolated raw rock
            // would drop the raw block item while we also leave cobble behind,
            // which is a duplication loop. Always drop loose rocks instead.
            final int count = normalLoot ? 1 + level.random.nextInt(4) : 1;
            PoweredToolHelper.giveOrDrop(player, new ItemStack(conversion.loose(), count), level, pos);
        }

        level.setBlockAndUpdate(pos, conversion.cobble());
        if (playSound)
        {
            level.playSound(null, pos, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.7F, 0.85F);
        }
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        return !stack.isEmpty();
    }

    /**
     * Converts a 3x3 plane perpendicular to the player's look direction. The
     * centre block already went through TFC's normal collapse check; the eight
     * side conversions deliberately do not add more checks.
     */
    private static void convertArea(ServerLevel level, BlockPos center, Player player, ItemStack stack)
    {
        final Direction.Axis axis = areaAxis(player);
        for (int a = -1; a <= 1; a++)
        {
            for (int b = -1; b <= 1; b++)
            {
                final BlockPos pos = offset(center, axis, a, b);
                final BlockState state = level.getBlockState(pos);
                final Conversion conversion = conversions().get(state.getBlock());
                if (conversion == null)
                {
                    continue;
                }
                if (!convertOne(level, pos, state, conversion, player, stack, false, false))
                {
                    return;
                }
            }
        }
        level.playSound(null, center, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.7F, 0.85F);
    }

    /**
     * Second 3x3 pass: clear the cobble face that the first pass left behind.
     * Raw rock and other blocks are ignored; this only removes cobble variants.
     */
    private static void breakAreaCobble(ServerLevel level, BlockPos center, Player player, ItemStack stack)
    {
        final Direction.Axis axis = areaAxis(player);
        for (int a = -1; a <= 1; a++)
        {
            for (int b = -1; b <= 1; b++)
            {
                final BlockPos pos = offset(center, axis, a, b);
                final BlockState state = level.getBlockState(pos);
                if (!cobbleBlocks().contains(state.getBlock()))
                {
                    continue;
                }
                if (!PoweredToolHelper.consumeFuel(stack, Config.POWERED_TOOL_FUEL_PER_BLOCK.get(), player))
                {
                    return;
                }
                // Destroy before damaging so BlockDropsEvent still sees the
                // powered tool (and collects the last block's drops).
                level.destroyBlock(pos, !player.isCreative(), player);
                stack.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
                if (stack.isEmpty())
                {
                    return;
                }
            }
        }
        level.playSound(null, center, SoundEvents.STONE_BREAK, SoundSource.BLOCKS, 0.7F, 0.85F);
    }

    private static Direction.Axis areaAxis(Player player)
    {
        Direction face = Direction.getNearest(
            player.getLookAngle().x,
            player.getLookAngle().y,
            player.getLookAngle().z
        );
        final HitResult hit = player.pick(6.0F, 0.0F, false);
        if (hit instanceof BlockHitResult blockHit)
        {
            face = blockHit.getDirection();
        }
        return face.getAxis();
    }

    private static BlockPos offset(BlockPos center, Direction.Axis axis, int a, int b)
    {
        return switch (axis)
        {
            case X -> center.offset(0, a, b);
            case Y -> center.offset(a, 0, b);
            case Z -> center.offset(a, b, 0);
        };
    }

    private static Set<Block> cobbleBlocks()
    {
        if (cobbleBlocks == null)
        {
            final Set<Block> set = Collections.newSetFromMap(new IdentityHashMap<>());
            for (Rock rock : Rock.values())
            {
                set.add(TFCBlocks.ROCK_BLOCKS.get(rock).get(Rock.BlockType.COBBLE).get());
                set.add(TFCBlocks.ROCK_BLOCKS.get(rock).get(Rock.BlockType.MOSSY_COBBLE).get());
            }
            set.add(Blocks.COBBLESTONE);
            set.add(Blocks.MOSSY_COBBLESTONE);
            set.add(Blocks.COBBLED_DEEPSLATE);
            cobbleBlocks = set;
        }
        return cobbleBlocks;
    }

    private static Map<Block, Conversion> conversions()
    {
        if (conversions == null)
        {
            final Map<Block, Conversion> map = new IdentityHashMap<>();
            for (Rock rock : Rock.values())
            {
                map.put(
                    TFCBlocks.ROCK_BLOCKS.get(rock).get(Rock.BlockType.RAW).get(),
                    new Conversion(
                        TFCBlocks.ROCK_BLOCKS.get(rock).get(Rock.BlockType.COBBLE).get().defaultBlockState(),
                        TFCBlocks.ROCK_BLOCKS.get(rock).get(Rock.BlockType.LOOSE).get().asItem()
                    )
                );
            }
            map.put(Blocks.STONE, new Conversion(Blocks.COBBLESTONE.defaultBlockState(), Blocks.COBBLESTONE.asItem()));
            map.put(Blocks.DEEPSLATE, new Conversion(Blocks.COBBLED_DEEPSLATE.defaultBlockState(), Blocks.COBBLED_DEEPSLATE.asItem()));
            conversions = map;
        }
        return conversions;
    }

    private JackhammerEvents()
    {
    }
}
