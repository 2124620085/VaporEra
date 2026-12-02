package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.registry.ModTags;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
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
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onLivingDrops(LivingDropsEvent event)
    {
        final LivingEntity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || !entity.getType().is(ModTags.Entities.CARCASS_ANIMALS))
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
            entity.getPersistentData().putBoolean("vaporeora:skip_carcass_death_animation", true);
            return;
        }

        final ItemEntity carcassEntity = new ItemEntity(entity.level(),
            entity.getX(), entity.getY() + 0.05, entity.getZ(), carcass);
        carcassEntity.setDefaultPickUpDelay();
        event.getDrops().clear();
        event.getDrops().add(carcassEntity);
        entity.getPersistentData().putBoolean("vaporeora:skip_carcass_death_animation", true);
    }

    public static ItemStack packDrops(LivingEntity entity, List<ItemStack> drops)
    {
        if (!entity.getType().is(ModTags.Entities.CARCASS_ANIMALS) || drops.stream().allMatch(ItemStack::isEmpty))
        {
            return ItemStack.EMPTY;
        }
        final ItemStack carcass = CarcassItem.createFromDrops(drops, BloodAmounts.of(entity));
        if (!carcass.isEmpty())
        {
            CarcassItem.setSpecies(carcass, BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()));
        }
        return carcass;
    }

    public static void finishDeath(LivingEntity entity)
    {
        if (!entity.level().isClientSide && entity.getPersistentData().getBoolean("vaporeora:skip_carcass_death_animation"))
        {
            entity.discard();
        }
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
