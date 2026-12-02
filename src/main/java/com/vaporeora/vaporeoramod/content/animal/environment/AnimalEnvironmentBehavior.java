package com.vaporeora.vaporeoramod.content.animal.environment;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.dries007.tfc.common.entities.livestock.pet.TamableMammal;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;

final class AnimalEnvironmentBehavior
{
    private static final ResourceLocation SLOW = ResourceLocation.fromNamespaceAndPath("vaporeora", "animal_environment_slow");
    private static final int GROUP_RADIUS = 12;
    private static final int GROUP_CACHE = 60;

    private AnimalEnvironmentBehavior() {}

    static void update(ServerLevel level, Mob mob, AnimalEnvironmentSample sample, long now)
    {
        final Brain<?> brain = mob.getBrain();
        final boolean heat = sample.heatDominant;
        final boolean wet = !heat && sample.wetness >= AnimalEnvironmentEvents.WET;
        final boolean stressed = sample.stress > AnimalEnvironmentEvents.SLIGHT;
        final boolean busy = !idle(mob);
        final double slowdown = (stressed ? 0.05 + 0.35 * sample.stress : 0) + (wet ? 0.15 : 0);
        final var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null)
        {
            if (slowdown > 0 && !busy)
            {
                final double amount = -Math.round(Math.min(0.5, slowdown) * 100) / 100.0;
                final var current = speed.getModifier(SLOW);
                if (current == null || current.amount() != amount)
                    speed.addOrUpdateTransientModifier(new AttributeModifier(SLOW, amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            else speed.removeModifier(SLOW);
        }
        if (busy || !brain.checkMemory(MemoryModuleType.WALK_TARGET, MemoryStatus.REGISTERED))
        {
            sample.coolingTarget = null;
            sample.nextCoolingSearch = now;
            clearWalk(mob, sample, false);
            return;
        }

        if (heat)
        {
            seekCooling(level, mob, sample, now);
            return;
        }
        sample.seekingCooling = false;
        sample.coolingTarget = null;
        sample.nextCoolingSearch = now;

        final boolean huddling = sample.stress >= AnimalEnvironmentEvents.HUDDLE;
        if (!huddling) sample.groupExpiry = 0;
        if (mob instanceof TamableMammal && stressed)
        {
            if (sample.comfort.comfortable())
            {
                hold(mob, sample);
                return;
            }
            if (sample.comfort.destination() != null && AnimalShelter.safeStand(level, mob, sample.comfort.destination()))
            {
                walk(mob, sample, sample.comfort.destination(), 1, 0.65f);
                return;
            }
        }
        if (huddling)
        {
            if (sample.groupExpiry <= now) assignGroup(level, mob, sample, now);
            if (sample.groupTarget != null && mob.blockPosition().distSqr(sample.groupTarget) <= GROUP_RADIUS * GROUP_RADIUS)
            {
                if (mob.blockPosition().distManhattan(sample.groupTarget) <= 2) hold(mob, sample);
                else walk(mob, sample, sample.groupTarget, 2, 0.6f);
                return;
            }
        }
        if (wet && sample.stage < 2)
        {
            if (now >= sample.nextRestlessMove)
            {
                sample.nextRestlessMove = now + 40 + 20 * mob.getRandom().nextInt(3);
                for (int i = 0; i < 8; i++)
                {
                    final int dx = mob.getRandom().nextInt(9) - 4;
                    final int dz = mob.getRandom().nextInt(9) - 4;
                    if (dx * dx + dz * dz < 4 || dx * dx + dz * dz > 16) continue;
                    final BlockPos pos = mob.blockPosition().offset(dx, 0, dz);
                    if (AnimalShelter.safeStand(level, mob, pos))
                    {
                        walk(mob, sample, pos, 1, 0.6f);
                        return;
                    }
                }
            }
            return;
        }
        clearWalk(mob, sample, true);
    }

    private static void seekCooling(ServerLevel level, Mob mob, AnimalEnvironmentSample sample, long now)
    {
        if (sample.stress <= AnimalEnvironmentEvents.SLIGHT)
        {
            if (sample.seekingCooling && sample.tankCooling > 0)
            {
                sample.coolingTarget = null;
                hold(mob, sample);
                return;
            }
            sample.seekingCooling = false;
            sample.coolingTarget = null;
            sample.nextCoolingSearch = now;
            clearWalk(mob, sample, true);
            return;
        }
        if (sample.stress >= AnimalHeat.SEEK_THRESHOLD)
        {
            sample.seekingCooling = true;
            if (now >= sample.nextCoolingSearch)
            {
                sample.nextCoolingSearch = now + 100;
                sample.coolingTarget = AnimalHeat.findCoolingSpot(level, mob, sample.heatExposure, sample.comfort.warmth(), sample.heatAir);
            }
        }
        if (sample.seekingCooling)
        {
            final BlockPos target = sample.coolingTarget;
            if (target != null && !target.equals(mob.blockPosition())
                && AnimalHeat.hasRoomAt(level, mob, target) && AnimalShelter.safeStand(level, mob, target))
            {
                walk(mob, sample, target, 0, 0.75f);
                return;
            }
            sample.coolingTarget = null;
            if (sample.heatExposure.coolingSpot())
            {
                hold(mob, sample);
                return;
            }
        }
        clearWalk(mob, sample, true);
    }

    private static boolean idle(Mob mob)
    {
        final Brain<?> brain = mob.getBrain();
        if (mob.isNoAi() || mob.isVehicle() || mob.isPassenger() || mob.isInWater() || mob.isOnFire() || mob.getTarget() != null
            || mob.getLastHurtByMob() != null && mob.tickCount - mob.getLastHurtByMobTimestamp() < 100) return false;
        if (brain.hasMemoryValue(MemoryModuleType.IS_PANICKING)
            || brain.hasMemoryValue(MemoryModuleType.BREED_TARGET)
            || brain.hasMemoryValue(MemoryModuleType.AVOID_TARGET)
            || brain.hasMemoryValue(MemoryModuleType.TEMPTING_PLAYER)
            || brain.hasMemoryValue(MemoryModuleType.ATTACK_TARGET)) return false;
        return !(mob instanceof TamableMammal pet) || !pet.isSleeping() && !pet.isSitting()
            && brain.getActiveNonCoreActivity().map(activity -> activity == Activity.IDLE).orElse(true);
    }

    private static void assignGroup(ServerLevel level, Mob mob, AnimalEnvironmentSample sample, long now)
    {
        sample.groupExpiry = now + GROUP_CACHE;
        sample.groupTarget = null;
        final List<Mob> group = new ArrayList<>();
        group.add(mob);
        final var nearby = level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(GROUP_RADIUS),
            other -> other != mob && other.isAlive() && mob.getType() == other.getType()
                && mob.distanceToSqr(other) <= GROUP_RADIUS * GROUP_RADIUS && AnimalEnvironmentEvents.coldEnabled(other));
        nearby.sort(Comparator.<Mob>comparingDouble(mob::distanceToSqr).thenComparingInt(Mob::getId));
        for (Mob other : nearby)
        {
            final var member = AnimalEnvironmentEvents.sample(other);
            if (member == null || member.stress < AnimalEnvironmentEvents.HUDDLE || !idle(other)) continue;
            if (member.groupExpiry > now && member.groupTarget != null) continue;
            // Each pair in the group is actually within range. Do not chain across distant pens.
            if (group.stream().allMatch(current -> current.distanceToSqr(other) <= GROUP_RADIUS * GROUP_RADIUS)) group.add(other);
        }
        if (group.size() < 2) return;

        Vec3 center = Vec3.ZERO;
        for (Mob member : group) center = center.add(member.position());
        center = center.scale(1d / group.size());
        BlockPos anchor = null;
        float bestInsulation = 0;
        for (Mob member : group)
        {
            final var cover = AnimalEnvironmentEvents.sample(member).cover;
            if (cover.bedding() != null && cover.insulation() > bestInsulation
                && Vec3.atCenterOf(cover.bedding()).distanceToSqr(center) <= 36)
            {
                anchor = cover.bedding();
                bestInsulation = cover.insulation();
            }
        }
        if (anchor == null)
        {
            final BlockPos centroid = BlockPos.containing(center);
            for (int dy : new int[] {0, 1, -1})
            {
                final BlockPos candidate = centroid.offset(0, dy, 0);
                if (AnimalShelter.safeStand(level, mob, candidate))
                {
                    anchor = candidate;
                    break;
                }
            }
        }
        if (anchor == null) return;
        for (Mob member : group)
        {
            final var memberSample = AnimalEnvironmentEvents.sample(member);
            memberSample.groupTarget = anchor;
            memberSample.groupExpiry = sample.groupExpiry;
        }
    }

    private static void walk(Mob mob, AnimalEnvironmentSample sample, BlockPos pos, int distance, float speed)
    {
        if (sample.ownedTarget != null && sample.ownedTarget.getTarget().currentBlockPosition().equals(pos)
            && mob.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)
            && mob.getBrain().getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == sample.ownedTarget) return;
        sample.ownedTarget = new WalkTarget(pos, speed, distance);
        mob.getBrain().setMemoryWithExpiry(MemoryModuleType.WALK_TARGET, sample.ownedTarget, 35);
    }

    private static void hold(Mob mob, AnimalEnvironmentSample sample)
    {
        if (mob.getBrain().hasMemoryValue(MemoryModuleType.WALK_TARGET)) mob.getNavigation().stop();
        walk(mob, sample, mob.blockPosition(), 0, 0.6f);
    }

    private static void clearWalk(Mob mob, AnimalEnvironmentSample sample, boolean stopNavigation)
    {
        if (sample.ownedTarget == null) return;
        final Brain<?> brain = mob.getBrain();
        if (brain.getMemory(MemoryModuleType.WALK_TARGET).orElse(null) == sample.ownedTarget)
        {
            brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            if (stopNavigation) mob.getNavigation().stop();
        }
        sample.ownedTarget = null;
    }

    static void clear(Mob mob, AnimalEnvironmentSample sample)
    {
        final var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(SLOW);
        clearWalk(mob, sample, true);
    }
}
