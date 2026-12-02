package com.vaporeora.vaporeoramod.content.breath;

import java.util.UUID;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import net.dries007.tfc.client.TFCSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A hand-cranked fan for temporary camps. With no cylinder it supplies fresh
 * air for a short duration. A high-pressure cylinder can be inserted; cranking
 * then fills it at the cost of hunger, and the same block can be broken to get
 * the cylinder back.
 */
public class HandFanBlockEntity extends BlockEntity
{
    private static final int CHECK_INTERVAL = 20;

    private long activeUntil;
    private long cooldownUntil;

    private ItemStack cylinder = ItemStack.EMPTY;
    private int pumpTicks;
    private int pumpTotalTicks;
    private int pumpAirPerTick;
    private float pumpExhaustionPerTick;
    private UUID pumpPlayer;

    public HandFanBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.HAND_FAN.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }

        tickPump();

        if (level.getGameTime() % CHECK_INTERVAL != 0)
        {
            return;
        }

        updateCylinderState();
        final boolean active = isActive();
        updateActiveState(active);
        if (!active)
        {
            return;
        }

        final double radius = Math.max(0.0, Config.OXYGEN_HAND_FAN_RADIUS.get());
        if (radius <= 0.0)
        {
            return;
        }
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel)
        {
            AirSupplyRegistry.register(serverLevel, worldPosition, radius, Config.OXYGEN_VENT_REFRESH_TICKS.get());
        }
        final AABB area = new AABB(worldPosition).inflate(radius);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, area))
        {
            if (!player.isSpectator())
            {
                BreathManager.markFreshAir(player, Config.OXYGEN_VENT_REFRESH_TICKS.get());
            }
        }
    }

    public ItemStack getCylinder()
    {
        return cylinder;
    }

    public boolean hasCylinder()
    {
        return !cylinder.isEmpty();
    }

    public boolean insertCylinder(ItemStack stack)
    {
        if (!cylinder.isEmpty() || !(stack.getItem() instanceof GasCylinderItem))
        {
            return false;
        }
        cylinder = stack.copyWithCount(1);
        stack.shrink(1);
        updateCylinderState();
        setChanged();
        return true;
    }

    public ItemStack removeCylinder()
    {
        final ItemStack removed = cylinder;
        cylinder = ItemStack.EMPTY;
        stopPump();
        updateCylinderState();
        setChanged();
        return removed;
    }

    /**
     * Starts or reports the cylinder pump. Returns the message shown on the
     * action bar.
     */
    public Component startPump(ServerPlayer player)
    {
        if (level == null)
        {
            return Component.empty();
        }
        if (pumpTicks > 0)
        {
            final int percent = pumpTotalTicks <= 0 ? 0
                : Math.round(100.0F * (pumpTotalTicks - pumpTicks) / pumpTotalTicks);
            return Component.translatable("message.vaporeora.hand_fan.pumping", percent);
        }
        if (!(cylinder.getItem() instanceof GasCylinderItem))
        {
            return Component.translatable("message.vaporeora.hand_fan.no_cylinder");
        }

        final int air = GasCylinderItem.getAir(cylinder);
        if (air >= GasCylinderItem.MAX_AIR)
        {
            return Component.translatable("message.vaporeora.hand_fan.cylinder_full");
        }
        if (Config.OXYGEN_HAND_FAN_PUMP_REQUIRES_AIR.get() && !BreathManager.isNormalAir(player))
        {
            return Component.translatable("message.vaporeora.hand_fan.pump_no_air");
        }

        final float hunger = Config.OXYGEN_HAND_FAN_PUMP_HUNGER.get().floatValue();
        if (hunger > 0.0F && player.getFoodData().getFoodLevel() <= 0)
        {
            return Component.translatable("message.vaporeora.hand_fan.pump_too_hungry");
        }

        final double seconds = Math.max(1.0, Config.OXYGEN_HAND_FAN_PUMP_SECONDS.get());
        final double fullTicks = seconds * 20.0;
        pumpAirPerTick = Math.max(1, (int) Math.round(GasCylinderItem.MAX_AIR / fullTicks));
        final int missing = GasCylinderItem.MAX_AIR - air;
        pumpTotalTicks = Math.max(1, (int) Math.ceil(missing / (double) pumpAirPerTick));
        pumpTicks = pumpTotalTicks;
        pumpPlayer = player.getUUID();
        // The cost is proportional to the missing air because a partial fill
        // takes fewer ticks at the same exhaustion per tick.
        pumpExhaustionPerTick = (float) (hunger * 4.0 / fullTicks);
        setChanged();
        level.playSound(null, worldPosition, TFCSounds.BELLOWS_BLOW.get(), SoundSource.BLOCKS, 0.8F, 0.85F);
        return Component.translatable("message.vaporeora.hand_fan.pump_started",
            Math.max(1, Math.round(pumpTotalTicks / 20.0F)));
    }

    private void tickPump()
    {
        if (pumpTicks <= 0)
        {
            return;
        }
        if (level == null || level.isClientSide || pumpPlayer == null
            || !(cylinder.getItem() instanceof GasCylinderItem))
        {
            stopPump();
            return;
        }

        final ServerPlayer player = level.getServer() == null ? null
            : level.getServer().getPlayerList().getPlayer(pumpPlayer);
        final double range = Math.max(1.0, Config.OXYGEN_HAND_FAN_PUMP_RANGE.get());
        if (player == null || player.isDeadOrDying()
            || player.distanceToSqr(Vec3.atCenterOf(worldPosition)) > range * range)
        {
            stopPump();
            return;
        }
        if (Config.OXYGEN_HAND_FAN_PUMP_REQUIRES_AIR.get() && !BreathManager.isNormalAir(player))
        {
            stopPump();
            return;
        }

        final int air = GasCylinderItem.getAir(cylinder);
        if (air >= GasCylinderItem.MAX_AIR)
        {
            finishPump(player);
            return;
        }
        final int add = Math.min(GasCylinderItem.MAX_AIR - air, Math.max(1, pumpAirPerTick));
        GasCylinderItem.setAir(cylinder, air + add);
        if (pumpExhaustionPerTick > 0.0F)
        {
            player.getFoodData().addExhaustion(pumpExhaustionPerTick);
        }
        pumpTicks--;
        setChanged();
        if (pumpTicks <= 0)
        {
            finishPump(player);
        }
    }

    private void finishPump(ServerPlayer player)
    {
        if (!(cylinder.getItem() instanceof GasCylinderItem))
        {
            stopPump();
            return;
        }
        GasCylinderItem.setAir(cylinder, GasCylinderItem.MAX_AIR);
        pumpTicks = 0;
        pumpTotalTicks = 0;
        pumpAirPerTick = 0;
        pumpPlayer = null;
        pumpExhaustionPerTick = 0.0F;
        setChanged();
        if (level != null)
        {
            level.playSound(null, worldPosition, TFCSounds.BELLOWS_BLOW.get(), SoundSource.BLOCKS, 0.8F, 1.1F);
        }
    }

    private void stopPump()
    {
        pumpTicks = 0;
        pumpTotalTicks = 0;
        pumpAirPerTick = 0;
        pumpPlayer = null;
        pumpExhaustionPerTick = 0.0F;
        setChanged();
    }

    public Component activateOrStatus(ServerPlayer player)
    {
        if (level == null)
        {
            return Component.empty();
        }

        final long now = level.getGameTime();
        if (now < activeUntil)
        {
            return Component.translatable("message.vaporeora.hand_fan.active", secondsLeft(activeUntil - now));
        }
        if (now < cooldownUntil)
        {
            return Component.translatable("message.vaporeora.hand_fan.cooldown", secondsLeft(cooldownUntil - now));
        }

        final int durationTicks = Math.max(20, Config.OXYGEN_HAND_FAN_DURATION_SECONDS.get() * 20);
        final int cooldownTicks = Math.max(0, Config.OXYGEN_HAND_FAN_COOLDOWN_SECONDS.get() * 20);
        activeUntil = now + durationTicks;
        cooldownUntil = activeUntil + cooldownTicks;
        setChanged();
        updateActiveState(true);
        level.playSound(null, worldPosition, TFCSounds.BELLOWS_BLOW.get(), SoundSource.BLOCKS,
            0.8F, 0.9F + level.random.nextFloat() * 0.2F);
        return Component.translatable("message.vaporeora.hand_fan.started", durationTicks / 20);
    }

    public boolean isActive()
    {
        return level != null && level.getGameTime() < activeUntil;
    }

    private static int secondsLeft(long ticks)
    {
        return Math.max(0, (int) Math.ceil(ticks / 20.0));
    }

    private void updateActiveState(boolean active)
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(HandFanBlock.ACTIVE) && state.getValue(HandFanBlock.ACTIVE) != active)
        {
            level.setBlock(worldPosition, state.setValue(HandFanBlock.ACTIVE, active), Block.UPDATE_ALL);
        }
    }

    private void updateCylinderState()
    {
        if (level == null)
        {
            return;
        }
        final BlockState state = getBlockState();
        if (state.hasProperty(HandFanBlock.HAS_CYLINDER)
            && state.getValue(HandFanBlock.HAS_CYLINDER) != hasCylinder())
        {
            level.setBlock(worldPosition, state.setValue(HandFanBlock.HAS_CYLINDER, hasCylinder()), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putLong("ActiveUntil", activeUntil);
        tag.putLong("CooldownUntil", cooldownUntil);
        tag.put("Cylinder", cylinder.saveOptional(registries));
        tag.putInt("PumpTicks", pumpTicks);
        tag.putInt("PumpTotalTicks", pumpTotalTicks);
        tag.putInt("PumpAirPerTick", pumpAirPerTick);
        tag.putFloat("PumpExhaustionPerTick", pumpExhaustionPerTick);
        if (pumpPlayer != null)
        {
            tag.putUUID("PumpPlayer", pumpPlayer);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, net.minecraft.core.HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        activeUntil = tag.getLong("ActiveUntil");
        cooldownUntil = tag.getLong("CooldownUntil");
        cylinder = ItemStack.parseOptional(registries, tag.getCompound("Cylinder"));
        pumpTicks = tag.getInt("PumpTicks");
        pumpTotalTicks = tag.getInt("PumpTotalTicks");
        pumpAirPerTick = tag.getInt("PumpAirPerTick");
        pumpExhaustionPerTick = tag.getFloat("PumpExhaustionPerTick");
        pumpPlayer = tag.hasUUID("PumpPlayer") ? tag.getUUID("PumpPlayer") : null;
    }
}
