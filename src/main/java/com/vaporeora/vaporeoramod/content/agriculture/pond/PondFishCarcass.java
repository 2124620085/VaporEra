package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;

final class PondFishCarcass
{
    static ItemStack freshFish(PondFishSpecies species, int count)
    {
        return FoodCapability.setCreatedNow(new ItemStack(species.meat(), count));
    }

    record Chances(double fat, double maw)
    {
        static Chances forPond(PondFishStock stock, int capacity, PondWaterQuality water)
        {
            final Chances base = switch (stock.species.branch())
            {
                case FATTY -> new Chances(Config.ALGAE_POND_FISH_FATTY_FAT_CHANCE.get(), Config.ALGAE_POND_FISH_FATTY_MAW_CHANCE.get());
                case MAW -> new Chances(Config.ALGAE_POND_FISH_MAW_FAT_CHANCE.get(), Config.ALGAE_POND_FISH_MAW_MAW_CHANCE.get());
                case GENERALIST -> new Chances(Config.ALGAE_POND_FISH_GENERALIST_FAT_CHANCE.get(), Config.ALGAE_POND_FISH_GENERALIST_MAW_CHANCE.get());
            };
            final double density = Math.min(1.0, (double) stock.count / Math.max(1, capacity));
            double factor = stock.species.sizeMultiplier() * (1 - Config.ALGAE_POND_FISH_DENSITY_PENALTY.get() * density);
            if (water.organic > 70 || water.turbidity > 50) factor *= Config.ALGAE_POND_FISH_WATER_PENALTY.get();
            if (water.organic >= 90) factor *= Config.ALGAE_POND_FISH_DISEASE_PENALTY.get();
            return new Chances(base.fat * factor, base.maw * factor);
        }

        Chances withFeeding(boolean hungry)
        {
            final double factor = hungry ? Config.ALGAE_POND_FISH_HUNGER_PENALTY.get() : Config.ALGAE_POND_FISH_FEED_BONUS.get();
            return new Chances(Mth.clamp(fat * factor, 0, 1), Mth.clamp(maw * factor, 0, 1));
        }
    }

    static ItemStack harvest(PondFishSpecies species, Chances chances, RandomSource random)
    {
        final var drops = new ArrayList<ItemStack>(3);
        drops.add(freshFish(species, 1));
        if (random.nextDouble() < chances.fat()) drops.add(new ItemStack(ModItems.FISH_FAT.get()));
        if (random.nextDouble() < chances.maw()) drops.add(new ItemStack(ModItems.FISH_MAW.get()));
        return CarcassItem.createFromDrops(species.entityId(), drops);
    }

    static void give(Player player, ItemStack stack)
    {
        final var inventory = player.getInventory();
        while (!stack.isEmpty())
        {
            final int mergeSlot = inventory.getSlotWithRemainingSpace(stack);
            if (mergeSlot >= 0)
            {
                final ItemStack stored = inventory.getItem(mergeSlot);
                final int moved = Math.min(stack.getCount(), stored.getMaxStackSize() - stored.getCount());
                stored.grow(moved);
                stack.shrink(moved);
            }
            else
            {
                final int freeSlot = inventory.getFreeSlot();
                if (freeSlot < 0) break;
                inventory.setItem(freeSlot, stack.split(stack.getMaxStackSize()));
            }
            inventory.setChanged();
        }
        if (stack.isEmpty()) return;
        final ItemEntity overflow = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(),
            stack, 0, 0, 0);
        overflow.setDefaultPickUpDelay();
        player.level().addFreshEntity(overflow);
    }

    private PondFishCarcass() {}
}
