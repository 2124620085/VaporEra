package com.vaporeora.vaporeoramod.content.animal.environment;

import java.util.ArrayList;
import java.util.List;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ColdTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

final class AnimalClimateEquipment
{
    private static final int RADIUS = 2;
    private static final float MAX_CHANGE = 40;
    static final Limits NONE = new Limits(Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY);

    record Device(BlockPos pos, float target, boolean cooling) {}

    record Limits(float coolingTarget, float heatingTarget)
    {
        float adjustment(float temperature)
        {
            final float cooling = Math.clamp(temperature - coolingTarget, 0, MAX_CHANGE);
            final float heating = Math.clamp(heatingTarget - temperature, 0, MAX_CHANGE);
            return heating > cooling ? heating : -cooling;
        }
    }

    private AnimalClimateEquipment() {}

    static List<Device> nearby(ServerLevel level, BlockPos origin, int horizontal, int vertical)
    {
        final int radius = horizontal + RADIUS;
        final List<Device> devices = new ArrayList<>();
        for (int x = (origin.getX() - radius) >> 4; x <= (origin.getX() + radius) >> 4; x++)
        {
            for (int z = (origin.getZ() - radius) >> 4; z <= (origin.getZ() + radius) >> 4; z++)
            {
                final var chunk = level.getChunkSource().getChunkNow(x, z);
                if (chunk == null) continue;
                for (BlockEntity entity : chunk.getBlockEntities().values())
                {
                    final BlockPos pos = entity.getBlockPos();
                    if (Math.abs(pos.getX() - origin.getX()) > radius || Math.abs(pos.getZ() - origin.getZ()) > radius
                        || pos.getY() < origin.getY() - vertical - 1 || pos.getY() > origin.getY() + vertical) continue;
                    if (entity instanceof ColdTankBlockEntity tank && tank.suppliesAnimalCooling(level))
                        devices.add(new Device(pos, tank.getAnimalTargetTemperature(), true));
                    else if (entity instanceof FireboxBlockEntity firebox && firebox.suppliesAnimalHeating(level))
                        devices.add(new Device(pos, firebox.getAnimalTargetTemperature(), false));
                }
            }
        }
        return devices;
    }

    static Limits at(ServerLevel level, BlockPos feet, List<Device> devices)
    {
        if (devices.isEmpty()) return NONE;
        float cooling = NONE.coolingTarget();
        float heating = NONE.heatingTarget();
        for (Device device : devices)
        {
            final BlockPos pos = device.pos();
            final int dy = feet.getY() - pos.getY();
            if (dy < 0 || dy > 1 || Math.abs(feet.getX() - pos.getX()) > RADIUS || Math.abs(feet.getZ() - pos.getZ()) > RADIUS)
                continue;
            final Vec3 outlet = Vec3.atBottomCenterOf(pos).add(0, 0.99, 0);
            final var hit = level.clip(new ClipContext(Vec3.atCenterOf(feet), outlet,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS && !hit.getBlockPos().equals(pos)) continue;
            if (device.cooling()) cooling = Math.min(cooling, device.target());
            else heating = Math.max(heating, device.target());
        }
        return new Limits(cooling, heating);
    }
}
