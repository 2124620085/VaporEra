package com.vaporeora.vaporeoramod.content.minesupport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.client.TFCSounds;
import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock;
import net.dries007.tfc.common.blocks.wood.VerticalSupportBlock;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.dries007.tfc.common.entities.misc.TFCFallingBlockEntity;
import net.dries007.tfc.common.fluids.FluidProperty;
import net.dries007.tfc.common.recipes.CollapseRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Shared span, load, conversion and collapse logic for the tiered supports.
 */
public final class MineSupportHelper
{
    private static final TagKey<Block> ORES = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("c", "ores"));
    private static boolean suppressCollapseWarnings = false;

    private MineSupportHelper() {}

    public static boolean isSuppressingCollapseWarnings()
    {
        return suppressCollapseWarnings;
    }

    public static boolean isOurBeam(BlockState state)
    {
        return state.getBlock() instanceof TieredSupportBeamBlock;
    }

    public static boolean isRepairItem(ItemStack stack, MineSupportTier tier)
    {
        if (tier == MineSupportTier.WOOD)
        {
            return stack.is(TFCTags.Items.SUPPORT_BEAMS);
        }
        return stack.is(ModItems.supportItem(tier).get());
    }

    public static Direction.Axis beamAxis(BlockState state)
    {
        if (!state.hasProperty(BlockStateProperties.NORTH))
        {
            return null;
        }
        final boolean north = state.getValue(BlockStateProperties.NORTH);
        final boolean east = state.getValue(BlockStateProperties.EAST);
        final boolean south = state.getValue(BlockStateProperties.SOUTH);
        final boolean west = state.getValue(BlockStateProperties.WEST);

        final boolean ns = north || south;
        final boolean ew = east || west;
        if (ns && ew)
        {
            if ((north && south) && !(east && west))
            {
                return Direction.Axis.Z;
            }
            if ((east && west) && !(north && south))
            {
                return Direction.Axis.X;
            }
            return (north && south) ? Direction.Axis.Z : Direction.Axis.X;
        }
        if (ns)
        {
            return Direction.Axis.Z;
        }
        if (ew)
        {
            return Direction.Axis.X;
        }
        return null;
    }

    public static List<BlockPos> collectSpan(Level level, BlockPos pos, BlockState state)
    {
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block))
        {
            return List.of(pos.immutable());
        }
        final MineSupportTier tier = block.getTier();
        final Direction.Axis axis = beamAxis(state);
        if (axis == null)
        {
            return List.of(pos.immutable());
        }

        final List<BlockPos> result = new ArrayList<>();
        result.add(pos.immutable());
        final Direction[] directions = axis == Direction.Axis.X
            ? new Direction[] {Direction.EAST, Direction.WEST}
            : new Direction[] {Direction.SOUTH, Direction.NORTH};

        for (Direction direction : directions)
        {
            final BlockPos.MutableBlockPos cursor = pos.mutable();
            for (int i = 0; i < 8; i++)
            {
                cursor.move(direction);
                final BlockState at = level.getBlockState(cursor);
                if (at.getBlock() instanceof TieredSupportBeamBlock other && other.getTier() == tier)
                {
                    result.add(cursor.immutable());
                }
                else
                {
                    break;
                }
            }
        }
        return result;
    }

    public static List<BlockPos> collectTfcSpan(Level level, BlockPos pos, BlockState state)
    {
        final Direction.Axis axis = beamAxis(state);
        if (axis == null)
        {
            return List.of(pos.immutable());
        }
        final List<BlockPos> result = new ArrayList<>();
        result.add(pos.immutable());
        final Direction[] directions = axis == Direction.Axis.X
            ? new Direction[] {Direction.EAST, Direction.WEST}
            : new Direction[] {Direction.SOUTH, Direction.NORTH};

        for (Direction direction : directions)
        {
            final BlockPos.MutableBlockPos cursor = pos.mutable();
            for (int i = 0; i < 8; i++)
            {
                cursor.move(direction);
                final BlockState at = level.getBlockState(cursor);
                if (isTfcHorizontalSupport(at))
                {
                    result.add(cursor.immutable());
                }
                else
                {
                    break;
                }
            }
        }
        return result;
    }

    private static boolean isTfcHorizontalSupport(BlockState state)
    {
        return state.getBlock() instanceof HorizontalSupportBlock
            && !(state.getBlock() instanceof TieredSupportBeamBlock);
    }

    public static List<BlockPos> collectVanillaWoodSpan(Level level, BlockPos pos, BlockState state)
    {
        final Direction.Axis axis = beamAxis(state);
        if (axis == null)
        {
            return List.of(pos.immutable());
        }
        final List<BlockPos> result = new ArrayList<>();
        result.add(pos.immutable());
        final Direction[] directions = axis == Direction.Axis.X
            ? new Direction[] {Direction.EAST, Direction.WEST}
            : new Direction[] {Direction.SOUTH, Direction.NORTH};

        for (Direction direction : directions)
        {
            final BlockPos.MutableBlockPos cursor = pos.mutable();
            for (int i = 0; i < 8; i++)
            {
                cursor.move(direction);
                final BlockState at = level.getBlockState(cursor);
                if (isTfcHorizontalSupport(at))
                {
                    result.add(cursor.immutable());
                }
                else
                {
                    break;
                }
            }
        }
        return result;
    }

    /**
     * Converts a vanilla TFC wood span to the mod's broken wooden beams, or
     * restores a broken wooden span back to its original TFC wood blocks.
     */
    public static void convertVanillaWoodSpan(Level level, BlockPos origin, boolean broken)
    {
        final BlockState originState = level.getBlockState(origin);
        if (broken)
        {
            if (!isTfcHorizontalSupport(originState))
            {
                return;
            }
            final List<BlockPos> span = collectVanillaWoodSpan(level, origin, originState);
            final double load = calculateLoad(level, span);
            final double capacity = capacity(MineSupportTier.WOOD, span.size());
            final Block target = ModBlocks.brokenBeam(MineSupportTier.WOOD).get();
            for (BlockPos pos : span)
            {
                final BlockState oldState = level.getBlockState(pos);
                if (!isTfcHorizontalSupport(oldState))
                {
                    continue;
                }
                final String originalId = BuiltInRegistries.BLOCK.getKey(oldState.getBlock()).toString();
                final BlockState newState = copyConnectionState(target.defaultBlockState(), oldState);
                level.setBlock(pos, newState, Block.UPDATE_ALL);
                if (level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity be)
                {
                    be.setWoodBreakData(span.size(), load, capacity, originalId);
                }
            }
            playBreakEffects(level, origin);
            notifyNearby(level, origin, Component.translatable("message.vaporeora.mine_support.break"));
        }
        else
        {
            if (!(originState.getBlock() instanceof TieredSupportBeamBlock block)
                || block.getTier() != MineSupportTier.WOOD
                || !block.isBroken())
            {
                return;
            }
            final List<BlockPos> span = collectSpan(level, origin, originState);
            for (BlockPos pos : span)
            {
                final BlockState oldState = level.getBlockState(pos);
                if (!(oldState.getBlock() instanceof TieredSupportBeamBlock wood)
                    || wood.getTier() != MineSupportTier.WOOD
                    || !wood.isBroken())
                {
                    continue;
                }
                final String originalId = level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity be
                    ? be.getOriginalBlockId()
                    : "";
                Block original = null;
                final ResourceLocation id = ResourceLocation.tryParse(originalId);
                if (id != null)
                {
                    original = BuiltInRegistries.BLOCK.get(id);
                }
                if (original == null || original == Blocks.AIR)
                {
                    original = TFCBlocks.WOODS.get(Wood.OAK).get(Wood.BlockType.HORIZONTAL_SUPPORT).get();
                }
                final BlockState newState = copyConnectionState(original.defaultBlockState(), oldState);
                level.setBlock(pos, newState, Block.UPDATE_ALL);
                if (level.getBlockEntity(pos) instanceof VanillaWoodSupportBeamBlockEntity be)
                {
                    be.resetAfterRepair(Config.MINESUPPORT_GRACE_TICKS.get());
                }
            }
            level.playSound(null, origin, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
            notifyNearby(level, origin, Component.translatable("message.vaporeora.mine_support.repair.done"));
        }
    }

    public static double calculateLoad(Level level, List<BlockPos> span)
    {
        if (span.isEmpty())
        {
            return 0;
        }
        final Direction.Axis axis = beamAxis(level.getBlockState(span.get(0)));
        final Direction.Axis resolvedAxis = axis == null ? Direction.Axis.X : axis;
        final int depth = Math.max(1, Config.MINESUPPORT_ROOF_DEPTH.get());
        final int halfDepth = depth / 2;
        final int height = Math.max(1, Config.MINESUPPORT_ROOF_HEIGHT.get());

        final Set<BlockPos> roof = new HashSet<>();
        for (BlockPos beamPos : span)
        {
            for (int perpendicular = -halfDepth; perpendicular <= halfDepth; perpendicular++)
            {
                for (int dy = 1; dy <= height; dy++)
                {
                    final BlockPos roofPos = resolvedAxis == Direction.Axis.X
                        ? beamPos.offset(0, dy, perpendicular)
                        : beamPos.offset(perpendicular, dy, 0);
                    roof.add(roofPos);
                }
            }
        }

        double sum = 0;
        for (BlockPos roofPos : roof)
        {
            final BlockState state = level.getBlockState(roofPos);
            sum += blockWeight(level, roofPos, state);
        }

        final double depthFactor = 1.0 + Math.max(0, -span.get(0).getY()) * (Config.MINESUPPORT_DEPTH_STRESS_PER_20.get() / 20.0);
        return sum * depthFactor;
    }

    private static double blockWeight(Level level, BlockPos pos, BlockState state)
    {
        if (state.isAir())
        {
            return 0;
        }
        if (!state.getFluidState().isEmpty())
        {
            return 0.3;
        }
        final float hardness = state.getDestroySpeed(level, pos);
        if (hardness < 0)
        {
            return 0;
        }
        double weight = 1.0 + Math.max(0.0, hardness - 1.0) * 0.25;
        weight = Math.max(0.8, Math.min(1.4, weight));
        if (state.is(ORES))
        {
            weight += 0.2;
        }
        return weight;
    }

    public static double capacity(MineSupportTier tier, int span)
    {
        final double standard = Config.MINESUPPORT_STANDARD_SPAN.get();
        final double actual = Math.max(1, span);
        return Math.max(1.0, tier.baseCapacity() * Math.pow(standard / actual, 2));
    }

    public static void convertSpan(Level level, BlockPos origin, boolean broken)
    {
        final BlockState originState = level.getBlockState(origin);
        if (!(originState.getBlock() instanceof TieredSupportBeamBlock originBlock))
        {
            return;
        }
        final MineSupportTier tier = originBlock.getTier();
        final List<BlockPos> span = collectSpan(level, origin, originState);
        final Block targetBlock = broken
            ? ModBlocks.brokenBeam(tier).get()
            : ModBlocks.intactBeam(tier).get();

        for (BlockPos pos : span)
        {
            final BlockState oldState = level.getBlockState(pos);
            if (!(oldState.getBlock() instanceof TieredSupportBeamBlock oldBlock) || oldBlock.getTier() != tier)
            {
                continue;
            }
            final TieredSupportBeamBlockEntity oldBe = level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity be ? be : null;
            final BlockState newState = copyConnectionState(targetBlock.defaultBlockState(), oldState);
            level.setBlock(pos, newState, Block.UPDATE_ALL);
            if (level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity newBe && oldBe != null)
            {
                newBe.copyFrom(oldBe);
            }
        }
    }

    private static BlockState copyConnectionState(BlockState target, BlockState source)
    {
        target = target.setValue(BlockStateProperties.NORTH, source.getValue(BlockStateProperties.NORTH));
        target = target.setValue(BlockStateProperties.EAST, source.getValue(BlockStateProperties.EAST));
        target = target.setValue(BlockStateProperties.SOUTH, source.getValue(BlockStateProperties.SOUTH));
        target = target.setValue(BlockStateProperties.WEST, source.getValue(BlockStateProperties.WEST));
        final FluidProperty.FluidKey fluid = source.getValue(VerticalSupportBlock.FLUID);
        return target.setValue(VerticalSupportBlock.FLUID, fluid);
    }

    public static int repairCost(int span)
    {
        return Math.max(1, (Math.max(1, span) + 1) / 2);
    }

    public static void repairSpan(Level level, BlockPos pos, Player player, ItemStack stack)
    {
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block) || !block.isBroken())
        {
            return;
        }
        final MineSupportTier tier = block.getTier();
        final List<BlockPos> span = collectSpan(level, pos, state);
        final int cost = repairCost(span.size());
        if (stack.getCount() < cost)
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.mine_support.repair.need", cost), true);
            return;
        }
        if (!player.isCreative())
        {
            stack.shrink(cost);
        }
        if (tier == MineSupportTier.WOOD)
        {
            convertVanillaWoodSpan(level, pos, false);
            return;
        }
        convertSpan(level, pos, false);
        for (BlockPos spanPos : span)
        {
            if (level.getBlockEntity(spanPos) instanceof TieredSupportBeamBlockEntity be)
            {
                be.resetAfterRepair(Config.MINESUPPORT_GRACE_TICKS.get());
            }
        }
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.8F);
        player.displayClientMessage(Component.translatable("message.vaporeora.mine_support.repair.done"), true);
    }

    public static void sendStatus(Level level, BlockPos pos, Player player)
    {
        final BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TieredSupportBeamBlock block))
        {
            return;
        }
        final TieredSupportBeamBlockEntity be = level.getBlockEntity(pos) instanceof TieredSupportBeamBlockEntity entity ? entity : null;
        final Component tierName = Component.translatable(block.getTier().translationKey());
        if (block.isBroken())
        {
            final int seconds = be == null ? 0 : (be.getWarningTicks() + 19) / 20;
            if (seconds > 0)
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.mine_support.broken", tierName, be.getSpan(), seconds), true);
            }
            else
            {
                player.displayClientMessage(Component.translatable("message.vaporeora.mine_support.broken_idle", tierName, be == null ? 0 : be.getSpan()), true);
            }
            return;
        }
        final int percent = be == null || be.getCapacity() <= 0
            ? 0
            : (int) Math.round(be.getLoad() / be.getCapacity() * 100.0);
        if (be != null && be.isDisturbed(level))
        {
            final int seconds = (int) ((be.getDisturbedUntil() - level.getGameTime() + 19) / 20);
            player.displayClientMessage(Component.translatable("message.vaporeora.mine_support.status_disturbed",
                tierName, be.getSpan(), percent, seconds), true);
            return;
        }
        final int intact = countIntactSpans(level, pos,
            Config.MINESUPPORT_COUNT_RADIUS.get(),
            Config.MINESUPPORT_COUNT_VERTICAL.get(),
            Config.MINESUPPORT_COUNT_TFC_BEAMS.get());
        player.displayClientMessage(Component.translatable("message.vaporeora.mine_support.status", tierName, be == null ? 0 : be.getSpan(), percent, intact), true);
    }

    public static int countIntactSpans(Level level, BlockPos focus, double radius, int vertical, boolean countTfc)
    {
        final int horizontal = (int) Math.ceil(radius);
        final Set<BlockPos> visited = new HashSet<>();
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(focus.offset(-horizontal, -vertical, -horizontal), focus.offset(horizontal, vertical, horizontal)))
        {
            if (visited.contains(pos))
            {
                continue;
            }
            final BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof TieredSupportBeamBlock block)
            {
                final List<BlockPos> span = collectSpan(level, pos, state);
                visited.addAll(span);
                if (!block.isBroken())
                {
                    count++;
                }
            }
            else if (countTfc && isTfcHorizontalSupport(state))
            {
                final List<BlockPos> span = collectTfcSpan(level, pos, state);
                visited.addAll(span);
                count++;
            }
        }
        return count;
    }

    public static void resolveCollapse(Level level, BlockPos center, int intact)
    {
        if (intact <= 0)
        {
            if (!triggerTfcCollapse(level, center))
            {
                localCollapse(level, center,
                    Config.MINESUPPORT_MEDIUM_RADIUS.get(),
                    Config.MINESUPPORT_MEDIUM_MAX_BLOCKS.get());
            }
        }
        else if (intact <= 2)
        {
            localCollapse(level, center,
                Config.MINESUPPORT_MEDIUM_RADIUS.get(),
                Config.MINESUPPORT_MEDIUM_MAX_BLOCKS.get());
        }
        else
        {
            localCollapse(level, center,
                Config.MINESUPPORT_LOCAL_RADIUS.get(),
                Config.MINESUPPORT_LOCAL_MAX_BLOCKS.get());
        }
        notifyNearby(level, center, Component.translatable("message.vaporeora.mine_support.collapse"));
    }

    public static boolean triggerTfcCollapse(Level level, BlockPos center)
    {
        if (level.isClientSide())
        {
            return false;
        }
        suppressCollapseWarnings = true;
        try
        {
            final boolean result = CollapseRecipe.startCollapse(level, center);
            if (result)
            {
                level.playSound(null, center, TFCSounds.ROCK_SLIDE_LONG.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            return result;
        }
        finally
        {
            suppressCollapseWarnings = false;
        }
    }

    public static void localCollapse(Level level, BlockPos center, int radius, int maxBlocks)
    {
        if (level.isClientSide())
        {
            return;
        }
        final List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -2, -radius), center.offset(radius, 4, radius)))
        {
            final BlockState state = level.getBlockState(pos);
            if (CollapseRecipe.canCollapse(state) && TFCFallingBlockEntity.canFallInDirection(level, pos, Direction.DOWN))
            {
                candidates.add(pos.immutable());
            }
        }
        if (candidates.isEmpty())
        {
            return;
        }
        Collections.shuffle(candidates, new Random(level.random.nextLong()));
        final int count = Math.min(maxBlocks, candidates.size());
        for (int i = 0; i < count; i++)
        {
            final BlockPos pos = candidates.get(i);
            final BlockState state = level.getBlockState(pos);
            if (CollapseRecipe.canCollapse(state))
            {
                CollapseRecipe.collapseBlock(level, pos, state);
            }
        }
        level.playSound(null, center, TFCSounds.ROCK_SLIDE_SHORT.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
    }

    public static void playBreakEffects(Level level, BlockPos pos)
    {
        final BlockState state = level.getBlockState(pos);
        if (level instanceof ServerLevel server)
        {
            server.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, state),
                pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                24, 0.45, 0.45, 0.45, 0.02);
        }
        level.playSound(null, pos, SoundEvents.ANVIL_BREAK, SoundSource.BLOCKS, 1.0F, 0.6F);
    }

    public static void playWarningEffects(Level level, BlockPos pos)
    {
        final BlockState state = level.getBlockState(pos);
        if (level instanceof ServerLevel server)
        {
            server.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, state),
                pos.getX() + 0.5, pos.getY() + 0.45, pos.getZ() + 0.5,
                6, 0.35, 0.15, 0.35, 0.01);
        }
        level.playSound(null, pos, SoundEvents.WOODEN_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.35F, 0.55F);
    }

    public static void notifyNearby(Level level, BlockPos pos, Component message)
    {
        final double rangeSq = 16.0 * 16.0;
        for (Player player : level.players())
        {
            if (player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= rangeSq)
            {
                player.displayClientMessage(message, true);
            }
        }
    }
}
