package com.vaporeora.vaporeoramod.content.animal.environment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveBlockEntity;
import net.dries007.tfc.common.blockentities.BlastFurnaceBlockEntity;
import net.dries007.tfc.common.blockentities.CharcoalForgeBlockEntity;
import net.dries007.tfc.common.blockentities.FirepitBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class AnimalShelter
{
    private static final TagKey<Block> BEDDING = tag("animal_bedding");
    private static final TagKey<Block> ROOFS = tag("animal_roofs");
    private static final TagKey<Block> HEAT = tag("animal_heat_sources");
    private static final TagKey<Block> PET_BEDS = tag("pet_comfort_beds");
    private static final TagKey<Block> PET_HEAT = tag("pet_comfort_heat_sources");
    private static final List<BlockPos> SOURCE_OFFSETS = sourceOffsets();

    record Cover(boolean roof, BlockPos bedding, float insulation, float warmth) {}
    record Comfort(float warmth, boolean comfortable, BlockPos destination)
    {
        static final Comfort NONE = new Comfort(0, false, null);
    }

    private AnimalShelter() {}

    static Cover cover(ServerLevel level, Mob mob, boolean pet)
    {
        final BlockPos feet = mob.blockPosition();
        final BlockPos bedding = pet ? null : beddingUnder(level, mob);
        final BlockPos base = bedding != null ? bedding : feet;
        final int maxHeight = Config.ANIMAL_MAX_ROOF_HEIGHT.get();
        final int roofY = roofY(level, base, mob.getY() + mob.getBbHeight(), maxHeight);
        final int rainHeight = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, feet.getX(), feet.getZ());
        final boolean roof = roofY != Integer.MIN_VALUE || rainHeight > base.getY() + maxHeight + 1;
        if (bedding == null || roofY == Integer.MIN_VALUE) return new Cover(roof, bedding, 0, 0);

        final float insulation = insulation(roofY - bedding.getY(), Config.ANIMAL_FULL_INSULATION_HEIGHT.get(), maxHeight);
        final int layers = level.getBlockState(bedding).getOptionalValue(StrawBeddingBlock.LAYERS).orElse(1);
        return new Cover(roof, bedding, insulation, insulation * (Config.ANIMAL_SHELTER_BONUS.get().floatValue() + 0.25f * layers));
    }

    static float insulation(int height, int fullHeight, int maxHeight)
    {
        if (height <= 0 || height > maxHeight) return 0;
        if (height <= fullHeight) return 1;
        return (float) (maxHeight - height) / (maxHeight - fullHeight);
    }

    private static BlockPos beddingUnder(ServerLevel level, Mob mob)
    {
        if (mob.getDeltaMovement().y > 0.02) return null;
        final AABB box = mob.getBoundingBox();
        final int y = Mth.floor(box.minY - 0.001);
        BlockPos best = null;
        double bestArea = 0;
        for (int x = Mth.floor(box.minX); x <= Mth.floor(box.maxX); x++)
        {
            for (int z = Mth.floor(box.minZ); z <= Mth.floor(box.maxZ); z++)
            {
                final BlockPos pos = new BlockPos(x, y, z);
                if (!level.hasChunkAt(pos)) continue;
                final BlockState state = level.getBlockState(pos);
                if (!state.is(BEDDING)) continue;
                final var shape = state.getCollisionShape(level, pos);
                if (shape.isEmpty() || Math.abs(y + shape.max(Direction.Axis.Y) - box.minY) > 0.04) continue;
                final double area = (Math.min(x + 1, box.maxX) - Math.max(x, box.minX))
                    * (Math.min(z + 1, box.maxZ) - Math.max(z, box.minZ));
                if (area > bestArea)
                {
                    bestArea = area;
                    best = pos;
                }
            }
        }
        return best;
    }

    private static int roofY(ServerLevel level, BlockPos base, double headY, int maxHeight)
    {
        final double start = Math.max(base.getY() + 1, headY - 0.01);
        final Vec3 low = new Vec3(base.getX() + 0.5, start, base.getZ() + 0.5);
        final Vec3 high = low.with(Direction.Axis.Y, Math.max(start, base.getY() + maxHeight + 1));
        for (int y = Mth.floor(start); y <= base.getY() + maxHeight && y < level.getMaxBuildHeight(); y++)
        {
            final BlockPos pos = new BlockPos(base.getX(), y, base.getZ());
            final BlockState state = level.getBlockState(pos);
            if (state.getOptionalValue(BlockStateProperties.OPEN).orElse(false)) continue;
            if (state.is(ROOFS)) return y;
            if (state.getBlock() instanceof LeavesBlock || state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS)
                || state.is(BlockTags.FENCE_GATES)) continue;

            final var shape = state.getCollisionShape(level, pos, CollisionContext.empty());
            if (shape.clip(low, high, pos) != null) return y;
        }
        return Integer.MIN_VALUE;
    }

    static Comfort comfort(ServerLevel level, Mob mob, boolean pet)
    {
        return comfortAt(level, mob.blockPosition(), mob.getEyePosition(), pet, mob);
    }

    static float heatAt(ServerLevel level, BlockPos pos, float eyeHeight)
    {
        return comfortAt(level, pos, Vec3.atBottomCenterOf(pos).add(0, eyeHeight, 0), false, null).warmth();
    }

    private static Comfort comfortAt(ServerLevel level, BlockPos origin, Vec3 eyes, boolean pet, Mob mob)
    {
        float warmth = 0;
        BlockPos destination = null;
        for (BlockPos offset : SOURCE_OFFSETS)
        {
            final BlockPos pos = origin.offset(offset);
            if (!level.hasChunkAt(pos)) continue;
            final BlockState state = level.getBlockState(pos);
            final boolean bed = pet && (state.is(BlockTags.BEDS) || state.is(PET_BEDS));
            final float heat = heat(level, pos, state, pet);
            if (!bed && heat <= 0) continue;
            final double distance = Math.sqrt(offset.distSqr(BlockPos.ZERO));
            final int radius = bed ? 4 : 6;
            if (distance <= radius && clearTo(level, eyes, pos))
            {
                if (pet) return new Comfort(Config.ANIMAL_PET_COMFORT_BONUS.get().floatValue(), true, null);
                warmth = Math.max(warmth, heat * (float) (1 - distance / (radius + 1)));
            }
            else if (pet && destination == null && distance <= radius + 2)
            {
                for (Direction side : Direction.Plane.HORIZONTAL)
                {
                    final BlockPos target = pos.relative(side, bed ? 1 : 2);
                    if (safeStand(level, mob, target) && clearTo(level, Vec3.atCenterOf(target), pos)
                        && clearTo(level, eyes, target))
                    {
                        destination = target;
                        break;
                    }
                }
            }
        }
        return new Comfort(Math.min(8, warmth), false, destination);
    }

    private static float heat(ServerLevel level, BlockPos pos, BlockState state, boolean pet)
    {
        if (!state.is(HEAT) && !(pet && state.is(PET_HEAT))) return 0;
        if (state.hasBlockEntity())
        {
            final var entity = level.getBlockEntity(pos);
            if (entity instanceof FirepitBlockEntity firepit) return firepit.getTemperature() / 80f;
            if (entity instanceof CharcoalForgeBlockEntity forge) return forge.getTemperature() / 80f;
            if (entity instanceof BlastFurnaceBlockEntity furnace) return furnace.getTemperature() / 80f;
            if (entity instanceof HotBlastStoveBlockEntity stove) return stove.getTemperature() / 80f;
        }
        if (!state.getOptionalValue(BlockStateProperties.LIT).orElse(true)) return 0;
        return 8;
    }

    private static boolean clearTo(ServerLevel level, Vec3 start, BlockPos target)
    {
        final BlockHitResult hit = level.clip(new ClipContext(start, Vec3.atCenterOf(target),
            ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target);
    }

    static boolean safeStand(ServerLevel level, Mob mob, BlockPos pos)
    {
        final BlockPos below = pos.below();
        // Limit occupancy checks to loaded chunks, including the sides of wide animals.
        final AABB box = mob.getDimensions(mob.getPose()).makeBoundingBox(Vec3.atBottomCenterOf(pos));
        if (!level.hasChunkAt(BlockPos.containing(box.minX, box.minY, box.minZ))
            || !level.hasChunkAt(BlockPos.containing(box.maxX, box.maxY, box.maxZ))) return false;
        final BlockState ground = level.getBlockState(below);
        if (!ground.isFaceSturdy(level, below, Direction.UP) || dangerous(ground)) return false;
        for (BlockPos occupied : BlockPos.betweenClosed(
            BlockPos.containing(box.minX + 0.001, box.minY, box.minZ + 0.001),
            BlockPos.containing(box.maxX - 0.001, box.maxY - 0.001, box.maxZ - 0.001)))
        {
            if (dangerous(level.getBlockState(occupied))) return false;
        }
        return !level.getBlockCollisions(mob, box).iterator().hasNext();
    }

    private static boolean dangerous(BlockState state)
    {
        return !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE) || state.is(BlockTags.CAMPFIRES)
            || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.POWDER_SNOW)
            || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE);
    }

    private static List<BlockPos> sourceOffsets()
    {
        final List<BlockPos> offsets = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(-8, -3, -8, 8, 3, 8))
        {
            if (pos.distSqr(BlockPos.ZERO) <= 64) offsets.add(pos.immutable());
        }
        offsets.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
        return List.copyOf(offsets);
    }

    private static TagKey<Block> tag(String path)
    {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("vaporeora", path));
    }
}
