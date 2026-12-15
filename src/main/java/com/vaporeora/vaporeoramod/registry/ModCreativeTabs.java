package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.roasting.DearsenizedDustItem;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.content.animal.CarcassGeometry;
import com.vaporeora.vaporeoramod.content.smoke.FlueDustItem;
import com.vaporeora.vaporeoramod.content.tool.PoweredToolHelper;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.stream.Stream;

public final class ModCreativeTabs
{
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
        DeferredRegister.create(Registries.CREATIVE_MODE_TAB, vaporeora.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CARCASSES =
        CREATIVE_MODE_TABS.register("carcasses", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.vaporeora.carcasses"))
            .icon(() -> CarcassItem.preview(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tfc", "deer")))
            .displayItems((parameters, output) ->
            {
                final var entityTypes = parameters.holders().lookupOrThrow(Registries.ENTITY_TYPE);
                Stream.of(ModTags.Entities.CARCASS_ANIMALS, ModTags.Entities.LOOT_ONLY_CARCASS_ANIMALS)
                    .flatMap(tag -> entityTypes.get(tag).stream().flatMap(animals -> animals.stream()))
                    .map(holder -> BuiltInRegistries.ENTITY_TYPE.getKey(holder.value()))
                    .filter(CarcassGeometry::hasPose)
                    .distinct()
                    .sorted()
                    .forEach(species -> output.accept(CarcassItem.preview(species)));
            })
            .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = CREATIVE_MODE_TABS.register("main", () -> CreativeModeTab.builder()
        .title(Component.translatable("itemGroup.vaporeora.main"))
        .icon(() -> ModItems.COPPER_CALCINE.get().getDefaultInstance())
        .displayItems((parameters, output) ->
        {
            output.accept(ModItems.HOT_BLAST_STOVE.get());
            output.accept(ModItems.SAWMILL.get());
            output.accept(ModItems.SAWMILL_BLADE.get());
            output.accept(ModItems.WIND_HEAT_POT.get());
            output.accept(ModItems.ROASTING_FURNACE.get());
            output.accept(ModItems.SMOKE_PIPE.get());
            output.accept(ModItems.SMOKE_DUST_CHAMBER.get());
            output.accept(ModItems.ASH_CAN.get());
            output.accept(ModItems.LEACHING_VAT.get());
            output.accept(ModItems.METAL_CONDENSER.get());
            output.accept(ModItems.SMELTING_FURNACE.get());
            output.accept(ModItems.CONVERTING_FURNACE.get());
            output.accept(ModItems.BESSEMER_CONVERTER.get());
            output.accept(ModItems.MASTER_ALLOY_BLUEPRINT.get());
            output.accept(ModItems.WOOTZ_FRAGMENT.get());
            output.accept(ModItems.BESSEMER_CONVERTER_FRAME.get());
            output.accept(ModItems.BESSEMER_CONVERTER_VESSEL.get());
            output.accept(ModItems.LARGE_CRUCIBLE.get());
            output.accept(ModItems.LARGE_CRUCIBLE_CASING.get());
            output.accept(ModItems.LARGE_CRUCIBLE_BASIN.get());
            output.accept(ModItems.ACID_CONVERTER_LINING.get());
            output.accept(ModItems.BASIC_CONVERTER_LINING.get());
            output.accept(ModItems.MAGNESIA_CARBON_LINING.get());
            output.accept(ModItems.CONVERTER_FLUX.get());
            output.accept(ModItems.INDUSTRIAL_DEPHOSPHORIZER.get());
            output.accept(ModItems.CONVERTER_DESULFURIZER.get());
            output.accept(ModItems.FERROSILICON.get());
            output.accept(ModItems.FERROMANGANESE.get());
            output.accept(ModItems.CREATIVE_DEPHOSPHORIZER.get());
            output.accept(ModItems.SMOKING_OVEN.get());
            output.accept(ModItems.DRYING_KILN.get());
            output.accept(ModItems.TEST_TRADE_POST.get());
            output.accept(ModItems.COPPER_TRADE_POST.get());
            output.accept(ModItems.IRON_TRADE_POST.get());
            output.accept(ModItems.STEEL_TRADE_POST.get());
            output.accept(ModItems.TRADE_COIN_1.get());
            output.accept(ModItems.TRADE_COIN_10.get());
            output.accept(ModItems.TRADE_COIN_100.get());
            output.accept(ModItems.RETORT.get());
            output.accept(ModItems.PRESSURE_RELIEF_VALVE.get());
            output.accept(ModItems.WOOD_CHIPS.get());
            output.accept(ModItems.STONE_POWDER.get());
            output.accept(ModItems.TINNING_POT.get());
            output.accept(ModItems.CAN_BODY.get());
            output.accept(ModItems.TINNED_CAN.get());
            output.accept(ModItems.EMPTY_CAN.get());
            output.accept(ModItems.DAIRY_CAN.get());
            output.accept(ModItems.MEAT_CAN.get());
            output.accept(ModItems.VEGETABLE_CAN.get());
            output.accept(ModItems.BREAD_CAN.get());
            output.accept(ModItems.FRUIT_CAN.get());
            output.accept(ModItems.SMELTER_SLAG.get());
            output.accept(ModItems.SILVER_THERMAL_PLATE.get());
            output.accept(ModItems.COPPER_THERMAL_PLATE.get());
            output.accept(ModItems.GRAPHITE_THERMAL_PLATE.get());
            output.accept(ModItems.SMOKE_VENT.get());
            output.accept(ModItems.AIR_VENT.get());
            output.accept(ModItems.WIND_COWL.get());
            output.accept(ModItems.HAND_FAN.get());
            output.accept(ModItems.SAFETY_LAMP.get());
            output.accept(ModItems.OXYGEN_TENT.get());
            output.accept(ModItems.RESPIRATOR.get());
            output.accept(ModItems.GAS_CYLINDER.get());
            output.accept(ModItems.HAMMER_ANVIL.get());
            output.accept(ModItems.MECHANICAL_HAMMER.get());
            output.accept(ModItems.GREENHOUSE_CONTROLLER.get());
            output.accept(ModItems.ELECTRIC_GREENHOUSE_CONTROLLER.get());
            output.accept(ModItems.DEBUG_FAMILIARITY.get());
            output.accept(ModItems.DEBUG_HARVEST.get());
            output.accept(ModItems.DEBUG_COMPOST_FAILURE.get());
            output.accept(ModItems.DEBUG_FISH_BATCH.get());
            output.accept(ModItems.DEBUG_ALGAE_GROWTH.get());
            output.accept(ModItems.DEBUG_POND_WATER.get());
            output.accept(ModItems.CREATIVE_ENERGY.get());
            output.accept(ModItems.GREENHOUSE_PORT.get());
            output.accept(ModItems.FIREBOX.get());
            output.accept(ModItems.COLD_TANK.get());
            output.accept(ModItems.ICE_CELLAR_CONTROLLER.get());
            output.accept(ModItems.ICE_CELLAR_COLD_TANK.get());
            output.accept(ModItems.ICE_CELLAR_DRYER.get());
            output.accept(ModItems.CHARCOAL_KILN.get());
            output.accept(ModItems.KILN_OUTPUT_PORT.get());
            output.accept(ModItems.TAR_BUCKET.get());
            output.accept(ModItems.SMALL_CHARCOAL.get());
            output.accept(ModItems.DRIED_FISH.get());
            output.accept(ModItems.FISH_BUNDLE.get());
            output.accept(ModItems.FISH_MEAL.get());
            output.accept(ModItems.FISH_FAT.get());
            output.accept(ModItems.FISH_MAW.get());
            output.accept(ModItems.FISH_FEED.get());
            output.accept(ModItems.FISH_FECES_MUD.get());
            for (var species : com.vaporeora.vaporeoramod.content.agriculture.pond.PondFishSpecies.values())
            {
                output.accept(ModItems.FISH_ROE.get(species).get());
            }
            output.accept(ModItems.FEATHER_BUNDLE.get());
            output.accept(ModItems.DRIED_FEATHER.get());
            output.accept(ModItems.FEATHER_MEAL.get());
            output.accept(ModItems.ALGAE_POND_CONTROLLER.get());
            output.accept(ModItems.POND_RIM.get());
            output.accept(ModItems.ALGAE_STARTER.get());
            output.accept(ModItems.FRESHWATER_ALGAE.get());
            output.accept(ModItems.MARINE_ALGAE.get());
            output.accept(ModItems.ALGAE_MUD.get());
            output.accept(ModItems.PHOSPHORUS_ALGAE_MUD.get());
            output.accept(ModItems.POTASSIUM_ALGAE_MUD.get());
            output.accept(ModItems.HARMFUL_ALGAE_MUD.get());
            output.accept(ModItems.PHOSPHORUS_ALGAE.get());
            output.accept(ModItems.POTASSIUM_ALGAE.get());
            output.accept(ModItems.ALGAE_FERTILIZER.get());
            output.accept(ModItems.DRIED_ALGAE_POWDER.get());
            output.accept(ModItems.ALGAE_LIQUOR_BUCKET.get());
            output.accept(ModItems.PHOSPHORUS_ALGAE_FERTILIZER.get());
            output.accept(ModItems.POTASSIUM_ALGAE_FERTILIZER.get());
            output.accept(ModItems.PHOSPHORUS_ALGAE_MAT_FERTILIZER.get());
            output.accept(ModItems.POTASSIUM_ALGAE_MAT_FERTILIZER.get());
            output.accept(ModItems.FLOC_ALGAE.get());
            output.accept(ModItems.COMPOST_TOWER.get());
            output.accept(ModItems.CURED_COMPOST.get());
            output.accept(ModItems.FISH_COMPOST.get());
            output.accept(ModItems.FEATHER_COMPOST.get());
            output.accept(ModItems.MANURE_COMPOST.get());
            output.accept(ModItems.MIXED_COMPOST.get());
            output.accept(ModItems.ROTTEN_COMPOST.get());
            output.accept(ModItems.RAT_BAIT_STATION.get());
            output.accept(ModItems.POISON_BAIT.get());
            output.accept(ModItems.NITER_SOIL.get());
            output.accept(ModItems.NITER_MIX.get());
            output.accept(ModItems.MANURE.get());
            output.accept(ModItems.ANIMAL_FAT.get());
            output.accept(ModItems.ANIMAL_OFFAL.get());
            output.accept(ModItems.COMMERCIAL_MILK.get());
            output.accept(ModItems.BUTCHER_BLOCK.get());
            output.accept(ModItems.STRAW_BEDDING.get());
            output.accept(ModItems.ANIMAL_TROUGH.get());
            output.accept(ModItems.ANIMAL_COLD_TROUGH.get());
            output.accept(ModItems.ANIMAL_AIR_DUCT.get());
            output.accept(ModItems.URINE_BUCKET.get());
            output.accept(ModItems.BLOOD_BUCKET.get());
            output.accept(ModItems.REFINED_TALLOW_OIL_BUCKET.get());
            output.accept(ModItems.NITER_LIQUOR_BUCKET.get());
            output.accept(ModItems.CRUDE_POTASH.get());
            output.accept(ModItems.POTASH.get());
            output.accept(ModItems.POTASSIUM_CHLORIDE.get());
            output.accept(ModItems.POTASSIUM_BRINE_BUCKET.get());
            output.accept(ModItems.LIQUID_FERTILIZER_BUCKET.get());
            output.accept(ModItems.FISH_FERTILIZER_BUCKET.get());
            output.accept(ModItems.FEATHER_FERTILIZER_BUCKET.get());
            output.accept(ModItems.POTASSIUM_FERTILIZER_BUCKET.get());
            output.accept(ModItems.MANURE_FERTILIZER_BUCKET.get());
            output.accept(ModItems.MIXED_FERTILIZER_BUCKET.get());
            output.accept(ModItems.NITROGEN_SOLUTION_BUCKET.get());
            output.accept(ModItems.PHOSPHORUS_SOLUTION_BUCKET.get());
            output.accept(ModItems.POTASSIUM_SOLUTION_BUCKET.get());
            output.accept(ModItems.IRON_ACETATE_SOLUTION_BUCKET.get());
            output.accept(ModItems.COLD_WATER_BUCKET.get());
            output.accept(ModItems.ICE_WATER_BUCKET.get());
            output.accept(ModItems.FERTIGATION_TANK.get());
            output.accept(ModItems.FERTILIZER_PIPE.get());
            output.accept(ModItems.DRIP_EMITTER.get());
            output.accept(ModItems.SMART_DRIP_EMITTER.get());
            output.accept(ModItems.CLOTH_MASK.get());
            output.accept(ModItems.DIRTY_CLOTH_MASK.get());
            output.accept(ModItems.IRON_HYDROXIDE_ANTIDOTE.get());
            output.accept(ModItems.COUGH_SYRUP.get());
            output.accept(ModItems.ACTIVATED_CHARCOAL.get());

            output.accept(FlueDustItem.create(16, 8, 4));
            output.accept(DearsenizedDustItem.create(16, 12, 2));
            output.accept(ModItems.IRON_SLAG.get());
            output.accept(ModItems.ARSENIC_SLAG.get());
            output.accept(ModItems.COPPER_CALCINE.get());
            output.accept(ModItems.ZINC_CALCINE.get());
            output.accept(ModItems.IRON_CALCINE.get());
            output.accept(ModItems.BISMUTH_CALCINE.get());
            output.accept(ModItems.COPPER_MATTE.get());
            output.accept(ModItems.NICKEL_MATTE.get());
            output.accept(ModItems.BISMITE_POWDER.get());
            output.accept(ModItems.ZINC_BLOOM_POWDER.get());
            output.accept(ModItems.NICKEL_CALCINE.get());
            output.accept(ModItems.COPPER_OXIDE_POWDER.get());
            output.accept(ModItems.SPONGE_COPPER.get());
            output.accept(ModItems.SPONGE_BISMUTH.get());
            output.accept(ModItems.SPONGE_ZINC.get());
            output.accept(ModItems.SPONGE_TIN.get());
            output.accept(ModItems.SPONGE_NICKEL.get());

            ModItems.KILN_MAIN_ITEMS.forEach(item -> output.accept(item.get()));
            output.accept(ModItems.NICKEL_OXIDE_POWDER.get());
            output.accept(ModItems.LEAD_OXIDE_POWDER.get());

            output.accept(ModItems.COPPER_SUPPORT.get());
            output.accept(ModItems.STEEL_SUPPORT.get());
            output.accept(ModItems.REINFORCED_CONCRETE_SUPPORT.get());
            output.accept(ModItems.ORE_BAG.get());
            output.accept(ModItems.SEED_BAG.get());
            output.accept(ModItems.THERMOS.get());
            output.accept(ModItems.WOVEN_BACKPACK.get());
            output.accept(ModItems.WOODEN_FISHING_NET.get());
            ModItems.FISHING_NET_HEADS.values().forEach(item -> output.accept(item.get()));
            ModItems.METAL_FISHING_NETS.values().forEach(item -> output.accept(item.get()));
            output.accept(ModItems.JACKHAMMER_HEAD.get());
            output.accept(ModItems.CHAINSAW_HEAD.get());
            output.accept(ModItems.HEADLESS_JACKHAMMER.get());
            output.accept(ModItems.HEADLESS_CHAINSAW.get());
            output.accept(PoweredToolHelper.createCreativeStack(ModItems.JACKHAMMER.get()));
            output.accept(PoweredToolHelper.createCreativeStack(ModItems.CHAINSAW.get()));
            output.accept(ModItems.OIL_FILLER.get());
        })
        .build());

    private ModCreativeTabs() {}
}
