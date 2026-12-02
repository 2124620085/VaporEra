package com.vaporeora.vaporeoramod.content.agriculture.pest;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModMobEffects;
import net.dries007.tfc.common.entities.ai.prey.PestAi;
import net.dries007.tfc.common.entities.prey.Pest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Passive pest control. With bait loaded, it pulls pests in a radius toward
 * the station by overwriting their "smelly food" memory. A pest that reaches
 * the station eats one bait and receives {@link RatPoisonEffect}, which kills
 * it a few seconds later.
 */
public class RatBaitStationBlockEntity extends BlockEntity
{
    private int bait;
    private int scanTimer;

    public RatBaitStationBlockEntity(BlockPos pos, BlockState state)
    {
        super(ModBlockEntities.RAT_BAIT_STATION.get(), pos, state);
    }

    public void serverTick()
    {
        if (level == null || level.isClientSide || !Config.RAT_BAIT_STATION_ENABLED.get())
        {
            return;
        }
        if (++scanTimer < Config.RAT_BAIT_STATION_SCAN_INTERVAL.get())
        {
            return;
        }
        scanTimer = 0;
        if (bait <= 0)
        {
            return;
        }

        final double radius = Config.RAT_BAIT_STATION_RADIUS.get();
        final double eatRadius = Config.RAT_BAIT_STATION_EAT_RADIUS.get();
        final double eatRadiusSq = eatRadius * eatRadius;
        final double x = worldPosition.getX() + 0.5;
        final double y = worldPosition.getY() + 0.5;
        final double z = worldPosition.getZ() + 0.5;

        for (Pest pest : level.getEntitiesOfClass(Pest.class, new AABB(worldPosition).inflate(radius)))
        {
            if (!pest.isAlive() || pest.hasEffect(ModMobEffects.RAT_POISON))
            {
                continue;
            }
            if (bait <= 0)
            {
                break;
            }

            if (pest.distanceToSqr(x, y, z) <= eatRadiusSq)
            {
                feed(pest);
            }
            else
            {
                // Force the pest to treat the station as the food source,
                // overriding a chest/tower target it may already have.
                PestAi.setSmelledPos(pest, worldPosition);
                pest.getBrain().eraseMemory(MemoryModuleType.AVOID_TARGET);
            }
        }
    }

    private void feed(Pest pest)
    {
        bait--;
        pest.addEffect(new MobEffectInstance(ModMobEffects.RAT_POISON,
            Config.RAT_BAIT_STATION_POISON_TICKS.get(), 0, false, true));

        if (level instanceof ServerLevel serverLevel)
        {
            final double x = worldPosition.getX() + 0.5;
            final double y = worldPosition.getY() + 0.75;
            final double z = worldPosition.getZ() + 0.5;
            serverLevel.sendParticles(new ItemParticleOption(ParticleTypes.ITEM,
                    new ItemStack(ModItems.POISON_BAIT.get())),
                x, y, z, 10, 0.2, 0.2, 0.2, 0.02);
            serverLevel.playSound(null, worldPosition, SoundEvents.GENERIC_EAT,
                SoundSource.BLOCKS, 0.7f, 1.1f);
        }
        setChanged();
        updateFilledState();
    }

    public int insertBait(ItemStack stack)
    {
        final int capacity = Config.RAT_BAIT_STATION_CAPACITY.get();
        final int amount = Math.min(stack.getCount(), Math.max(0, capacity - bait));
        if (amount <= 0)
        {
            return 0;
        }
        bait += amount;
        stack.shrink(amount);
        setChanged();
        updateFilledState();
        return amount;
    }

    public int getBait()
    {
        return bait;
    }

    public int getCapacity()
    {
        return Config.RAT_BAIT_STATION_CAPACITY.get();
    }

    public void dropBait()
    {
        if (level != null && !level.isClientSide && bait > 0)
        {
            Block.popResource(level, worldPosition, new ItemStack(ModItems.POISON_BAIT.get(), bait));
            bait = 0;
            setChanged();
        }
    }

    private void updateFilledState()
    {
        if (level == null || level.isClientSide)
        {
            return;
        }
        final BlockState state = getBlockState();
        final boolean filled = bait > 0;
        if (state.hasProperty(RatBaitStationBlock.FILLED) && state.getValue(RatBaitStationBlock.FILLED) != filled)
        {
            level.setBlock(worldPosition, state.setValue(RatBaitStationBlock.FILLED, filled), Block.UPDATE_ALL);
        }
    }

    @Override
    public void onLoad()
    {
        super.onLoad();
        updateFilledState();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.saveAdditional(tag, registries);
        tag.putInt("Bait", bait);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries)
    {
        super.loadAdditional(tag, registries);
        bait = Math.max(0, tag.getInt("Bait"));
    }
}
