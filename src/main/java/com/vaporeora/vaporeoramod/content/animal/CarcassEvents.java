package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.content.trade.TradeQualityHelper;
import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Collects a tagged animal's death drops in a placed or carryable carcass.
 *
 * <p>The event runs at {@link EventPriority#LOWEST} so TFC's loot table,
 * Firmalife's rennet modifier, and this mod's own animal-byproduct modifier
 * have already produced their final list. We copy that list instead of
 * maintaining a separate capture table, which keeps every mod's drops intact.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID)
public final class CarcassEvents
{
    private static final String CONVERTED_TO_CARCASS = "vaporeora:skip_carcass_death_animation";

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event)
    {
        final LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || !leavesCarcass(entity.getType()))
        {
            return;
        }

        final List<ItemStack> captured = new ArrayList<>();
        for (ItemEntity drop : event.getDrops())
        {
            final ItemStack stack = drop.getItem();
            if (!stack.isEmpty())
            {
                captured.add(stack.copy());
            }
        }

        if (captured.isEmpty())
        {
            return;
        }

        final ItemStack carcass = packDrops(entity, captured);
        if (carcass.isEmpty())
        {
            return;
        }
        if (tryPlaceCarcass(level, entity, carcass))
        {
            event.getDrops().clear();
            entity.getPersistentData().putBoolean(CONVERTED_TO_CARCASS, true);
            return;
        }

        final ItemEntity carcassEntity = new ItemEntity(entity.level(),
            entity.getX(), entity.getY() + 0.05, entity.getZ(), carcass);
        carcassEntity.setDefaultPickUpDelay();
        event.getDrops().clear();
        event.getDrops().add(carcassEntity);
        entity.getPersistentData().putBoolean(CONVERTED_TO_CARCASS, true);
    }

    public static ItemStack packDrops(LivingEntity entity, List<ItemStack> drops)
    {
        if (!leavesCarcass(entity.getType()) || drops.stream().allMatch(ItemStack::isEmpty))
        {
            return ItemStack.EMPTY;
        }
        final boolean lootOnly = CarcassItem.isLootOnly(entity.getType());
        final ItemStack carcass = CarcassItem.createFromDrops(
            drops, lootOnly ? 0 : BloodAmounts.of(entity), !lootOnly, TradeQualityHelper.evaluate(entity));
        if (!carcass.isEmpty())
        {
            CarcassItem.setSpecies(carcass, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        }
        return carcass;
    }

    private static boolean leavesCarcass(EntityType<?> type)
    {
        return type.is(ModTags.Entities.CARCASS_ANIMALS) || type.is(ModTags.Entities.LOOT_ONLY_CARCASS_ANIMALS);
    }

    public static void finishDeath(LivingEntity entity)
    {
        if (!entity.level().isClientSide && convertedToCarcass(entity))
        {
            entity.discard();
        }
    }

    public static boolean convertedToCarcass(LivingEntity entity)
    {
        return entity.getPersistentData().getBoolean(CONVERTED_TO_CARCASS);
    }

    public static void showFatalDamage(ServerLevel level, LivingEntity entity, float damage)
    {
        final BlockPos pos = entity.blockPosition();
        double x = entity.getX();
        double y = entity.getY(0.5);
        double z = entity.getZ();
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass)
        {
            final Direction facing = carcass.getBlockState().getValue(CarcassBlock.FACING);
            final double top = pos.getY() + CarcassGeometry.footprint(carcass.getSpecies(), facing).maxY;
            x = pos.getX() + 0.5;
            y = Math.max(y, top + 0.2);
            z = pos.getZ() + 0.5;
        }
        final int count = Mth.clamp((int) (damage * 0.5f), 1, 16);
        level.sendParticles(ParticleTypes.DAMAGE_INDICATOR, x, y, z, count, 0.1, 0, 0.1, 0.2);
    }

    private static boolean tryPlaceCarcass(ServerLevel level, LivingEntity animal, ItemStack stack)
    {
        final BlockPos pos = animal.blockPosition();
        final BlockPos floor = pos.below();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS)
            || !animal.onGround() || animal.isInWaterOrBubble() || level.isOutsideBuildHeight(pos)
            || !level.getWorldBorder().isWithinBounds(pos) || !level.getBlockState(pos).isAir()
            || !level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP))
        {
            return false;
        }

        final var state = ModBlocks.CARCASS.get().defaultBlockState()
            .setValue(CarcassBlock.FACING, animal.getDirection())
            .setValue(CarcassBlock.ROTTEN, CarcassItem.isRotten(stack));
        if (!CarcassBlock.placeWithFootprint(level, pos, state, CarcassItem.getSpecies(stack)))
        {
            return false;
        }
        if (level.getBlockEntity(pos) instanceof CarcassBlockEntity carcass)
        {
            carcass.initializeFrom(stack);
            return true;
        }
        if (level.getBlockState(pos).is(ModBlocks.CARCASS.get()))
        {
            level.removeBlock(pos, false);
        }
        return false;
    }

    private CarcassEvents() {}
}
