package com.vaporeora.vaporeoramod.content.agriculture.pond;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import javax.annotation.Nullable;

final class PondFishStock
{
    static final int PARENTS = 2;
    static final int GENERATIONS = 3;
    static final int FEED_CAPACITY = 64;

    final PondFishSpecies species;
    final boolean fromRoe;
    boolean nursery;
    int count = PARENTS;
    int feed;
    int generation;
    int ticks;
    int eggs;
    int pendingMud;
    boolean hungry;
    int underfedOffspring;
    @Nullable PondFishCarcass.Chances harvestChances;

    PondFishStock(PondFishSpecies species, boolean fromRoe)
    {
        this.species = species;
        this.fromRoe = fromRoe;
        nursery = fromRoe;
    }

    int feedPerGeneration() { return Mth.clamp(1 + count / 2, 2, 4); }
    boolean ready() { return generation >= GENERATIONS; }
    int progress() { return ready() ? 100 : Math.min(100, ticks * 100 / species.generationTicks()); }

    boolean advance(int elapsed, int capacity, RandomSource random)
    {
        if (ready() || count > capacity || pendingMud > 0) return false;
        if (feed < feedPerGeneration())
        {
            if (hungry) return false;
            hungry = true;
            return true;
        }
        ticks += elapsed;
        while (ticks >= species.generationTicks())
        {
            ticks -= species.generationTicks();
            feed -= feedPerGeneration();
            if (nursery)
            {
                nursery = false;
                if (feed < feedPerGeneration()) ticks = 0;
                continue;
            }
            breed(capacity, random);
            if (ready() || feed < feedPerGeneration()) ticks = 0;
            break;
        }
        return true;
    }

    void breed(int capacity, RandomSource random)
    {
        final int offspring = Math.min(capacity - count, 1 + random.nextInt(3));
        count += offspring;
        if (hungry) underfedOffspring += offspring;
        hungry = false;
        eggs += 1 + random.nextInt(2);
        generation++;
        pendingMud++;
    }

    void nextBatch()
    {
        count = PARENTS;
        generation = 0;
        ticks = 0;
        eggs = 0;
        hungry = false;
        underfedOffspring = 0;
        harvestChances = null;
    }

    CompoundTag save()
    {
        final CompoundTag tag = new CompoundTag();
        tag.putString("Species", species.entityId().toString());
        tag.putBoolean("FromRoe", fromRoe);
        tag.putBoolean("Nursery", nursery);
        tag.putInt("Count", count);
        tag.putInt("Feed", feed);
        tag.putInt("Generation", generation);
        tag.putInt("Ticks", ticks);
        tag.putInt("Eggs", eggs);
        tag.putInt("PendingMud", pendingMud);
        tag.putBoolean("Hungry", hungry);
        tag.putInt("UnderfedOffspring", underfedOffspring);
        if (harvestChances != null)
        {
            tag.putDouble("HarvestFat", harvestChances.fat());
            tag.putDouble("HarvestMaw", harvestChances.maw());
        }
        return tag;
    }

    @Nullable
    static PondFishStock load(CompoundTag tag)
    {
        final PondFishSpecies species = PondFishSpecies.fromId(tag.getString("Species"));
        if (species == null) return null;
        final PondFishStock stock = new PondFishStock(species, tag.getBoolean("FromRoe"));
        stock.nursery = stock.fromRoe && tag.getBoolean("Nursery");
        stock.count = Mth.clamp(tag.getInt("Count"), PARENTS, PondScan.MAX_AREA * PondScan.MAX_DEPTH);
        stock.feed = Mth.clamp(tag.getInt("Feed"), 0, FEED_CAPACITY);
        stock.generation = Mth.clamp(tag.getInt("Generation"), 0, GENERATIONS);
        stock.ticks = Mth.clamp(tag.getInt("Ticks"), 0, species.generationTicks());
        stock.eggs = Mth.clamp(tag.getInt("Eggs"), 0, GENERATIONS * 2);
        stock.pendingMud = Mth.clamp(tag.getInt("PendingMud"), 0, 1);
        stock.hungry = tag.getBoolean("Hungry");
        stock.underfedOffspring = Mth.clamp(tag.getInt("UnderfedOffspring"), 0, stock.count - PARENTS);
        if (stock.ready() && tag.contains("HarvestFat") && tag.contains("HarvestMaw"))
        {
            stock.harvestChances = new PondFishCarcass.Chances(tag.getDouble("HarvestFat"), tag.getDouble("HarvestMaw"));
        }
        return stock;
    }
}
