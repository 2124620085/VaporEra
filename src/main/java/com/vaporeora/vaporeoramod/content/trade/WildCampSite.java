package com.vaporeora.vaporeoramod.content.trade;

import java.util.LinkedHashMap;
import java.util.Map;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Checks the footprint that the camp builder will use, without editing terrain. */
final class WildCampSite
{
    static final int HALF_WIDTH = 2;
    private static final int ATTEMPTS = 48;
    private static final int MAX_HEIGHT_SPREAD = 4;
    private static final int MAX_PLAYER_HEIGHT_DIFFERENCE = 12;
    private static final TagKey<Block> GROUND = tag("wild_camp_ground");
    private static final TagKey<Block> CLEARABLE = tag("wild_camp_clearable");

    record Site(BlockPos center, Map<BlockPos, BlockState> foundation) {}

    private static TagKey<Block> tag(String name)
    {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("vaporeora", name));
    }

    static BlockPos find(ServerLevel level, BlockPos player, RandomSource random)
    {
        return find(level, player, random, 16, 32);
    }

    static BlockPos findPromotion(ServerLevel level, BlockPos marker, RandomSource random)
    {
        return find(level, marker, random, 0, 48);
    }

    private static BlockPos find(ServerLevel level, BlockPos player, RandomSource random, int min, int max)
    {
        for (int attempt = 0; attempt < ATTEMPTS; attempt++)
        {
            final int dx = random.nextInt(2 * max + 1) - max;
            final int dz = random.nextInt(2 * max + 1) - max;
            final int distance = dx * dx + dz * dz;
            if (distance < min * min || distance > max * max) continue;
            final BlockPos column = player.offset(dx, 0, dz);
            if (!level.hasChunkAt(column) || !level.isPositionEntityTicking(column)) continue;
            final Site site = inspect(level, column);
            if (site != null && Math.abs(site.center().getY() - player.getY()) <= MAX_PLAYER_HEIGHT_DIFFERENCE)
                return site.center();
        }
        return null;
    }

    static Site inspect(ServerLevel level, BlockPos columnCenter)
    {
        final Map<BlockPos, Integer> surfaces = new LinkedHashMap<>();
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;
        for (int x = -HALF_WIDTH; x <= HALF_WIDTH; x++)
        {
            for (int z = -HALF_WIDTH; z <= HALF_WIDTH; z++)
            {
                final BlockPos column = columnCenter.offset(x, 0, z);
                if (!level.getWorldBorder().isWithinBounds(column) || !level.hasChunkAt(column)
                    || !level.isPositionEntityTicking(column)) return null;
                final int surface = level.getHeight(Heightmap.Types.MOTION_BLOCKING, column.getX(), column.getZ());
                if (level.isOutsideBuildHeight(surface - 1)) return null;
                final BlockPos floor = column.atY(surface - 1);
                final var ground = level.getBlockState(floor);
                if (!ground.is(GROUND) || ground.hasBlockEntity() || !ground.getFluidState().isEmpty()
                    || !ground.isFaceSturdy(level, floor, Direction.UP)) return null;
                surfaces.put(column, surface);
                lowest = Math.min(lowest, surface);
                highest = Math.max(highest, surface);
                if (highest - lowest > MAX_HEIGHT_SPREAD) return null;
            }
        }

        final boolean needsDeck = highest != lowest;
        final int campY = needsDeck ? highest + 1 : highest;
        final int ceiling = campY + WildCampLayout.CLEARANCE;
        if (level.isOutsideBuildHeight(ceiling - 1)) return null;
        final Map<BlockPos, BlockState> foundation = new LinkedHashMap<>();
        for (var entry : surfaces.entrySet())
        {
            final BlockPos column = entry.getKey();
            final int surface = entry.getValue();
            for (int y = surface; y < ceiling; y++)
            {
                final BlockPos target = column.atY(y);
                final var state = level.getBlockState(target);
                if (state.hasBlockEntity() || !state.getFluidState().isEmpty()
                    || !(state.isAir() || state.is(CLEARABLE) && state.getCollisionShape(level, target).isEmpty()))
                    return null;
            }
            if (!needsDeck) continue;

            final int dx = Math.abs(column.getX() - columnCenter.getX());
            final int dz = Math.abs(column.getZ() - columnCenter.getZ());
            if ((dx == HALF_WIDTH && dz == HALF_WIDTH) || (dx == 0 && dz == 0))
            {
                for (int y = surface; y < highest; y++)
                    foundation.put(column.atY(y), WildCampLayout.oak(Wood.BlockType.STRIPPED_LOG));
            }
            foundation.put(column.atY(highest), WildCampLayout.oak(Wood.BlockType.PLANKS));
        }
        return new Site(columnCenter.atY(campY), foundation);
    }
}
