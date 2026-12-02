package com.vaporeora.vaporeoramod.content.breath;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Bottom-of-shaft ventilation vent. It only works while its own column is
 * open to the sky; a blocked shaft turns it off within a second.
 */
public class AirVentBlockEntity extends BlockEntity
{
    private static final int CHECK_INTERVAL = 20;

    private boolean cowled;

    public AirVentBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.AIR_VENT.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        if (level.getGameTime() % CHECK_INTERVAL != 0)
        {
            return;
        }

        final ColumnInfo column = scanColumn();
        cowled = column.cowl;
        final boolean active = column.open;
        updateActiveState(active);

        if (!active)
        {
            return;
        }

        final double radius = supplyRadius();
        if (radius <= 0.0)
        {
            return;
        }
        final int refresh = Math.max(20, Config.OXYGEN_VENT_REFRESH_TICKS.get());
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel)
        {
            AirSupplyRegistry.register(serverLevel, worldPosition, radius, refresh);
        }
        final AABB area = new AABB(worldPosition).inflate(radius);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area))
        {
            if (!player.isSpectator())
            {
                BreathManager.markFreshAir(player, refresh);
            }
        }
    }

    private ColumnInfo scanColumn()
    {
        if (level == null)
        {
            return new ColumnInfo(false, false);
        }

        final int startY = worldPosition.getY() + 1;
        if (startY >= level.getMaxBuildHeight())
        {
            return new ColumnInfo(false, false);
        }
        if (level.canSeeSky(worldPosition.above()))
        {
            // Fast path: a normal open shaft with no cowl above.
            return new ColumnInfo(true, false);
        }

        final int maxY = Math.min(level.getMaxBuildHeight(),
            startY + Math.max(32, Config.OXYGEN_VENT_COLUMN_SCAN.get()));
        boolean cowl = false;
        for (int y = startY; y < maxY; y++)
        {
            final BlockState state = level.getBlockState(
                new BlockPos(worldPosition.getX(), y, worldPosition.getZ()));
            if (state.isAir())
            {
                continue;
            }
            if (state.is(ModBlocks.WIND_COWL.get()))
            {
                // A wind cowl is a hood with an open center; it does not
                // interrupt the airflow and instead boosts the vent.
                cowl = true;
                continue;
            }
            return new ColumnInfo(false, cowl);
        }
        return new ColumnInfo(true, cowl);
    }

    private double supplyRadius()
    {
        final double base = Math.max(0.0, Config.OXYGEN_VENT_RADIUS.get());
        return base + (cowled ? Math.max(0, Config.OXYGEN_WIND_COWL_RADIUS_BONUS.get()) : 0);
    }

    private void updateActiveState(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(AirVentBlock.ACTIVE) && state.getValue(AirVentBlock.ACTIVE) != active)
        {
            level.setBlock(worldPosition, state.setValue(AirVentBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    public boolean isActive()
    {
        final BlockState state = getBlockState();
        return state.hasProperty(AirVentBlock.ACTIVE) && state.getValue(AirVentBlock.ACTIVE);
    }

    public Component getStatus()
    {
        if (!isActive())
        {
            return Component.translatable("message.vaporeora.air_vent.blocked");
        }
        final MutableComponent status = Component.translatable("message.vaporeora.air_vent.active",
            (int) Math.round(supplyRadius()));
        if (cowled)
        {
            status.append(Component.translatable("message.vaporeora.air_vent.cowl",
                Math.max(0, Config.OXYGEN_WIND_COWL_RADIUS_BONUS.get())));
        }
        return status;
    }

    private record ColumnInfo(boolean open, boolean cowl)
    {
    }
}
