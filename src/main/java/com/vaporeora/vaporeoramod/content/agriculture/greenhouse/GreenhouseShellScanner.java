package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import java.util.ArrayDeque;
import java.util.Deque;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.dries007.tfc.common.TFCTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Recognises a sealed greenhouse made from Firmalife greenhouse blocks.
 *
 * <p>The rules intentionally mirror Firmalife's own greenhouse flood fill:</p>
 * <ul>
 *     <li>the shell must be made of one Firmalife material tier;</li>
 *     <li>vanilla doors and trapdoors are always valid wall blocks;</li>
 *     <li>the floor is a solid block or TFC farmland;</li>
 *     <li>crops, fruit-tree blocks and other non-sturdy plants are interior.</li>
 * </ul>
 *
 * <p>Only block tags are used, never Firmalife classes, so the mod still loads
 * when Firmalife is not installed.</p>
 */
public final class GreenhouseShellScanner
{
    private static final int SCAN_RADIUS = 15;
    private static final int MAX_INTERIOR = 31 * 31 * 31;

    private static final TagKey<Block> FIRMALIFE_GREENHOUSE = tag("firmalife", "greenhouse");
    private static final TagKey<Block> FIRMALIFE_PLANTERS = tag("firmalife", "planters");
    private static final TagKey<Block> VANILLA_DOORS = tag("minecraft", "doors");
    private static final TagKey<Block> VANILLA_TRAPDOORS = tag("minecraft", "trapdoors");

    public enum Failure
    {
        OUT_OF_BOUNDS,
        UNKNOWN_MATERIAL,
        MIXED_MATERIAL,
        SECOND_CONTROLLER,
        TOO_LARGE,
        NO_MATERIAL
    }

    public record Result(BoundingBox box, LongSet interior, GreenhouseMaterial material, int tier)
    {
    }

    public record ScanOutcome(@Nullable Result result, @Nullable Failure failure, @Nullable BlockPos failurePos)
    {
        public boolean success()
        {
            return result != null;
        }
    }

    public static ScanOutcome scan(ServerLevel level, BlockPos origin)
    {
        final BoundingBox box = new BoundingBox(origin).inflatedBy(SCAN_RADIUS);
        final LongSet interior = new LongOpenHashSet();
        final Deque<BlockPos> queue = new ArrayDeque<>();

        final long originKey = origin.asLong();
        interior.add(originKey);
        queue.add(origin);

        GreenhouseMaterial material = null;

        while (!queue.isEmpty())
        {
            final BlockPos current = queue.removeFirst();
            for (Direction direction : Direction.values())
            {
                final BlockPos next = current.relative(direction);
                if (!box.isInside(next))
                {
                    return new ScanOutcome(null, Failure.OUT_OF_BOUNDS, next);
                }

                final long key = next.asLong();
                if (interior.contains(key))
                {
                    continue;
                }

                final BlockState state = level.getBlockState(next);

                if (direction == Direction.DOWN)
                {
                    // Solid blocks form the floor. Crops, fruit-tree blocks and
                    // other non-sturdy plants are interior, so their positions
                    // stay in the temperature area even after a re-scan.
                    if (isFloorBlock(level, next, state))
                    {
                        continue;
                    }
                }
                else if (state.is(FIRMALIFE_GREENHOUSE))
                {
                    final GreenhouseMaterial found = GreenhouseMaterial.from(state);
                    if (found == null)
                    {
                        return new ScanOutcome(null, Failure.UNKNOWN_MATERIAL, next);
                    }
                    if (material == null)
                    {
                        material = found;
                    }
                    else if (material != found)
                    {
                        return new ScanOutcome(null, Failure.MIXED_MATERIAL, next);
                    }
                    continue;
                }
                else if (state.is(VANILLA_DOORS) || state.is(VANILLA_TRAPDOORS))
                {
                    // Vanilla doors and trapdoors are always valid greenhouse walls.
                    continue;
                }
                else if (state.is(ModBlocks.GREENHOUSE_PORT.get()))
                {
                    // Our fluid port is a valid wall block that works with any tier.
                    continue;
                }

                // Everything else is interior space. The controller itself must be
                // inside; a second controller (normal or electric) inside the same
                // space is rejected.
                if (state.getBlock() instanceof GreenhouseControllerBlock)
                {
                    return new ScanOutcome(null, Failure.SECOND_CONTROLLER, next);
                }

                interior.add(key);
                queue.addLast(next);
                if (interior.size() > MAX_INTERIOR)
                {
                    return new ScanOutcome(null, Failure.TOO_LARGE, next);
                }
            }
        }

        if (material == null)
        {
            return new ScanOutcome(null, Failure.NO_MATERIAL, origin);
        }
        return new ScanOutcome(new Result(box, interior, material, material.tier()), null, null);
    }

    private static boolean isFloorBlock(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (state.isAir() || state.is(FIRMALIFE_PLANTERS))
        {
            return false;
        }
        if (state.is(TFCTags.Blocks.FARMLANDS) || state.is(TFCTags.Blocks.AQUEDUCTS))
        {
            return true;
        }
        if (state.is(BlockTags.CROPS)
            || state.is(TFCTags.Blocks.FRUIT_TREE_BRANCH)
            || state.is(TFCTags.Blocks.FRUIT_TREE_LEAVES)
            || state.is(TFCTags.Blocks.FRUIT_TREE_SAPLING))
        {
            return false;
        }
        return state.isFaceSturdy(level, pos, Direction.UP);
    }

    private static TagKey<Block> tag(String namespace, String path)
    {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(namespace, path));
    }

    private GreenhouseShellScanner()
    {
    }
}
