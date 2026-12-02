package com.vaporeora.vaporeoramod.content.steelmaking;

import java.util.List;
import java.util.Random;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.saveddata.SavedData;

public final class MasterAlloyPlan extends SavedData {
    private static final List<List<String>> MATERIALS = List.of(
        List.of("black_steel", "red_steel", "blue_steel"),
        List.of("bronze", "black_bronze", "bismuth_bronze", "brass", "rose_gold", "sterling_silver"),
        List.of("copper", "tin", "zinc", "bismuth", "nickel", "gold", "silver", "wrought_iron"));
    private final int ironMb;
    private final String[] metals;
    private final int[] counts;

    private MasterAlloyPlan(int ironMb, String[] metals, int[] counts) {
        this.ironMb = ironMb;
        this.metals = metals;
        this.counts = counts;
    }

    public static MasterAlloyPlan get(ServerLevel level) {
        var overworld = level.getServer().overworld();
        return overworld.getDataStorage().computeIfAbsent(new Factory<>(() -> generate(overworld.getSeed()),
            (tag, registries) -> new MasterAlloyPlan(tag.getInt("iron"),
                new String[]{tag.getString("steel"), tag.getString("copper"), tag.getString("element")}, tag.getIntArray("counts"))),
            "vaporeora_master_alloy");
    }

    static MasterAlloyPlan generate(long seed) {
        var random = new Random(seed ^ 0x4C518D286B13A79EL);
        int iron = 10 + random.nextInt(15);
        int remaining = 40 - iron;
        var counts = new int[3];
        var metals = new String[3];
        for (int slot = 0; slot < 3; slot++) {
            var pool = MATERIALS.get(slot);
            metals[slot] = pool.get(random.nextInt(pool.size()));
            counts[slot] = 1 + random.nextInt(Math.min(10, remaining - (2 - slot)));
            remaining -= counts[slot];
        }
        var plan = new MasterAlloyPlan(iron * 100, metals, counts);
        plan.setDirty();
        return plan;
    }

    public int ironMb() { return ironMb; }
    public int count(int slot) { return counts[slot]; }
    public Item item(int slot) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tfc", "metal/ingot/" + metals[slot]));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("version", 1);
        tag.putInt("iron", ironMb);
        tag.putString("steel", metals[0]);
        tag.putString("copper", metals[1]);
        tag.putString("element", metals[2]);
        tag.putIntArray("counts", counts);
        return tag;
    }
}
