package com.vaporeora.vaporeoramod.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class CityMetalLoot extends LootPoolSingletonContainer {
    public static final DeferredRegister<LootPoolEntryType> TYPES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, vaporeora.MODID);
    private static final Supplier<LootPoolEntryType> TYPE = TYPES.register("city_metals", () ->
        new LootPoolEntryType(RecordCodecBuilder.<CityMetalLoot>mapCodec(instance -> singletonFields(instance).apply(instance, CityMetalLoot::new))));
    private static final List<MetalDrop> METALS = List.of(
        new MetalDrop("copper", 0.45f), new MetalDrop("bronze", 0.30f), new MetalDrop("bismuth_bronze", 0.25f),
        new MetalDrop("black_bronze", 0.20f), new MetalDrop("wrought_iron", 0.35f), new MetalDrop("steel", 0.20f));

    private CityMetalLoot(int weight, int quality, List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
    }

    @Override
    public LootPoolEntryType getType() {
        return TYPE.get();
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> output, LootContext context) {
        var random = context.getRandom();
        var selected = new ArrayList<MetalDrop>();
        for (var metal : METALS) {
            if (random.nextFloat() < metal.chance()) selected.add(metal);
        }
        while (selected.size() > 3) selected.remove(random.nextInt(selected.size()));
        for (var metal : selected) {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tfc", "metal/ingot/" + metal.name()));
            output.accept(new ItemStack(item, 1 + random.nextInt(4)));
        }
    }

    private record MetalDrop(String name, float chance) {}
}
