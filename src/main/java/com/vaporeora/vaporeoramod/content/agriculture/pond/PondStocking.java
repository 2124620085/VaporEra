package com.vaporeora.vaporeoramod.content.agriculture.pond;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

import java.util.EnumMap;

final class PondStocking
{
    private PondStocking() {}

    static PondFishStock collectPair(ServerLevel level, PondScan pond)
    {
        final var firstFish = new EnumMap<PondFishSpecies, LivingEntity>(PondFishSpecies.class);
        final AABB bounds = new AABB(pond.min()).minmax(new AABB(pond.max()));
        for (LivingEntity fish : level.getEntitiesOfClass(LivingEntity.class, bounds))
        {
            if (!fish.isAlive() || !pond.cells().contains(fish.blockPosition())) continue;
            final var id = BuiltInRegistries.ENTITY_TYPE.getKey(fish.getType());
            final var species = PondFishSpecies.fromId(id.toString());
            if (species == null || species.water() != pond.water()
                || PondScan.water(level.getFluidState(fish.blockPosition())) != pond.water()) continue;
            final var first = firstFish.putIfAbsent(species, fish);
            if (first != null)
            {
                first.discard();
                fish.discard();
                return new PondFishStock(species, false);
            }
        }

        final var firstEgg = new EnumMap<PondFishSpecies, BlockPos>(PondFishSpecies.class);
        for (BlockPos cell : pond.cells())
        {
            final var state = level.getBlockState(cell);
            if (!(state.getBlock() instanceof PondRoeBlock)) continue;
            final var species = state.getValue(PondRoeBlock.SPECIES);
            if (species.water() != pond.water() || PondScan.water(state.getFluidState()) != pond.water()) continue;
            final BlockPos first = firstEgg.get(species);
            if (first == null && state.getValue(PondRoeBlock.EGGS) == 1)
            {
                firstEgg.put(species, cell.immutable());
                continue;
            }
            if (first != null)
            {
                level.setBlockAndUpdate(first, PondRoeBlock.remove(level.getBlockState(first), 1));
            }
            level.setBlockAndUpdate(cell.immutable(), PondRoeBlock.remove(state, first == null ? 2 : 1));
            return new PondFishStock(species, true);
        }
        return null;
    }
}
