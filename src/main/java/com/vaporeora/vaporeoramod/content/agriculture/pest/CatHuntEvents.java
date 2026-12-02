package com.vaporeora.vaporeoramod.content.agriculture.pest;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.common.entities.livestock.pet.TFCCat;
import net.dries007.tfc.common.entities.prey.Pest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Gives tamed TFC cats a small pest-control territory.
 *
 * <p>TFC pets use a brain rather than goal selectors, and their FIGHT activity
 * already contains chase/melee behaviors. Rather than adding goals, this class
 * periodically writes {@code ATTACK_TARGET} for pests inside the cat's HOME
 * territory. TFC's own activity update then switches the cat into FIGHT; when
 * the fight ends, {@code refreshCommandOnNextTick()} restores RELAX/HUNT/etc.</p>
 *
 * <p>When a pest crosses the territory boundary the cat gives up the chase and
 * waits at the boundary for a configurable time, watching the escaped pest.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class CatHuntEvents
{
    private static final int SCAN_INTERVAL = 20;
    private static final ResourceLocation CAT_HUNT_DAMAGE_ID =
        ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "cat_hunt_damage");
    private static final Map<UUID, BoundaryWait> BOUNDARY_WAITS = new HashMap<>();

    private CatHuntEvents()
    {
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event)
    {
        final MinecraftServer server = event.getServer();
        if (server.getTickCount() % SCAN_INTERVAL != 0)
        {
            return;
        }

        final int now = server.getTickCount();
        BOUNDARY_WAITS.entrySet().removeIf(entry -> entry.getValue().until() <= now);

        for (ServerLevel level : server.getAllLevels())
        {
            for (Entity entity : level.getAllEntities())
            {
                if (entity instanceof TFCCat cat && cat.isAlive())
                {
                    tickCat(level, cat, now);
                }
            }
        }
    }

    private static void tickCat(ServerLevel level, TFCCat cat, int now)
    {
        if (!Config.CAT_HUNT_ENABLED.get())
        {
            setHuntingBonus(cat, false);
            return;
        }
        if (cat.isBaby() || cat.isSitting())
        {
            BOUNDARY_WAITS.remove(cat.getUUID());
            setHuntingBonus(cat, false);
            return;
        }
        if (Config.CAT_HUNT_ONLY_TAMED.get() && cat.getOwnerUUID() == null)
        {
            setHuntingBonus(cat, false);
            return;
        }

        final Brain<?> brain = cat.getBrain();
        GlobalPos home = brain.getMemory(MemoryModuleType.HOME)
            .filter(pos -> pos.dimension().equals(level.dimension()))
            .orElse(null);
        if (home == null)
        {
            home = GlobalPos.of(level.dimension(), cat.blockPosition());
            brain.setMemory(MemoryModuleType.HOME, home);
        }

        final BlockPos center = home.pos();
        final double radius = Config.CAT_HUNT_RADIUS.get();
        final double radiusSq = radius * radius;

        // A cat following its owner far away should not run back to its old
        // territory. It still hunts when it is near its home.
        if (distanceSq(cat, center) > (radius + 8) * (radius + 8))
        {
            setHuntingBonus(cat, false);
            return;
        }

        final BoundaryWait wait = BOUNDARY_WAITS.get(cat.getUUID());
        if (wait != null)
        {
            if (now < wait.until())
            {
                brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(wait.boundary(), 1.0f, 1));
                if (wait.lookAt() != null && wait.lookAt().isAlive())
                {
                    brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(wait.lookAt(), false));
                }
                setHuntingBonus(cat, false);
                return;
            }
            BOUNDARY_WAITS.remove(cat.getUUID());
        }

        final LivingEntity current = brain.getMemory(MemoryModuleType.ATTACK_TARGET).orElse(null);
        if (current != null && current.isAlive())
        {
            // Do not interrupt a fight against a non-pest enemy.
            if (!(current instanceof Pest))
            {
                setHuntingBonus(cat, false);
                return;
            }
            if (distanceSq(current, center) > radiusSq)
            {
                setHuntingBonus(cat, false);
                stopAtBoundary(cat, brain, center, radius, current, now);
                return;
            }
            if (cat.isSleeping())
            {
                cat.setSleeping(false);
            }
            brain.setActiveActivityIfPossible(Activity.FIGHT);
            setHuntingBonus(cat, true);
            return;
        }

        setHuntingBonus(cat, false);

        final Pest target = level.getEntitiesOfClass(Pest.class, new AABB(center).inflate(radius),
                pest -> pest.isAlive()
                    && distanceSq(pest, center) <= radiusSq
                    && cat.canAttack(pest)
                    && cat.hasLineOfSight(pest))
            .stream()
            .min(Comparator.comparingDouble(pest -> cat.distanceToSqr(pest)))
            .orElse(null);

        if (target != null)
        {
            if (cat.isSleeping())
            {
                cat.setSleeping(false);
            }
            brain.setMemory(MemoryModuleType.ATTACK_TARGET, target);
            brain.setActiveActivityIfPossible(Activity.FIGHT);
            setHuntingBonus(cat, true);
        }
    }

    /**
     * The hunting damage bonus is transient and only present while the cat has
     * a live pest target. It is removed when the cat sits, sleeps outside the
     * territory, loses the pest at the boundary, or fights something else.
     */
    private static void setHuntingBonus(TFCCat cat, boolean hunting)
    {
        final AttributeInstance attack = cat.getAttribute(Attributes.ATTACK_DAMAGE);
        if (attack == null)
        {
            return;
        }
        final double bonus = Config.CAT_HUNT_DAMAGE_BONUS.get();
        if (!hunting || bonus <= 0.0)
        {
            if (attack.hasModifier(CAT_HUNT_DAMAGE_ID))
            {
                attack.removeModifier(CAT_HUNT_DAMAGE_ID);
            }
            return;
        }
        final AttributeModifier existing = attack.getModifier(CAT_HUNT_DAMAGE_ID);
        if (existing == null || existing.amount() != bonus)
        {
            attack.addOrUpdateTransientModifier(new AttributeModifier(
                CAT_HUNT_DAMAGE_ID, bonus, AttributeModifier.Operation.ADD_VALUE));
        }
    }

    private static void stopAtBoundary(TFCCat cat, Brain<?> brain, BlockPos center, double radius,
        LivingEntity target, int now)
    {
        final Vec3 centerVec = Vec3.atCenterOf(center);
        Vec3 direction = target.position().subtract(centerVec);
        if (direction.lengthSqr() < 1.0E-4)
        {
            direction = new Vec3(1.0, 0.0, 0.0);
        }
        final Vec3 boundary = centerVec.add(direction.normalize().scale(Math.max(0.5, radius - 0.75)));

        brain.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        // TFC restores RELAX/FOLLOW/HUNT on the next tick; this avoids leaving
        // the cat stuck in the FIGHT activity after a manual memory clear.
        cat.refreshCommandOnNextTick();
        brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(boundary, 1.0f, 1));
        brain.setMemory(MemoryModuleType.LOOK_TARGET, new EntityTracker(target, false));

        final int waitTicks = Config.CAT_BOUNDARY_WAIT_TICKS.get();
        if (waitTicks > 0)
        {
            BOUNDARY_WAITS.put(cat.getUUID(), new BoundaryWait(now + waitTicks, boundary, target));
        }
    }

    private static double distanceSq(Entity entity, BlockPos pos)
    {
        return entity.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private record BoundaryWait(int until, Vec3 boundary, @Nullable LivingEntity lookAt)
    {
    }
}
