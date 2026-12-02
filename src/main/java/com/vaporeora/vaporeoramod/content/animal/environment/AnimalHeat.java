package com.vaporeora.vaporeoramod.content.animal.environment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import com.vaporeora.vaporeoramod.Config;
import net.dries007.tfc.util.climate.Climate;
import net.dries007.tfc.util.tracker.WeatherHelpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;

final class AnimalHeat
{
    static final float SEEK_THRESHOLD = 0.4f;
    private static final int SEEK_RADIUS = 16;
    private static final int MAX_PATH_ATTEMPTS = 4;
    private static final ResourceLocation WOODEN_BUCKET = ResourceLocation.fromNamespaceAndPath("tfc", "wooden_bucket");
    private static final TagKey<Fluid> FRESH_WATER = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("tfc", "any_fresh_water"));
    private static final TagKey<Fluid> COOL_WATER = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("vaporeora", "animal_cooling_water"));
    private static final TagKey<Fluid> SPRING_WATER = TagKey.create(Registries.FLUID, ResourceLocation.fromNamespaceAndPath("vaporeora", "animal_warming_water"));
    private static final List<BlockPos> WATER_OFFSETS = waterOffsets();

    enum Water
    {
        DRY("dry_ground", 0), BANK("near_water", 2), IMMERSED("in_water", 6), HOT_SPRING("hot_spring", -4);

        final String translation;
        final float cooling;

        Water(String translation, float cooling)
        {
            this.translation = translation;
            this.cooling = cooling;
        }

        boolean immersed()
        {
            return this == IMMERSED || this == HOT_SPRING;
        }
    }

    record Exposure(float shade, Water water, float facility, float ventilation, AnimalClimateEquipment.Limits equipment)
    {
        boolean coolingSpot()
        {
            return Float.isFinite(equipment.coolingTarget()) || shade >= 0.6f || water.cooling > 0 || facility > 0 || ventilation > 0;
        }
    }

    private record Candidate(BlockPos pos, double score) {}

    private AnimalHeat() {}

    static boolean isWoodenBucket(ItemStack stack)
    {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(WOODEN_BUCKET);
    }

    static boolean isFreshWater(FluidStack stack)
    {
        return stack.is(FRESH_WATER);
    }

    static Exposure exposure(ServerLevel level, Mob mob, BlockPos feet, AnimalClimateEquipment.Limits equipment)
    {
        final float shade = shade(level, feet.above((int) Math.floor(mob.getBbHeight())), feet);
        final var fluid = level.getFluidState(feet);
        final var nearby = nearbyCooling(level, feet);
        final Water water = fluid.is(SPRING_WATER) ? Water.HOT_SPRING : fluid.is(COOL_WATER) ? Water.IMMERSED
            : nearby.bank() ? Water.BANK : Water.DRY;
        return new Exposure(shade, water, nearby.facility(), ventilation(level, feet), equipment);
    }

    static float feltTemperature(ServerLevel level, BlockPos pos, Exposure exposure, float air, float wetness, float humidity, float heatSources)
    {
        final float wind = Config.ANIMAL_HEAT_WIND.get()
            ? Math.min(5, WeatherHelpers.windMS(Climate.get(level).getWind(level, pos))) * (1 - exposure.shade() * 0.5f) : 0;
        final float evaporation = exposure.water() == Water.HOT_SPRING ? 0 : wetness * (4 - 3 * humidity);
        return air - exposure.shade() * Config.ANIMAL_HEAT_SHADE_BONUS.get().floatValue()
            - waterAndFacilityCooling(exposure) - exposure.ventilation() - evaporation - wind + heatSources;
    }

    private static float waterAndFacilityCooling(Exposure exposure)
    {
        final float water = exposure.water().cooling;
        return water < 0 ? water + exposure.facility() : Math.max(water, exposure.facility());
    }

    static float heatWave(ServerLevel level, long day, float outdoorAir)
    {
        if (!Config.ANIMAL_HEAT_WAVES.get() || !level.dimensionType().hasSkyLight() || outdoorAir < 20) return 0;
        final long cycle = Math.floorDiv(day, 12);
        final int start = Math.floorMod(net.minecraft.util.Mth.murmurHash3Mixer((int) (level.getSeed() ^ (level.getSeed() >>> 32) ^ cycle)), 10);
        final int dayInCycle = Math.floorMod(day, 12);
        return dayInCycle >= start && dayInCycle < start + 3 ? Config.ANIMAL_HEAT_WAVE_BONUS.get().floatValue() : 0;
    }

    static BlockPos findCoolingSpot(ServerLevel level, Mob mob, Exposure current, float currentHeat, float air)
    {
        final BlockPos origin = mob.blockPosition();
        final double currentCooling = coolingScore(current, air, currentHeat);
        final var tanks = AnimalClimateEquipment.nearby(level, origin, SEEK_RADIUS, 2);
        final List<AABB> occupied = new ArrayList<>();
        final long now = level.getGameTime();
        for (Mob other : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(2 * SEEK_RADIUS + 4, 6, 2 * SEEK_RADIUS + 4),
            candidate -> candidate != mob && candidate.isAlive() && !candidate.isSpectator()))
        {
            occupied.add(other.getBoundingBox());
            final var sample = AnimalEnvironmentEvents.sample(other);
            if (sample != null && sample.heatDominant && sample.coolingTarget != null
                && sample.gameTick >= now - AnimalEnvironmentEvents.INTERVAL && level.dimension().equals(sample.dimension))
            {
                occupied.add(standingBox(other, sample.coolingTarget));
            }
        }
        final List<Candidate> candidates = new ArrayList<>();
        final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dx = -SEEK_RADIUS; dx <= SEEK_RADIUS; dx++)
        {
            for (int dz = -SEEK_RADIUS; dz <= SEEK_RADIUS; dz++)
            {
                final int distanceSquared = dx * dx + dz * dz;
                if (distanceSquared == 0 || distanceSquared > SEEK_RADIUS * SEEK_RADIUS) continue;
                cursor.setWithOffset(origin, dx, 0, dz);
                if (!level.hasChunkAt(cursor)) continue;
                for (int dy = -2; dy <= 2; dy++)
                {
                    cursor.setY(origin.getY() + dy);
                    final var floor = level.getBlockState(cursor.below());
                    if (!floor.isFaceSturdy(level, cursor.below(), Direction.UP)
                        || !level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()
                        || !level.getFluidState(cursor).isEmpty()) continue;
                    final Exposure spot = exposure(level, mob, cursor, AnimalClimateEquipment.at(level, cursor, tanks));
                    // A wide animal can finish at the next block's boundary.
                    if (Float.isFinite(spot.equipment().coolingTarget()) && mob.getBbWidth() >= 1
                        && !Float.isFinite(AnimalClimateEquipment.at(level, cursor.offset(1, 0, 1), tanks).coolingTarget())) continue;
                    final double cooling = coolingScore(spot, air, 0);
                    if ((!spot.coolingSpot() && currentHeat <= 0) || cooling <= currentCooling + 0.1) continue;
                    final double score = cooling - Math.sqrt(distanceSquared + dy * dy) * 0.15;
                    candidates.add(new Candidate(cursor.immutable(), score));
                }
            }
        }

        candidates.sort(Comparator.comparingDouble(Candidate::score).reversed());
        int pathAttempts = 0;
        int warmthChecks = 0;
        for (Candidate candidate : candidates)
        {
            final AABB destination = standingBox(mob, candidate.pos()).inflate(0.15, 0, 0.15);
            if (occupied.stream().anyMatch(destination::intersects)) continue;
            if (!AnimalShelter.safeStand(level, mob, candidate.pos())) continue;
            if (++warmthChecks > 8) break;
            final float warmth = AnimalShelter.heatAt(level, candidate.pos(), mob.getEyeHeight());
            if (coolingScore(exposure(level, mob, candidate.pos(), AnimalClimateEquipment.at(level, candidate.pos(), tanks)), air, warmth) <= currentCooling + 0.1) continue;
            final var path = mob.getNavigation().createPath(candidate.pos(), 0);
            if (path != null && path.canReach() && path.getTarget().equals(candidate.pos())) return candidate.pos();
            if (++pathAttempts >= MAX_PATH_ATTEMPTS) break;
        }
        return null;
    }

    static boolean hasRoomAt(ServerLevel level, Mob mob, BlockPos pos)
    {
        final AABB destination = standingBox(mob, pos).inflate(0.15, 0, 0.15);
        return level.getEntitiesOfClass(Mob.class, destination,
            other -> other != mob && other.isAlive() && !other.isSpectator()).isEmpty();
    }

    private static AABB standingBox(Mob mob, BlockPos pos)
    {
        final var size = mob.getDimensions(mob.getPose());
        final Vec3 center = Vec3.atBottomCenterOf(pos);
        // Path#getEntityPosAtNode offsets wide animals toward the space between blocks.
        final double offset = (int) (mob.getBbWidth() + 1) * 0.5;
        final Vec3 pathEnd = new Vec3(pos.getX() + offset, pos.getY(), pos.getZ() + offset);
        return size.makeBoundingBox(center).minmax(size.makeBoundingBox(pathEnd));
    }

    private static double coolingScore(Exposure exposure, float air, float warmth)
    {
        final float naturalCooling = exposure.shade() * Config.ANIMAL_HEAT_SHADE_BONUS.get().floatValue()
            + waterAndFacilityCooling(exposure) + exposure.ventilation() - warmth;
        return naturalCooling - exposure.equipment().adjustment(air - naturalCooling);
    }

    private static float shade(ServerLevel level, BlockPos head, BlockPos feet)
    {
        if (!level.dimensionType().hasSkyLight()) return 0;
        final int sky = level.getBrightness(LightLayer.SKY, head);
        final int canopy = level.getHeight(Heightmap.Types.MOTION_BLOCKING, feet.getX(), feet.getZ());
        if (sky <= 4) return 1;
        if (sky <= 10 || canopy > head.getY() + 1) return 0.6f;
        return sky < 15 ? 0.3f : 0;
    }

    private record Nearby(boolean bank, float facility) {}

    private static Nearby nearbyCooling(ServerLevel level, BlockPos feet)
    {
        final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        boolean bank = false;
        float facility = 0;
        for (BlockPos offset : WATER_OFFSETS)
        {
            pos.setWithOffset(feet, offset);
            if (!level.hasChunkAt(pos)) continue;
            final var state = level.getBlockState(pos);
            if (state.getFluidState().is(COOL_WATER)) bank = true;
            facility = Math.max(facility, AnimalWaterTroughBlock.cooling(state));
            if (state.is(BlockTags.ICE)) facility = Math.max(facility, 2);
        }
        return new Nearby(bank, facility);
    }

    private static float ventilation(ServerLevel level, BlockPos feet)
    {
        for (int y = 0; y <= 1; y++)
        {
            for (Direction direction : Direction.Plane.HORIZONTAL)
            {
                for (int distance = 1; distance <= 6; distance++)
                {
                    final BlockPos pos = feet.above(y).relative(direction, distance);
                    if (!level.hasChunkAt(pos)) break;
                    final var state = level.getBlockState(pos);
                    if (state.getBlock() instanceof AnimalAirDuctBlock
                        && state.getValue(AnimalAirDuctBlock.FACING) == direction.getOpposite()
                        && level.hasNeighborSignal(pos)) return 4;
                    if (!state.getCollisionShape(level, pos).isEmpty()) break;
                }
            }
        }
        return 0;
    }

    private static List<BlockPos> waterOffsets()
    {
        final List<BlockPos> offsets = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(-2, -1, -2, 2, 0, 2))
        {
            if (pos.distSqr(BlockPos.ZERO) <= 4 && !pos.equals(BlockPos.ZERO)) offsets.add(pos.immutable());
        }
        return List.copyOf(offsets);
    }
}
