package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarPreservation;
import net.dries007.tfc.common.entities.TFCEntities;
import net.dries007.tfc.common.entities.ai.prey.PestAi;
import net.dries007.tfc.common.entities.prey.Pest;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.util.LandRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import java.util.List;

/**
 * Rats (TFC pests) are attracted by stale and rotten carcasses.
 *
 * <p>They are summoned in occasional chains, walk toward the carcass using
 * TFC's smelly-position memory, and eat one food item when they reach it. A
 * nearby cat still uses TFC's own pest hunting: the carcass itself never
 * damages pests.</p>
 */
public final class CarcassRats
{
    private static final double SEARCH_RADIUS = 32.0;

    public static void trySummon(CarcassBlockEntity carcass, ServerLevel level)
    {
        if (!Config.CARCASS_RAT_ATTRACTION_ENABLED.get())
        {
            return;
        }

        final BlockPos pos = carcass.getBlockPos();
        final int maxNearby = Config.CARCASS_RAT_MAX_NEARBY.get();
        int nearby = level.getEntitiesOfClass(Pest.class, new AABB(pos).inflate(SEARCH_RADIUS)).size();
        if (nearby >= maxNearby)
        {
            return;
        }

        float chance = Config.CARCASS_RAT_SUMMON_CHANCE.get().floatValue();
        if (carcass.getStage() == CarcassFreshness.Stage.ROTTEN)
        {
            chance = Math.min(1f, chance * 1.5f);
        }
        if (level.random.nextFloat() >= chance)
        {
            return;
        }

        final int chainMax = Math.max(1, Config.CARCASS_RAT_CHAIN_MAX.get());
        int spawned = 0;
        do
        {
            if (!spawnPest(level, pos))
            {
                break;
            }
            spawned++;
            nearby++;
        }
        while (spawned < chainMax
            && nearby < maxNearby
            && level.random.nextFloat() < Config.CARCASS_RAT_CHAIN_CHANCE.get());
    }

    public static void trySteal(CarcassBlockEntity carcass, ServerLevel level)
    {
        if (!Config.CARCASS_RAT_ATTRACTION_ENABLED.get())
        {
            return;
        }

        final BlockPos pos = carcass.getBlockPos();
        final double radius = Config.CARCASS_RAT_STEAL_RADIUS.get();
        final List<Pest> pests = level.getEntitiesOfClass(Pest.class, new AABB(pos).inflate(radius));
        final double centerX = pos.getX() + 0.5;
        final double centerY = pos.getY() + 0.5;
        final double centerZ = pos.getZ() + 0.5;

        Pest thief = null;
        for (Pest pest : pests)
        {
            if (!pest.isAlive() || !pest.getMainHandItem().isEmpty())
            {
                continue;
            }
            if (pest.distanceToSqr(centerX, centerY, centerZ) <= radius * radius)
            {
                thief = pest;
                break;
            }
        }
        if (thief == null)
        {
            return;
        }

        float chance = Config.CARCASS_RAT_STEAL_CHANCE.get().floatValue();
        if (carcass.getStage() == CarcassFreshness.Stage.ROTTEN)
        {
            chance = Math.min(1f, chance * 1.5f);
        }
        if (level.random.nextFloat() >= chance)
        {
            return;
        }

        final ItemStack stolen = carcass.stealOneFood();
        if (stolen.isEmpty())
        {
            return;
        }
        CarcassFreshness.stripAgingTrait(stolen);
        IceCellarPreservation.sanitizeTakenStack(stolen);

        thief.setItemSlot(EquipmentSlot.MAINHAND, stolen);
        level.playSound(null, pos, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL,
            0.6f, 1.0f + level.random.nextFloat() * 0.2f);

        if (carcass.isEmpty())
        {
            level.removeBlock(pos, false);
        }
    }

    private static boolean spawnPest(ServerLevel level, BlockPos pos)
    {
        // Cold climates may have their own pest tag; fall back to rats so a
        // stale carcass always produces something.
        final var type = Helpers.choosePest(level, pos).orElse(TFCEntities.RAT.get());
        final Entity entity = type.create(level);
        if (!(entity instanceof PathfinderMob mob))
        {
            return false;
        }

        // LandRandomPos searches around the mob, so place it at the carcass
        // first. Without this it would search around the world origin.
        mob.moveTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
            level.random.nextFloat() * 360f, 0f);
        Vec3 target = LandRandomPos.getPos(mob, 12, 5);
        if (target == null)
        {
            target = findFallbackSpot(level, pos);
        }
        if (target == null)
        {
            return false;
        }

        mob.moveTo(target.x, target.y, target.z, level.random.nextFloat() * 360f, 0f);
        EventHooks.finalizeMobSpawn(mob, level,
            level.getCurrentDifficultyAt(BlockPos.containing(target)), MobSpawnType.EVENT, null);
        level.addFreshEntity(mob);

        if (mob instanceof Pest pest)
        {
            PestAi.setSmelledPos(pest, pos);
        }
        return true;
    }

    /**
     * Pick a nearby air pocket with solid ground below. This keeps summoning
     * working on artificial floors, boats, and other places where TFC's generic
     * position search refuses a spot.
     */
    private static Vec3 findFallbackSpot(ServerLevel level, BlockPos pos)
    {
        for (int attempt = 0; attempt < 16; attempt++)
        {
            final int dx = level.random.nextInt(9) - 4;
            final int dz = level.random.nextInt(9) - 4;
            if (dx == 0 && dz == 0)
            {
                continue;
            }

            final BlockPos column = pos.offset(dx, 0, dz);
            for (int dy = -2; dy <= 2; dy++)
            {
                final BlockPos feet = column.offset(0, dy, 0);
                if (level.getBlockState(feet).isAir()
                    && level.getBlockState(feet.above()).isAir()
                    && level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP))
                {
                    return new Vec3(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5);
                }
            }
        }
        return null;
    }

    private CarcassRats()
    {
    }
}
