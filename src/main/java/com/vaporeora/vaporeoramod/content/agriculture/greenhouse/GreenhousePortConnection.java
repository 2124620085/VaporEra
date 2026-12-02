package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Finds the greenhouse controller connected through an adjacent greenhouse
 * port. Fireboxes and cold tanks must be OUTSIDE the greenhouse; a device
 * placed inside is deliberately not connected.
 */
public final class GreenhousePortConnection
{
    public static boolean hasPort(Level level, BlockPos devicePos)
    {
        for (Direction direction : Direction.values())
        {
            if (level.getBlockState(devicePos.relative(direction)).is(ModBlocks.GREENHOUSE_PORT.get()))
            {
                return true;
            }
        }
        return false;
    }

    public static boolean isInside(Level level, BlockPos devicePos)
    {
        return !level.isClientSide
            && GreenhouseManager.get(level).areaAtNearby(devicePos) != null;
    }

    @Nullable
    public static GreenhouseControllerBlockEntity findController(Level level, BlockPos devicePos)
    {
        if (level.isClientSide || isInside(level, devicePos))
        {
            return null;
        }
        final GreenhouseManager manager = GreenhouseManager.get(level);
        for (Direction direction : Direction.values())
        {
            final BlockPos portPos = devicePos.relative(direction);
            if (!level.getBlockState(portPos).is(ModBlocks.GREENHOUSE_PORT.get()))
            {
                continue;
            }
            for (Direction portDirection : Direction.values())
            {
                final BlockPos insidePos = portPos.relative(portDirection);
                if (insidePos.equals(devicePos))
                {
                    continue;
                }
                final GreenhouseArea area = manager.areaAtNearby(insidePos);
                if (area != null)
                {
                    final BlockEntity blockEntity = level.getBlockEntity(area.controller());
                    if (blockEntity instanceof GreenhouseControllerBlockEntity controller)
                    {
                        return controller;
                    }
                }
            }
        }
        return null;
    }

    private GreenhousePortConnection()
    {
    }
}
