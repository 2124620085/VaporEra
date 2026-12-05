package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModEntities;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

final class MerchantCaravan
{
    private static final String LEADER = "CaravanLeader";
    private static final String POSITION = "CaravanPosition";
    private static final int[][] PATROL = {{4, 0}, {3, 3}, {0, 4}, {-3, 3}, {-4, 0}, {-3, -3}, {0, -4}, {3, -3}};

    private MerchantCaravan() {}

    static List<UUID> spawn(ServerLevel level, MerchantEntity merchant, BlockPos destination)
    {
        final var members = new ArrayList<UUID>(4);
        final var trail = trailDirection(merchant, Vec3.atBottomCenterOf(destination));
        final var guard = ModEntities.CARAVAN_GUARD.get().create(level);
        if (guard != null) add(level, merchant, members, guard, 0, offset(merchant, -trail.z * 2.5, trail.x * 2.5));
        final int cargoCount = 1 + merchant.getRandom().nextInt(3);
        for (int slot = 1; slot <= cargoCount; slot++)
        {
            final var mule = ModEntities.CARAVAN_MULE.get().create(level);
            if (mule == null) continue;
            mule.ensureAdult();
            mule.setChestItem(new ItemStack(WildCampLayout.oak(Wood.BlockType.CHEST).getBlock()));
            final double distance = 2 + slot * 2;
            add(level, merchant, members, mule, slot, offset(merchant, trail.x * distance, trail.z * distance));
        }
        return members;
    }

    private static void add(ServerLevel level, MerchantEntity merchant, List<UUID> members, Mob member,
                            int slot, BlockPos preferred)
    {
        final var ground = standNear(level, member, preferred);
        final var position = ground != null ? ground : standNear(level, member, merchant.blockPosition());
        if (position == null) return;
        member.getPersistentData().putUUID(LEADER, merchant.getUUID());
        member.getPersistentData().putInt(POSITION, slot);
        final var feet = Vec3.atBottomCenterOf(position);
        member.absMoveTo(feet.x, feet.y, feet.z, merchant.getYRot(), 0);
        if (level.addFreshEntity(member)) members.add(member.getUUID());
    }

    static int updateMember(ServerLevel level, Mob member, int missingTicks)
    {
        final var data = member.getPersistentData();
        if (!data.hasUUID(LEADER))
        {
            member.discard();
            return 0;
        }
        if (!(level.getEntity(data.getUUID(LEADER)) instanceof MerchantEntity merchant) || !merchant.isAlive())
        {
            member.getNavigation().stop();
            if (missingTicks >= 200) member.discard();
            return missingTicks + 10;
        }
        final int slot = data.getInt(POSITION);
        final var destination = merchant.caravanDestination();
        final BlockPos column;
        if (slot == 0 && destination == null)
        {
            final int[] point = PATROL[Math.floorMod(level.getGameTime() / 40, PATROL.length)];
            column = offset(merchant, point[0], point[1]);
        }
        else if (slot == 0)
        {
            final var trail = trailDirection(merchant, Vec3.atBottomCenterOf(destination));
            column = offset(merchant, -trail.z * 2.5, trail.x * 2.5);
        }
        else if (destination != null)
        {
            final var trail = trailDirection(merchant, Vec3.atBottomCenterOf(destination));
            final double distance = 2 + slot * 2;
            column = offset(merchant, trail.x * distance, trail.z * distance);
        }
        else
        {
            column = merchant.blockPosition().offset(slot * 2 - 4, 0, 5);
        }
        var stand = standNear(level, member, column);
        if (stand == null && member.distanceToSqr(merchant) > 64)
            stand = standNear(level, member, merchant.blockPosition());
        if (stand == null) return 0;
        final var target = Vec3.atBottomCenterOf(stand);
        final double distance = member.distanceToSqr(target);
        if (distance < 1)
            member.getNavigation().stop();
        else if (member.distanceToSqr(merchant) > 36 * 36)
        {
            member.getNavigation().stop();
            member.teleportTo(target.x, target.y, target.z);
        }
        else
            member.getNavigation().moveTo(target.x, target.y, target.z, slot == 0 ? 1.05 : 0.9);
        return 0;
    }

    private static Vec3 trailDirection(MerchantEntity merchant, Vec3 destination)
    {
        final Vec3 away = merchant.position().subtract(destination).multiply(1, 0, 1);
        if (away.lengthSqr() > 0.01) return away.normalize();
        return Vec3.directionFromRotation(0, merchant.getYRot()).scale(-1);
    }

    private static BlockPos offset(MerchantEntity merchant, double x, double z)
    {
        return BlockPos.containing(merchant.getX() + x, merchant.getY(), merchant.getZ() + z);
    }

    private static BlockPos standNear(ServerLevel level, Mob member, BlockPos preferred)
    {
        for (final BlockPos pos : BlockPos.withinManhattan(preferred, 3, 0, 3))
        {
            if (!level.isPositionEntityTicking(pos) || !level.hasChunkAt(pos)) continue;
            final var surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, pos);
            if (Math.abs(surface.getY() - preferred.getY()) > 6 || !level.getWorldBorder().isWithinBounds(surface)
                || !level.isInWorldBounds(surface.above()) || !level.getFluidState(surface).isEmpty()
                || !level.getFluidState(surface.below()).isEmpty()
                || !level.getBlockState(surface.below()).isFaceSturdy(level, surface.below(), Direction.UP)) continue;
            final var box = member.getBoundingBox().move(Vec3.atBottomCenterOf(surface).subtract(member.position()));
            if (level.noCollision(member, box)) return surface;
        }
        return null;
    }
}
