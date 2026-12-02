package com.vaporeora.vaporeoramod.content.agriculture.icecellar;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import javax.annotation.Nullable;

import com.eerussianguy.firmalife.common.blockentities.FoodShelfBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/**
 * Recognises a sealed Firmalife cellar shell. The rules mirror Firmalife's
 * cellar flood fill: every non-insulation block is interior, the shell must be
 * continuous, and the controller must be inside the room.
 *
 * <p>Unlike Firmalife, this scanner does not require a climate station or a
 * specific material tier. It only uses the {@code #firmalife:cellar_insulation}
 * block tag, so it keeps working when Firmalife changes its internal classes.</p>
 */
public final class IceCellarScanner
{
    private static final TagKey<Block> CELLAR_INSULATION =
        TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("firmalife", "cellar_insulation"));

    public enum Failure
    {
        OUT_OF_BOUNDS,
        TOO_LARGE,
        SECOND_CONTROLLER
    }

    public record Result(BoundingBox box, LongSet interior, List<BlockPos> shelves, List<BlockPos> containers)
    {
        public int volume()
        {
            return interior.size();
        }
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
        final int radius = Math.max(1, com.vaporeora.vaporeoramod.Config.ICE_CELLAR_SCAN_RADIUS.get());
        final int maxVolume = Math.max(64, com.vaporeora.vaporeoramod.Config.ICE_CELLAR_MAX_VOLUME.get());
        final BoundingBox box = new BoundingBox(origin).inflatedBy(radius);
        final LongSet interior = new LongOpenHashSet();
        final Deque<BlockPos> queue = new ArrayDeque<>();

        interior.add(origin.asLong());
        queue.addLast(origin);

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
                if (state.is(CELLAR_INSULATION))
                {
                    continue;
                }

                if (state.getBlock() instanceof IceCellarControllerBlock)
                {
                    return new ScanOutcome(null, Failure.SECOND_CONTROLLER, next);
                }

                interior.add(key);
                queue.addLast(next);
                if (interior.size() > maxVolume)
                {
                    return new ScanOutcome(null, Failure.TOO_LARGE, next);
                }
            }
        }

        final List<BlockPos> shelves = new ArrayList<>();
        final List<BlockPos> containers = new ArrayList<>();
        for (long packed : interior)
        {
            final BlockPos pos = BlockPos.of(packed);
            final BlockEntity blockEntity = level.getBlockEntity(pos);
            if (blockEntity instanceof FoodShelfBlockEntity)
            {
                shelves.add(pos);
            }
            else if (blockEntity instanceof com.eerussianguy.firmalife.common.blockentities.ClimateReceiver)
            {
                // Planters, sprinklers, etc. are not food storage.
            }
            else if (blockEntity instanceof net.dries007.tfc.common.blockentities.InventoryBlockEntity<?>
                || blockEntity instanceof net.minecraft.world.Container)
            {
                containers.add(pos);
            }
        }

        return new ScanOutcome(new Result(box, interior, List.copyOf(shelves), List.copyOf(containers)), null, null);
    }

    private IceCellarScanner()
    {
    }
}
