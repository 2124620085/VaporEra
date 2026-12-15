package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.DebugToolItem;
import com.vaporeora.vaporeoramod.content.agriculture.pond.StarvedAlgaeItem;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondFishRoeItem;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondFishSpecies;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.vaporeora.vaporeoramod.content.agriculture.fertigation.DripEmitterItem;
import com.vaporeora.vaporeoramod.content.agriculture.niter.NiterMixItem;
import com.vaporeora.vaporeoramod.content.agriculture.pest.PoisonBaitItem;
import com.vaporeora.vaporeoramod.content.animal.CarcassItem;
import com.vaporeora.vaporeoramod.content.agriculture.potassium.PotassiumItem;
import com.vaporeora.vaporeoramod.content.breath.GasCylinderItem;
import com.vaporeora.vaporeoramod.content.breath.RespiratorItem;
import com.vaporeora.vaporeoramod.content.casting.ThermalPlateItem;
import com.vaporeora.vaporeoramod.content.casting.ThermalPlateTier;
import com.vaporeora.vaporeoramod.content.food.TravelBiscuitItem;
import com.vaporeora.vaporeoramod.content.food.canning.CanCategory;
import com.vaporeora.vaporeoramod.content.food.canning.CanItem;
import com.vaporeora.vaporeoramod.content.food.canning.EmptyCanItem;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnItem;
import com.vaporeora.vaporeoramod.content.charcoal.KilnOutputPortItem;
import com.vaporeora.vaporeoramod.content.common.TooltipItem;
import com.vaporeora.vaporeoramod.content.hotblast.WindHeatPotItem;
import com.vaporeora.vaporeoramod.content.minesupport.MineSupportItem;
import com.vaporeora.vaporeoramod.content.minesupport.MineSupportTier;
import com.vaporeora.vaporeoramod.content.qol.backpack.WovenBackpackItem;
import com.vaporeora.vaporeoramod.content.qol.bag.BagItem;
import com.vaporeora.vaporeoramod.content.qol.fishing.FishingNetHeadItem;
import com.vaporeora.vaporeoramod.content.qol.fishing.FishingNetItem;
import com.vaporeora.vaporeoramod.content.qol.fishing.FishingNetMaterial;
import com.vaporeora.vaporeoramod.content.qol.bag.BagType;
import com.vaporeora.vaporeoramod.content.qol.thermos.ThermosItem;
import com.vaporeora.vaporeoramod.content.roasting.DearsenizedDustItem;
import com.vaporeora.vaporeoramod.content.roasting.MetalCalcineItem;
import com.vaporeora.vaporeoramod.content.roasting.SlagItem;
import com.vaporeora.vaporeoramod.content.smelting.SmelterSlagItem;
import com.vaporeora.vaporeoramod.content.steelmaking.ConverterLiningItem;
import com.vaporeora.vaporeoramod.content.steelmaking.ConverterLiningTier;
import com.vaporeora.vaporeoramod.content.steelmaking.DephosphorizerItem;
import com.vaporeora.vaporeoramod.content.steelmaking.DephosphorizerTier;
import com.vaporeora.vaporeoramod.content.steelmaking.SteelmakingAdditiveItem;
import com.vaporeora.vaporeoramod.content.smoke.FlueDustItem;
import com.vaporeora.vaporeoramod.content.smoke.SmokeBlockItem;
import com.vaporeora.vaporeoramod.content.tool.ChainsawItem;
import com.vaporeora.vaporeoramod.content.tool.HeadlessToolItem;
import com.vaporeora.vaporeoramod.content.tool.JackhammerItem;
import com.vaporeora.vaporeoramod.content.trade.CommercialMilkItem;
import com.vaporeora.vaporeoramod.content.toxic.ClothMaskItem;
import com.vaporeora.vaporeoramod.content.toxic.DirtyClothMaskItem;
import com.vaporeora.vaporeoramod.content.toxic.MedicineItem;
import com.vaporeora.vaporeoramod.content.toxic.MedicineType;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.dries007.tfc.util.Metal;
import net.minecraft.world.item.Items;
import net.dries007.tfc.common.TFCTiers;
import net.dries007.tfc.common.items.ToolItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems
{
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(vaporeora.MODID);
    public static final DeferredItem<Item> MASTER_ALLOY_BLUEPRINT = ITEMS.register("wootz_master_alloy_blueprint", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> WOOTZ_CITY_MAP = ITEMS.register("wootz_city_map",
        () -> new com.vaporeora.vaporeoramod.content.trade.WootzCityMapItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> MASTER_ALLOY = ITEMS.register("wootz_master_alloy", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> WOOTZ_POWDER = simple("wootz_powder");
    public static final DeferredItem<Item> MASTER_ALLOY_POWDER = simple("wootz_master_alloy_powder");
    public static final DeferredItem<Item> WOOTZ_POWDER_BLEND = simple("wootz_powder_blend");
    public static final DeferredItem<Item> WOOTZ_INGOT = simple("wootz_ingot");
    public static final DeferredItem<Item> WOOTZ_FRAGMENT = ITEMS.register("wootz_fragment",
        () -> new Item(new Item.Properties()));

    public static final DeferredItem<BlockItem> ROASTING_FURNACE = ITEMS.registerSimpleBlockItem(ModBlocks.ROASTING_FURNACE);
    public static final DeferredItem<SmokeBlockItem> FERTILIZER_PIPE = ITEMS.register(
        "fertilizer_pipe",
        () -> new SmokeBlockItem(ModBlocks.FERTILIZER_PIPE.get(), new Item.Properties(),
            "tooltip.vaporeora.fertilizer_pipe")
    );
    public static final DeferredItem<SmokeBlockItem> FERTIGATION_TANK = ITEMS.register(
        "fertigation_tank",
        () -> new SmokeBlockItem(ModBlocks.FERTIGATION_TANK.get(), new Item.Properties(),
            "tooltip.vaporeora.fertigation_tank")
    );
    public static final DeferredItem<DripEmitterItem> DRIP_EMITTER = ITEMS.register(
        "drip_emitter",
        () -> new DripEmitterItem(ModBlocks.DRIP_EMITTER.get(), new Item.Properties(),
            "tooltip.vaporeora.drip_emitter")
    );
    public static final DeferredItem<DripEmitterItem> SMART_DRIP_EMITTER = ITEMS.register(
        "smart_drip_emitter",
        () -> new DripEmitterItem(ModBlocks.SMART_DRIP_EMITTER.get(), new Item.Properties(),
            "tooltip.vaporeora.smart_drip_emitter")
    );
    public static final DeferredItem<SmokeBlockItem> SMOKE_PIPE = ITEMS.register(
        "smoke_pipe",
        () -> new SmokeBlockItem(ModBlocks.SMOKE_PIPE.get(), new Item.Properties(),
            "tooltip.vaporeora.smoke_pipe", "tooltip.vaporeora.smoke_pipe.vent")
    );
    public static final DeferredItem<SmokeBlockItem> SMOKE_DUST_CHAMBER = ITEMS.register(
        "smoke_dust_chamber",
        () -> new SmokeBlockItem(ModBlocks.SMOKE_DUST_CHAMBER.get(), new Item.Properties(),
            "tooltip.vaporeora.smoke_dust_chamber", "tooltip.vaporeora.smoke_dust_chamber.required",
            "tooltip.vaporeora.smoke_dust_chamber.status")
    );
    public static final DeferredItem<SmokeBlockItem> LEACHING_VAT = ITEMS.register(
        "leaching_vat",
        () -> new SmokeBlockItem(ModBlocks.LEACHING_VAT.get(), new Item.Properties(),
            "tooltip.vaporeora.leaching_vat", "tooltip.vaporeora.leaching_vat.zinc")
    );
    public static final DeferredItem<SmokeBlockItem> METAL_CONDENSER = ITEMS.register(
        "metal_condenser",
        () -> new SmokeBlockItem(ModBlocks.METAL_CONDENSER.get(), new Item.Properties(),
            "tooltip.vaporeora.metal_condenser", "tooltip.vaporeora.metal_condenser.use")
    );
    public static final DeferredItem<SmokeBlockItem> SMELTING_FURNACE = ITEMS.register(
        "smelting_furnace",
        () -> new SmokeBlockItem(ModBlocks.SMELTING_FURNACE.get(), new Item.Properties(),
            "tooltip.vaporeora.smelting_furnace", "tooltip.vaporeora.smelting_furnace.air")
    );
    public static final DeferredItem<SmokeBlockItem> CONVERTING_FURNACE = ITEMS.register(
        "converting_furnace",
        () -> new SmokeBlockItem(ModBlocks.CONVERTING_FURNACE.get(), new Item.Properties(),
            "tooltip.vaporeora.converting_furnace", "tooltip.vaporeora.converting_furnace.air")
    );
    public static final DeferredItem<BlockItem> LARGE_CRUCIBLE = ITEMS.registerSimpleBlockItem(ModBlocks.LARGE_CRUCIBLE);
    public static final DeferredItem<BlockItem> LARGE_CRUCIBLE_CASING = ITEMS.registerSimpleBlockItem(ModBlocks.LARGE_CRUCIBLE_CASING);
    public static final DeferredItem<BlockItem> LARGE_CRUCIBLE_BASIN = ITEMS.registerSimpleBlockItem(ModBlocks.LARGE_CRUCIBLE_BASIN);
    public static final DeferredItem<Item> CRUCIBLE_SAMPLE_CUP = ITEMS.registerSimpleItem("crucible_sample_cup", new Item.Properties().stacksTo(1));

    public static final DeferredItem<SmokeBlockItem> BESSEMER_CONVERTER = ITEMS.register(
        "bessemer_converter",
        () -> new SmokeBlockItem(ModBlocks.BESSEMER_CONVERTER.get(), new Item.Properties(),
            "tooltip.vaporeora.bessemer_converter", "tooltip.vaporeora.bessemer_converter.blow")
    );
    public static final DeferredItem<BlockItem> BESSEMER_CONVERTER_VESSEL = ITEMS.register(
        "bessemer_converter_vessel",
        () -> new BlockItem(ModBlocks.BESSEMER_CONVERTER_VESSEL.get(), new Item.Properties())
    );

    public static final DeferredItem<BlockItem> BESSEMER_CONVERTER_FRAME = ITEMS.register(
        "bessemer_converter_frame",
        () -> new BlockItem(ModBlocks.BESSEMER_CONVERTER_FRAME.get(), new Item.Properties())
    );
    public static final DeferredItem<DephosphorizerItem> CREATIVE_DEPHOSPHORIZER = ITEMS.register(
        "creative_dephosphorizer",
        () -> new DephosphorizerItem(DephosphorizerTier.CREATIVE, new Item.Properties())
    );
    public static final DeferredItem<ConverterLiningItem> ACID_CONVERTER_LINING = ITEMS.register(
        "acid_converter_lining",
        () -> new ConverterLiningItem(ConverterLiningTier.ACID, new Item.Properties())
    );
    public static final DeferredItem<ConverterLiningItem> BASIC_CONVERTER_LINING = ITEMS.register(
        "basic_converter_lining",
        () -> new ConverterLiningItem(ConverterLiningTier.BASIC, new Item.Properties())
    );
    public static final DeferredItem<ConverterLiningItem> MAGNESIA_CARBON_LINING = ITEMS.register(
        "magnesia_carbon_lining",
        () -> new ConverterLiningItem(ConverterLiningTier.MAGNESIA_CARBON, new Item.Properties())
    );
    public static final DeferredItem<DephosphorizerItem> CONVERTER_FLUX = ITEMS.register(
        "converter_flux",
        () -> new DephosphorizerItem(DephosphorizerTier.CONVERTER_FLUX, new Item.Properties())
    );
    public static final DeferredItem<DephosphorizerItem> INDUSTRIAL_DEPHOSPHORIZER = ITEMS.register(
        "industrial_dephosphorizer",
        () -> new DephosphorizerItem(DephosphorizerTier.INDUSTRIAL, new Item.Properties())
    );
    public static final DeferredItem<SteelmakingAdditiveItem> CONVERTER_DESULFURIZER = ITEMS.register(
        "converter_desulfurizer",
        () -> new SteelmakingAdditiveItem(SteelmakingAdditiveItem.Role.DESULFURIZER, new Item.Properties())
    );
    public static final DeferredItem<SteelmakingAdditiveItem> FERROSILICON = ITEMS.register(
        "ferrosilicon",
        () -> new SteelmakingAdditiveItem(SteelmakingAdditiveItem.Role.FERROSILICON, new Item.Properties())
    );
    public static final DeferredItem<SteelmakingAdditiveItem> FERROMANGANESE = ITEMS.register(
        "ferromanganese",
        () -> new SteelmakingAdditiveItem(SteelmakingAdditiveItem.Role.FERROMANGANESE, new Item.Properties())
    );
    public static final DeferredItem<SmelterSlagItem> SMELTER_SLAG = ITEMS.register(
        "smelter_slag",
        () -> new SmelterSlagItem(new Item.Properties())
    );
    public static final DeferredItem<ThermalPlateItem> SILVER_THERMAL_PLATE = ITEMS.register(
        "silver_thermal_plate",
        () -> new ThermalPlateItem(ThermalPlateTier.SILVER, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<ThermalPlateItem> COPPER_THERMAL_PLATE = ITEMS.register(
        "copper_thermal_plate",
        () -> new ThermalPlateItem(ThermalPlateTier.COPPER, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<ThermalPlateItem> GRAPHITE_THERMAL_PLATE = ITEMS.register(
        "graphite_thermal_plate",
        () -> new ThermalPlateItem(ThermalPlateTier.GRAPHITE, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<SmokeBlockItem> ASH_CAN = ITEMS.register(
        "ash_can",
        () -> new SmokeBlockItem(ModBlocks.ASH_CAN.get(), new Item.Properties(),
            "tooltip.vaporeora.ash_can", "tooltip.vaporeora.ash_can.air",
            "tooltip.vaporeora.ash_can.status")
    );
    public static final DeferredItem<SmokeBlockItem> OIL_FILLER = ITEMS.register(
        "oil_filler",
        () -> new SmokeBlockItem(ModBlocks.OIL_FILLER.get(), new Item.Properties(),
            "tooltip.vaporeora.oil_filler", "tooltip.vaporeora.oil_filler.use")
    );
    public static final DeferredItem<FlueDustItem> FLUE_DUST = ITEMS.register(
        "flue_dust",
        () -> new FlueDustItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<SmokeBlockItem> SMOKE_VENT = ITEMS.register(
        "smoke_vent",
        () -> new SmokeBlockItem(ModBlocks.SMOKE_VENT.get(), new Item.Properties(),
            "tooltip.vaporeora.smoke_vent", "tooltip.vaporeora.smoke_vent.height", "tooltip.vaporeora.smoke_vent.status")
    );
    public static final DeferredItem<SmokeBlockItem> AIR_VENT = ITEMS.register(
        "air_vent",
        () -> new SmokeBlockItem(ModBlocks.AIR_VENT.get(), new Item.Properties(),
            "tooltip.vaporeora.air_vent", "tooltip.vaporeora.air_vent.sky")
    );
    public static final DeferredItem<SmokeBlockItem> WIND_COWL = ITEMS.register(
        "wind_cowl",
        () -> new SmokeBlockItem(ModBlocks.WIND_COWL.get(), new Item.Properties(),
            "tooltip.vaporeora.wind_cowl", "tooltip.vaporeora.wind_cowl.sky")
    );
    public static final DeferredItem<SmokeBlockItem> HAND_FAN = ITEMS.register(
        "hand_fan",
        () -> new SmokeBlockItem(ModBlocks.HAND_FAN.get(), new Item.Properties(),
            "tooltip.vaporeora.hand_fan", "tooltip.vaporeora.hand_fan.use",
            "tooltip.vaporeora.hand_fan.cylinder")
    );
    public static final DeferredItem<SmokeBlockItem> SAFETY_LAMP = ITEMS.register(
        "safety_lamp",
        () -> new SmokeBlockItem(ModBlocks.SAFETY_LAMP.get(), new Item.Properties(),
            "tooltip.vaporeora.safety_lamp", "tooltip.vaporeora.safety_lamp.colors")
    );
    public static final DeferredItem<SmokeBlockItem> OXYGEN_TENT = ITEMS.register(
        "oxygen_tent",
        () -> new SmokeBlockItem(ModBlocks.OXYGEN_TENT.get(), new Item.Properties(),
            "tooltip.vaporeora.oxygen_tent", "tooltip.vaporeora.oxygen_tent.use",
            "tooltip.vaporeora.oxygen_tent.door")
    );
    public static final DeferredItem<BlockItem> HOT_BLAST_STOVE = ITEMS.registerSimpleBlockItem(ModBlocks.HOT_BLAST_STOVE);
    public static final DeferredItem<BlockItem> SAWMILL = ITEMS.registerSimpleBlockItem(ModBlocks.SAWMILL);
    public static final DeferredItem<Item> SAWMILL_BLADE = ITEMS.register("sawmill_blade",
        () -> new Item(new Item.Properties().durability(256)));
    public static final DeferredItem<BlockItem> HAMMER_ANVIL = ITEMS.registerSimpleBlockItem(ModBlocks.HAMMER_ANVIL);
    public static final DeferredItem<BlockItem> MECHANICAL_HAMMER = ITEMS.registerSimpleBlockItem(ModBlocks.MECHANICAL_HAMMER);
    public static final DeferredItem<SmokeBlockItem> GREENHOUSE_CONTROLLER = ITEMS.register(
        "greenhouse_controller",
        () -> new SmokeBlockItem(ModBlocks.GREENHOUSE_CONTROLLER.get(), new Item.Properties(),
            "tooltip.vaporeora.greenhouse_controller")
    );
    public static final DeferredItem<SmokeBlockItem> ELECTRIC_GREENHOUSE_CONTROLLER = ITEMS.register(
        "electric_greenhouse_controller",
        () -> new SmokeBlockItem(ModBlocks.ELECTRIC_GREENHOUSE_CONTROLLER.get(), new Item.Properties(),
            "tooltip.vaporeora.electric_greenhouse_controller")
    );
    public static final DeferredItem<DebugToolItem> DEBUG_FAMILIARITY = ITEMS.register("debug_familiarity", () -> new DebugToolItem(DebugToolItem.Action.FAMILIARITY));
    public static final DeferredItem<DebugToolItem> DEBUG_HARVEST = ITEMS.register("debug_harvest", () -> new DebugToolItem(DebugToolItem.Action.HARVEST));
    public static final DeferredItem<DebugToolItem> DEBUG_COMPOST_FAILURE = ITEMS.register("debug_compost_failure", () -> new DebugToolItem(DebugToolItem.Action.COMPOST_FAILURE));
    public static final DeferredItem<DebugToolItem> DEBUG_FISH_BATCH = ITEMS.register("debug_fish_batch", () -> new DebugToolItem(DebugToolItem.Action.FISH_BATCH));
    public static final DeferredItem<DebugToolItem> DEBUG_ALGAE_GROWTH = ITEMS.register("debug_algae_growth", () -> new DebugToolItem(DebugToolItem.Action.ALGAE_GROWTH));
    public static final DeferredItem<DebugToolItem> DEBUG_POND_WATER = ITEMS.register("debug_pond_water", () -> new DebugToolItem(DebugToolItem.Action.POND_WATER));

    public static final DeferredItem<SmokeBlockItem> CREATIVE_ENERGY = ITEMS.register(
        "creative_energy",
        () -> new SmokeBlockItem(ModBlocks.CREATIVE_ENERGY.get(), new Item.Properties(),
            "tooltip.vaporeora.creative_energy")
    );
    public static final DeferredItem<SmokeBlockItem> GREENHOUSE_PORT = ITEMS.register(
        "greenhouse_port",
        () -> new SmokeBlockItem(ModBlocks.GREENHOUSE_PORT.get(), new Item.Properties(),
            "tooltip.vaporeora.greenhouse_port")
    );
    public static final DeferredItem<SmokeBlockItem> FIREBOX = ITEMS.register(
        "firebox",
        () -> new SmokeBlockItem(ModBlocks.FIREBOX.get(), new Item.Properties(),
            "tooltip.vaporeora.firebox")
    );
    public static final DeferredItem<SmokeBlockItem> COLD_TANK = ITEMS.register(
        "cold_tank",
        () -> new SmokeBlockItem(ModBlocks.COLD_TANK.get(), new Item.Properties(),
            "tooltip.vaporeora.cold_tank")
    );
    public static final DeferredItem<SmokeBlockItem> ICE_CELLAR_CONTROLLER = ITEMS.register(
        "ice_cellar_controller",
        () -> new SmokeBlockItem(ModBlocks.ICE_CELLAR_CONTROLLER.get(), new Item.Properties(),
            "tooltip.vaporeora.ice_cellar_controller")
    );
    public static final DeferredItem<SmokeBlockItem> ICE_CELLAR_COLD_TANK = ITEMS.register(
        "ice_cellar_cold_tank",
        () -> new SmokeBlockItem(ModBlocks.ICE_CELLAR_COLD_TANK.get(), new Item.Properties(),
            "tooltip.vaporeora.ice_cellar_cold_tank")
    );
    public static final DeferredItem<SmokeBlockItem> ICE_CELLAR_DRYER = ITEMS.register(
        "ice_cellar_dryer",
        () -> new SmokeBlockItem(ModBlocks.ICE_CELLAR_DRYER.get(), new Item.Properties(),
            "tooltip.vaporeora.ice_cellar_dryer")
    );
    public static final DeferredItem<CharcoalKilnItem> CHARCOAL_KILN = ITEMS.register(
        "charcoal_kiln",
        () -> new CharcoalKilnItem(ModBlocks.CHARCOAL_KILN.get(), new Item.Properties())
    );
    public static final DeferredItem<KilnOutputPortItem> KILN_OUTPUT_PORT = ITEMS.register(
        "kiln_output_port",
        () -> new KilnOutputPortItem(ModBlocks.KILN_OUTPUT_PORT.get(), new Item.Properties())
    );

    public static final DeferredItem<Item> TAR_BUCKET = ITEMS.register(
        "bucket/tar",
        () -> new BucketItem(ModFluids.TAR_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    // Dedicated pot for the hot blast stove. It places Firmalife's stovetop pot block
    // on top of the stove, so it inherits all TFC/Firmalife pot recipes.
    public static final DeferredItem<Item> WIND_HEAT_POT = ITEMS.register(
        "wind_heat_pot",
        () -> new WindHeatPotItem(new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<Item> SMALL_CHARCOAL = ITEMS.registerSimpleItem("small_charcoal", new Item.Properties());
    public static final DeferredItem<BlockItem> SMOKING_OVEN = ITEMS.registerSimpleBlockItem(ModBlocks.SMOKING_OVEN);
    public static final DeferredItem<BlockItem> DRYING_KILN = ITEMS.registerSimpleBlockItem(ModBlocks.DRYING_KILN);
    public static final DeferredItem<BlockItem> TEST_TRADE_POST = ITEMS.registerSimpleBlockItem(ModBlocks.TEST_TRADE_POST);
    public static final DeferredItem<BlockItem> COPPER_TRADE_POST = ITEMS.registerSimpleBlockItem(ModBlocks.COPPER_TRADE_POST);
    public static final DeferredItem<BlockItem> IRON_TRADE_POST = ITEMS.registerSimpleBlockItem(ModBlocks.IRON_TRADE_POST);
    public static final DeferredItem<BlockItem> STEEL_TRADE_POST = ITEMS.registerSimpleBlockItem(ModBlocks.STEEL_TRADE_POST);
    public static final DeferredItem<Item> TRADE_RECOMMENDATION = ITEMS.register("trade_recommendation",
        () -> new com.vaporeora.vaporeoramod.content.trade.TradePromotionItem(new Item.Properties().stacksTo(1), false));
    public static final DeferredItem<Item> TRADE_LICENSE = ITEMS.register("trade_license",
        () -> new com.vaporeora.vaporeoramod.content.trade.TradePromotionItem(new Item.Properties().stacksTo(1), true));

    public static final DeferredItem<Item> TRADE_COIN_1 = simple("trade_coin_1");
    public static final DeferredItem<Item> TRADE_COIN_10 = simple("trade_coin_10");
    public static final DeferredItem<Item> TRADE_COIN_100 = simple("trade_coin_100");
    public static final DeferredItem<BlockItem> RETORT = ITEMS.registerSimpleBlockItem(ModBlocks.RETORT);
    public static final DeferredItem<BlockItem> TINNING_POT = ITEMS.registerSimpleBlockItem(ModBlocks.TINNING_POT);
    public static final DeferredItem<TooltipItem> PRESSURE_RELIEF_VALVE = ITEMS.register(
        "pressure_relief_valve",
        () -> new TooltipItem(new Item.Properties().stacksTo(1),
            "tooltip.vaporeora.pressure_relief_valve", net.minecraft.ChatFormatting.GRAY));
    public static final DeferredItem<Item> WOOD_CHIPS = simple("wood_chips");
    public static final DeferredItem<Item> STONE_POWDER = simple("stone_powder");

    // Canning chain: wrought iron sheet -> can body -> tinned can -> empty can.
    public static final DeferredItem<Item> CAN_BODY = ITEMS.register(
        "can_body", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<TooltipItem> TINNED_CAN = ITEMS.register(
        "tinned_can", () -> new TooltipItem(new Item.Properties().stacksTo(16),
            "tooltip.vaporeora.tinned_can", net.minecraft.ChatFormatting.GRAY));
    public static final DeferredItem<EmptyCanItem> EMPTY_CAN = ITEMS.register(
        "empty_can", () -> new EmptyCanItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<CanItem> DAIRY_CAN = ITEMS.register(
        "dairy_can", () -> new CanItem(CanCategory.DAIRY, new Item.Properties().stacksTo(8)));
    public static final DeferredItem<CanItem> MEAT_CAN = ITEMS.register(
        "meat_can", () -> new CanItem(CanCategory.MEAT, new Item.Properties().stacksTo(8)));
    public static final DeferredItem<CanItem> VEGETABLE_CAN = ITEMS.register(
        "vegetable_can", () -> new CanItem(CanCategory.VEGETABLE, new Item.Properties().stacksTo(8)));
    public static final DeferredItem<CanItem> BREAD_CAN = ITEMS.register(
        "bread_can", () -> new CanItem(CanCategory.BREAD, new Item.Properties().stacksTo(8)));
    public static final DeferredItem<CanItem> FRUIT_CAN = ITEMS.register(
        "fruit_can", () -> new CanItem(CanCategory.FRUIT, new Item.Properties().stacksTo(8)));

    // Fertilizer chain: fish/feather -> dried -> bundle -> meal.
    public static final DeferredItem<Item> DRIED_FISH = simple("dried_fish");
    public static final DeferredItem<Item> FISH_BUNDLE = simple("fish_bundle");
    public static final DeferredItem<Item> FISH_MEAL = simple("fish_meal");
    public static final DeferredItem<Item> FISH_FAT = simple("fish_fat");
    public static final DeferredItem<Item> FISH_MAW = simple("fish_maw");
    public static final DeferredItem<Item> FISH_FEED = simple("fish_feed");
    public static final DeferredItem<Item> FISH_FECES_MUD = simple("fish_feces_mud");
    public static final Map<PondFishSpecies, DeferredItem<PondFishRoeItem>> FISH_ROE = registerFishRoe();

    private static Map<PondFishSpecies, DeferredItem<PondFishRoeItem>> registerFishRoe()
    {
        final var items = new EnumMap<PondFishSpecies, DeferredItem<PondFishRoeItem>>(PondFishSpecies.class);
        for (PondFishSpecies species : PondFishSpecies.values())
        {
            items.put(species, ITEMS.register("roe/" + species.entityId().getPath(),
                () -> new PondFishRoeItem(species, new Item.Properties())));
        }
        return Map.copyOf(items);
    }
    public static final DeferredItem<Item> FEATHER_BUNDLE = simple("feather_bundle");
    public static final DeferredItem<Item> DRIED_FEATHER = simple("dried_feather");
    public static final DeferredItem<Item> FEATHER_MEAL = simple("feather_meal");

    // Travel biscuit chain: soybean -> bean flour -> roasted bean flour -> biscuit dough -> travel biscuit.
    public static final DeferredItem<Item> BEAN_FLOUR = simple("bean_flour");
    public static final DeferredItem<Item> ROASTED_BEAN_FLOUR = simple("roasted_bean_flour");
    public static final DeferredItem<Item> BISCUIT_DOUGH = simple("biscuit_dough");
    public static final DeferredItem<Item> TRAVEL_BISCUIT_DOUGH = simple("travel_biscuit_dough");
    public static final DeferredItem<TravelBiscuitItem> TRAVEL_BISCUIT = ITEMS.register(
        "travel_biscuit",
        () -> new TravelBiscuitItem(new Item.Properties(), "tooltip.vaporeora.travel_biscuit")
    );

    // Compost fertilizers.
    public static final DeferredItem<BlockItem> POND_RIM = ITEMS.register(
        "pond_rim", () -> new BlockItem(ModBlocks.POND_RIM.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> ALGAE_POND_CONTROLLER = ITEMS.register(
        "algae_pond_controller", () -> new BlockItem(ModBlocks.ALGAE_POND_CONTROLLER.get(), new Item.Properties()));
    public static final DeferredItem<Item> ALGAE_STARTER = ITEMS.register("algae_starter", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> FRESHWATER_ALGAE = ITEMS.register("freshwater_algae", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> MARINE_ALGAE = ITEMS.register("marine_algae", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> ALGAE_MUD = ITEMS.register("algae_mud", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> STARVED_ALGAE = ITEMS.register("starved_algae", () -> new StarvedAlgaeItem(new Item.Properties()));
    public static final DeferredItem<Item> FLOC_ALGAE = ITEMS.register("floc_algae", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> PHOSPHORUS_ALGAE_MUD = ITEMS.register("phosphorus_algae_mud", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> POTASSIUM_ALGAE_MUD = ITEMS.register("potassium_algae_mud", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> HARMFUL_ALGAE_MUD = ITEMS.register("harmful_algae_mud", () -> new Item(new Item.Properties()));
    public static final DeferredItem<Item> PHOSPHORUS_ALGAE = simple("phosphorus_algae");
    public static final DeferredItem<Item> POTASSIUM_ALGAE = simple("potassium_algae");
    public static final DeferredItem<Item> ALGAE_FERTILIZER = simple("algae_fertilizer");
    public static final DeferredItem<Item> DRIED_ALGAE_POWDER = simple("dried_algae_powder");
    public static final DeferredItem<Item> PHOSPHORUS_ALGAE_FERTILIZER = simple("phosphorus_algae_fertilizer");
    public static final DeferredItem<Item> POTASSIUM_ALGAE_FERTILIZER = simple("potassium_algae_fertilizer");
    public static final DeferredItem<Item> PHOSPHORUS_ALGAE_MAT_FERTILIZER = simple("phosphorus_algae_mat_fertilizer");
    public static final DeferredItem<Item> POTASSIUM_ALGAE_MAT_FERTILIZER = simple("potassium_algae_mat_fertilizer");

    public static final DeferredItem<BlockItem> COMPOST_TOWER = ITEMS.register(
        "compost_tower", () -> new BlockItem(ModBlocks.COMPOST_TOWER.get(), new Item.Properties()));

    public static final DeferredItem<Item> CURED_COMPOST = simple("cured_compost");
    public static final DeferredItem<Item> FISH_COMPOST = simple("fish_compost");
    public static final DeferredItem<Item> FEATHER_COMPOST = simple("feather_compost");
    public static final DeferredItem<Item> MANURE_COMPOST = simple("manure_compost");
    public static final DeferredItem<Item> MIXED_COMPOST = simple("mixed_compost");
    public static final DeferredItem<Item> ROTTEN_COMPOST = simple("rotten_compost");

    public static final DeferredItem<SmokeBlockItem> RAT_BAIT_STATION = ITEMS.register(
        "rat_bait_station",
        () -> new SmokeBlockItem(ModBlocks.RAT_BAIT_STATION.get(), new Item.Properties(),
            "tooltip.vaporeora.rat_bait_station")
    );
    public static final DeferredItem<PoisonBaitItem> POISON_BAIT = ITEMS.register(
        "poison_bait",
        () -> new PoisonBaitItem(new Item.Properties(), "tooltip.vaporeora.poison_bait")
    );

    // Niter field chain. The field blocks themselves have no items; these are
    // the harvest, the optional livestock nitrogen source, and the two fluids.
    public static final DeferredItem<Item> NITER_SOIL = simple("niter_soil");
    public static final DeferredItem<NiterMixItem> NITER_MIX = ITEMS.register(
        "niter_mix",
        () -> new NiterMixItem(new Item.Properties())
    );
    public static final DeferredItem<Item> MANURE = simple("manure");

    // Animal husbandry: butchering byproducts. First batch only covers fat and offal;
    // blood, horn/hoof and sinew arrive with the butchering station.
    public static final DeferredItem<Item> ANIMAL_FAT = simple("animal_fat");
    public static final DeferredItem<Item> ANIMAL_OFFAL = simple("animal_offal");
    public static final DeferredItem<CommercialMilkItem> COMMERCIAL_MILK =
        ITEMS.register("commercial_milk", () -> new CommercialMilkItem(new Item.Properties()));

    public static final DeferredItem<BlockItem> STRAW_BEDDING = ITEMS.registerSimpleBlockItem(ModBlocks.STRAW_BEDDING);
    public static final DeferredItem<BlockItem> ANIMAL_TROUGH = ITEMS.registerSimpleBlockItem(ModBlocks.ANIMAL_TROUGH);
    public static final DeferredItem<BlockItem> ANIMAL_COLD_TROUGH = ITEMS.registerSimpleBlockItem(ModBlocks.ANIMAL_COLD_TROUGH);
    public static final DeferredItem<BlockItem> ANIMAL_AIR_DUCT = ITEMS.registerSimpleBlockItem(ModBlocks.ANIMAL_AIR_DUCT);

    /** Carried carcass. Contents live in {@link ModDataComponents#CARCASS_CONTENTS}. */
    public static final DeferredItem<CarcassItem> CARCASS = ITEMS.register(
        "carcass",
        () -> new CarcassItem(ModBlocks.CARCASS.get(), new Item.Properties().stacksTo(1))
    );

    public static final DeferredItem<SmokeBlockItem> BUTCHER_BLOCK = ITEMS.register(
        "butcher_block",
        () -> new SmokeBlockItem(ModBlocks.BUTCHER_BLOCK.get(), new Item.Properties(),
            "tooltip.vaporeora.butcher_block")
    );

    public static final DeferredItem<Item> URINE_BUCKET = ITEMS.register(
        "bucket/urine",
        () -> new BucketItem(ModFluids.URINE_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> BLOOD_BUCKET = ITEMS.register(
        "bucket/blood",
        () -> new BucketItem(ModFluids.BLOOD_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> REFINED_TALLOW_OIL_BUCKET = ITEMS.register(
        "bucket/refined_tallow_oil",
        () -> new BucketItem(ModFluids.REFINED_TALLOW_OIL_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> NITER_LIQUOR_BUCKET = ITEMS.register(
        "bucket/niter_liquor",
        () -> new BucketItem(ModFluids.NITER_LIQUOR_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    // Potassium fertilizer chain: wood ash -> crude potash -> potash, and
    // sylvite -> potassium brine -> potassium chloride.
    public static final DeferredItem<PotassiumItem> CRUDE_POTASH = ITEMS.register(
        "crude_potash",
        () -> new PotassiumItem(new Item.Properties(), "tooltip.vaporeora.crude_potash")
    );
    public static final DeferredItem<PotassiumItem> POTASH = ITEMS.register(
        "potash",
        () -> new PotassiumItem(new Item.Properties(), "tooltip.vaporeora.potash")
    );
    public static final DeferredItem<PotassiumItem> POTASSIUM_CHLORIDE = ITEMS.register(
        "potassium_chloride",
        () -> new PotassiumItem(new Item.Properties(), "tooltip.vaporeora.potassium_chloride")
    );
    public static final DeferredItem<Item> POTASSIUM_BRINE_BUCKET = ITEMS.register(
        "bucket/potassium_brine",
        () -> new BucketItem(ModFluids.POTASSIUM_BRINE_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> LIQUID_FERTILIZER_BUCKET = ITEMS.register(
        "bucket/liquid_fertilizer",
        () -> new BucketItem(ModFluids.LIQUID_FERTILIZER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> FISH_FERTILIZER_BUCKET = ITEMS.register(
        "bucket/fish_fertilizer",
        () -> new BucketItem(ModFluids.FISH_FERTILIZER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> FEATHER_FERTILIZER_BUCKET = ITEMS.register(
        "bucket/feather_fertilizer",
        () -> new BucketItem(ModFluids.FEATHER_FERTILIZER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> POTASSIUM_FERTILIZER_BUCKET = ITEMS.register(
        "bucket/potassium_fertilizer",
        () -> new BucketItem(ModFluids.POTASSIUM_FERTILIZER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> NITROGEN_SOLUTION_BUCKET = ITEMS.register(
        "bucket/nitrogen_solution",
        () -> new BucketItem(ModFluids.NITROGEN_SOLUTION_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> PHOSPHORUS_SOLUTION_BUCKET = ITEMS.register(
        "bucket/phosphorus_solution",
        () -> new BucketItem(ModFluids.PHOSPHORUS_SOLUTION_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> POTASSIUM_SOLUTION_BUCKET = ITEMS.register(
        "bucket/potassium_solution",
        () -> new BucketItem(ModFluids.POTASSIUM_SOLUTION_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    public static final DeferredItem<Item> IRON_ACETATE_SOLUTION_BUCKET = ITEMS.register(
        "bucket/iron_acetate_solution",
        () -> new BucketItem(ModFluids.IRON_ACETATE_SOLUTION_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    public static final DeferredItem<Item> ALGAE_LIQUOR_BUCKET = ITEMS.register(
        "bucket/algae_liquor",
        () -> new BucketItem(ModFluids.ALGAE_LIQUOR_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> MANURE_FERTILIZER_BUCKET = ITEMS.register(
        "bucket/manure_fertilizer",
        () -> new BucketItem(ModFluids.MANURE_FERTILIZER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> MIXED_FERTILIZER_BUCKET = ITEMS.register(
        "bucket/mixed_fertilizer",
        () -> new BucketItem(ModFluids.MIXED_FERTILIZER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> COLD_WATER_BUCKET = ITEMS.register(
        "bucket/cold_water",
        () -> new BucketItem(ModFluids.COLD_WATER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );
    public static final DeferredItem<Item> ICE_WATER_BUCKET = ITEMS.register(
        "bucket/ice_water",
        () -> new BucketItem(ModFluids.ICE_WATER_SOURCE.get(),
            new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1))
    );

    // Toxic fume protection. The clean mask is worn in the helmet slot; the
    // dirty variant is only an item waiting to be washed in a barrel.
    public static final DeferredItem<ClothMaskItem> CLOTH_MASK = ITEMS.register(
        "cloth_mask",
        () -> new ClothMaskItem(new Item.Properties().stacksTo(1).durability(120))
    );
    public static final DeferredItem<DirtyClothMaskItem> DIRTY_CLOTH_MASK = ITEMS.register(
        "dirty_cloth_mask",
        () -> new DirtyClothMaskItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<RespiratorItem> RESPIRATOR = ITEMS.register(
        "respirator",
        () -> new RespiratorItem(new Item.Properties().stacksTo(1).durability(RespiratorItem.DURABILITY))
    );
    public static final DeferredItem<GasCylinderItem> GAS_CYLINDER = ITEMS.register(
        "gas_cylinder",
        () -> new GasCylinderItem(new Item.Properties().stacksTo(1).durability(GasCylinderItem.DURABILITY))
    );

    // Medicine framework. Recipes are not added yet; these are creative-only
    // for testing until the recipe pass.
    public static final DeferredItem<MedicineItem> IRON_HYDROXIDE_ANTIDOTE = ITEMS.register(
        "iron_hydroxide_antidote",
        () -> new MedicineItem(MedicineType.IRON_HYDROXIDE, new Item.Properties().stacksTo(16))
    );
    public static final DeferredItem<MedicineItem> COUGH_SYRUP = ITEMS.register(
        "cough_syrup",
        () -> new MedicineItem(MedicineType.COUGH_SYRUP, new Item.Properties().stacksTo(16))
    );
    public static final DeferredItem<MedicineItem> ACTIVATED_CHARCOAL = ITEMS.register(
        "activated_charcoal",
        () -> new MedicineItem(MedicineType.ACTIVATED_CHARCOAL, new Item.Properties().stacksTo(16))
    );

    // Intermediate and product items. TFC already provides the powder items:
    // tfc:powder/tetrahedrite, tfc:powder/sphalerite, tfc:powder/bismuthinite,
    // tfc:powder/pyrite, tfc:powder/native_copper and tfc:powder/hematite.
    public static final DeferredItem<MetalCalcineItem> COPPER_CALCINE = ITEMS.register(
        "copper_calcine", () -> new MetalCalcineItem(new Item.Properties()));
    public static final DeferredItem<MetalCalcineItem> ZINC_CALCINE = ITEMS.register(
        "zinc_calcine", () -> new MetalCalcineItem(new Item.Properties()));
    public static final DeferredItem<MetalCalcineItem> IRON_CALCINE = ITEMS.register(
        "iron_calcine", () -> new MetalCalcineItem(new Item.Properties()));
    public static final DeferredItem<MetalCalcineItem> BISMUTH_CALCINE = ITEMS.register(
        "bismuth_calcine", () -> new MetalCalcineItem(new Item.Properties()));
    public static final DeferredItem<MetalCalcineItem> NICKEL_CALCINE = ITEMS.register(
        "nickel_calcine", () -> new MetalCalcineItem(new Item.Properties()));
    public static final DeferredItem<DearsenizedDustItem> DEARSENIZED_DUST = ITEMS.register(
        "dearsenized_dust", () -> new DearsenizedDustItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<SlagItem> IRON_SLAG = ITEMS.register(
        "iron_slag", () -> new SlagItem(new Item.Properties(),
            "tooltip.vaporeora.iron_slag", net.minecraft.ChatFormatting.GRAY));
    public static final DeferredItem<SlagItem> ARSENIC_SLAG = ITEMS.register(
        "arsenic_slag", () -> new SlagItem(new Item.Properties(),
            "tooltip.vaporeora.arsenic_slag", net.minecraft.ChatFormatting.DARK_GREEN));
    public static final DeferredItem<TooltipItem> COPPER_MATTE = ITEMS.register(
        "copper_matte", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.copper_matte", net.minecraft.ChatFormatting.GOLD));
    public static final DeferredItem<TooltipItem> NICKEL_MATTE = ITEMS.register(
        "nickel_matte", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.nickel_matte", net.minecraft.ChatFormatting.GOLD));
    public static final DeferredItem<TooltipItem> COPPER_OXIDE_POWDER = ITEMS.register(
        "powder/copper_oxide", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.copper_oxide", net.minecraft.ChatFormatting.GRAY));
    public static final DeferredItem<TooltipItem> BISMITE_POWDER = ITEMS.register(
        "powder/bismite", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.powder.bismite", net.minecraft.ChatFormatting.GRAY));
    public static final DeferredItem<TooltipItem> ZINC_BLOOM_POWDER = ITEMS.register(
        "powder/zinc_bloom", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.powder.zinc_bloom", net.minecraft.ChatFormatting.GRAY));

    // Sponge metals: one item melts back into 100 mB of the matching TFC metal
    // in a crucible. Iron keeps using tfc:raw_iron_bloom instead.
    public static final DeferredItem<TooltipItem> SPONGE_COPPER = ITEMS.register(
        "sponge_copper", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.sponge_metal", net.minecraft.ChatFormatting.GOLD));
    public static final DeferredItem<TooltipItem> SPONGE_BISMUTH = ITEMS.register(
        "sponge_bismuth", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.sponge_metal", net.minecraft.ChatFormatting.GOLD));
    public static final DeferredItem<TooltipItem> SPONGE_ZINC = ITEMS.register(
        "sponge_zinc", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.sponge_metal", net.minecraft.ChatFormatting.GOLD));
    public static final DeferredItem<TooltipItem> SPONGE_TIN = ITEMS.register(
        "sponge_tin", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.sponge_metal", net.minecraft.ChatFormatting.GOLD));
    public static final DeferredItem<TooltipItem> SPONGE_NICKEL = ITEMS.register(
        "sponge_nickel", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.sponge_metal", net.minecraft.ChatFormatting.GOLD));

    // Kiln chain: small micelle -> large micelle -> kiln briquette -> kiln fragment.
    public static final DeferredItem<Item> COPPER_MICELLE = simple("micelle/copper");
    public static final DeferredItem<Item> COPPER_SULFIDE_MICELLE = simple("micelle/copper_sulfide");
    public static final DeferredItem<Item> COPPER_SULFIDE_LARGE_MICELLE = simple("large_micelle/copper_sulfide");
    public static final DeferredItem<Item> COPPER_SULFIDE_KILN_BRIQUETTE = simple("kiln_briquette/copper_sulfide");
    public static final DeferredItem<Item> IRON_MICELLE = simple("micelle/iron");
    public static final DeferredItem<Item> TIN_MICELLE = simple("micelle/tin");
    public static final DeferredItem<Item> BISMUTH_MICELLE = simple("micelle/bismuth");
    public static final DeferredItem<Item> BISMUTH_SULFIDE_MICELLE = simple("micelle/bismuth_sulfide");
    public static final DeferredItem<Item> BISMUTH_SULFIDE_LARGE_MICELLE = simple("large_micelle/bismuth_sulfide");
    public static final DeferredItem<Item> BISMUTH_SULFIDE_KILN_BRIQUETTE = simple("kiln_briquette/bismuth_sulfide");
    public static final DeferredItem<Item> ZINC_MICELLE = simple("micelle/zinc");
    public static final DeferredItem<Item> ZINC_SULFIDE_MICELLE = simple("micelle/zinc_sulfide");
    public static final DeferredItem<Item> ZINC_SULFIDE_LARGE_MICELLE = simple("large_micelle/zinc_sulfide");
    public static final DeferredItem<Item> ZINC_SULFIDE_KILN_BRIQUETTE = simple("kiln_briquette/zinc_sulfide");
    public static final DeferredItem<Item> NICKEL_MICELLE = simple("micelle/nickel");
    public static final DeferredItem<Item> NICKEL_COMPOSITE_MICELLE = simple("micelle/nickel_composite");
    public static final DeferredItem<Item> NICKEL_COMPOSITE_LARGE_MICELLE = simple("large_micelle/nickel_composite");
    public static final DeferredItem<Item> NICKEL_COMPOSITE_KILN_BRIQUETTE = simple("kiln_briquette/nickel_composite");

    public static final DeferredItem<Item> COPPER_LARGE_MICELLE = simple("large_micelle/copper");
    public static final DeferredItem<Item> IRON_LARGE_MICELLE = simple("large_micelle/iron");
    public static final DeferredItem<Item> TIN_LARGE_MICELLE = simple("large_micelle/tin");
    public static final DeferredItem<Item> BISMUTH_LARGE_MICELLE = simple("large_micelle/bismuth");
    public static final DeferredItem<Item> ZINC_LARGE_MICELLE = simple("large_micelle/zinc");
    public static final DeferredItem<Item> NICKEL_LARGE_MICELLE = simple("large_micelle/nickel");

    public static final DeferredItem<Item> COPPER_KILN_BRIQUETTE = simple("kiln_briquette/copper");
    public static final DeferredItem<Item> IRON_KILN_BRIQUETTE = simple("kiln_briquette/iron");
    public static final DeferredItem<Item> TIN_KILN_BRIQUETTE = simple("kiln_briquette/tin");
    public static final DeferredItem<Item> BISMUTH_KILN_BRIQUETTE = simple("kiln_briquette/bismuth");
    public static final DeferredItem<Item> ZINC_KILN_BRIQUETTE = simple("kiln_briquette/zinc");
    public static final DeferredItem<Item> NICKEL_KILN_BRIQUETTE = simple("kiln_briquette/nickel");

    public static final DeferredItem<Item> COPPER_KILN_FRAGMENT = simple("kiln_fragment/copper");
    public static final DeferredItem<Item> IRON_KILN_FRAGMENT = simple("kiln_fragment/iron");
    public static final DeferredItem<Item> TIN_KILN_FRAGMENT = simple("kiln_fragment/tin");
    public static final DeferredItem<Item> BISMUTH_KILN_FRAGMENT = simple("kiln_fragment/bismuth");
    public static final DeferredItem<Item> ZINC_KILN_FRAGMENT = simple("kiln_fragment/zinc");
    public static final DeferredItem<Item> NICKEL_KILN_FRAGMENT = simple("kiln_fragment/nickel");

    public static final DeferredItem<TooltipItem> NICKEL_OXIDE_POWDER = ITEMS.register(
        "powder/nickel_oxide", () -> new TooltipItem(new Item.Properties(),
            "tooltip.vaporeora.nickel_oxide", net.minecraft.ChatFormatting.GRAY));
    public static final DeferredItem<Item> LEAD_OXIDE_POWDER = simple("powder/lead_oxide");

    public static final List<DeferredItem<Item>> KILN_MAIN_ITEMS = List.of(
        COPPER_MICELLE, IRON_MICELLE, TIN_MICELLE, BISMUTH_MICELLE, ZINC_MICELLE, NICKEL_MICELLE,
        COPPER_SULFIDE_MICELLE, BISMUTH_SULFIDE_MICELLE, ZINC_SULFIDE_MICELLE, NICKEL_COMPOSITE_MICELLE,
        COPPER_LARGE_MICELLE, IRON_LARGE_MICELLE, TIN_LARGE_MICELLE, BISMUTH_LARGE_MICELLE, ZINC_LARGE_MICELLE, NICKEL_LARGE_MICELLE,
        COPPER_SULFIDE_LARGE_MICELLE, BISMUTH_SULFIDE_LARGE_MICELLE, ZINC_SULFIDE_LARGE_MICELLE, NICKEL_COMPOSITE_LARGE_MICELLE,
        COPPER_KILN_BRIQUETTE, IRON_KILN_BRIQUETTE, TIN_KILN_BRIQUETTE, BISMUTH_KILN_BRIQUETTE, ZINC_KILN_BRIQUETTE, NICKEL_KILN_BRIQUETTE,
        COPPER_SULFIDE_KILN_BRIQUETTE, BISMUTH_SULFIDE_KILN_BRIQUETTE, ZINC_SULFIDE_KILN_BRIQUETTE, NICKEL_COMPOSITE_KILN_BRIQUETTE,
        COPPER_KILN_FRAGMENT, IRON_KILN_FRAGMENT, TIN_KILN_FRAGMENT, BISMUTH_KILN_FRAGMENT, ZINC_KILN_FRAGMENT, NICKEL_KILN_FRAGMENT
    );

    // One item per tier, like TFC's support item: top/bottom face -> decorative
    // pillar, side face -> functional horizontal beam.
    public static final DeferredItem<MineSupportItem> COPPER_SUPPORT = ITEMS.register(
        "copper_support",
        () -> new MineSupportItem(ModBlocks.COPPER_SUPPORT_PILLAR.get(), ModBlocks.COPPER_SUPPORT_BEAM.get(),
            MineSupportTier.COPPER, new Item.Properties(), Direction.DOWN)
    );
    public static final DeferredItem<MineSupportItem> STEEL_SUPPORT = ITEMS.register(
        "steel_support",
        () -> new MineSupportItem(ModBlocks.STEEL_SUPPORT_PILLAR.get(), ModBlocks.STEEL_SUPPORT_BEAM.get(),
            MineSupportTier.STEEL, new Item.Properties(), Direction.DOWN)
    );
    public static final DeferredItem<MineSupportItem> REINFORCED_CONCRETE_SUPPORT = ITEMS.register(
        "reinforced_concrete_support",
        () -> new MineSupportItem(ModBlocks.REINFORCED_CONCRETE_SUPPORT_PILLAR.get(), ModBlocks.REINFORCED_CONCRETE_SUPPORT_BEAM.get(),
            MineSupportTier.REINFORCED_CONCRETE, new Item.Properties(), Direction.DOWN)
    );

    // Quality-of-life containers. Recipes are intentionally not added yet;
    // all three are creative-only until the interaction and balance pass.
    public static final DeferredItem<BagItem> ORE_BAG = ITEMS.register(
        "ore_bag",
        () -> new BagItem(BagType.ORE, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<BagItem> SEED_BAG = ITEMS.register(
        "seed_bag",
        () -> new BagItem(BagType.SEED, new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<ThermosItem> THERMOS = ITEMS.register(
        "thermos",
        () -> new ThermosItem(new Item.Properties().stacksTo(1))
    );
    public static final DeferredItem<WovenBackpackItem> WOVEN_BACKPACK = ITEMS.register(
        "woven_backpack",
        () -> new WovenBackpackItem(new Item.Properties().stacksTo(1))
    );

    // Fishing nets: wood is crafted directly; each tool metal has a forged
    // head and a finished net.
    public static final DeferredItem<FishingNetItem> WOODEN_FISHING_NET = ITEMS.register(
        FishingNetMaterial.WOOD.id(),
        () -> new FishingNetItem(FishingNetMaterial.WOOD, new Item.Properties())
    );

    public static final Map<Metal, DeferredItem<FishingNetHeadItem>> FISHING_NET_HEADS = new EnumMap<>(Metal.class);
    public static final Map<Metal, DeferredItem<FishingNetItem>> METAL_FISHING_NETS = new EnumMap<>(Metal.class);

    static
    {
        for (Metal metal : FishingNetMaterial.TOOL_METALS)
        {
            FISHING_NET_HEADS.put(metal, ITEMS.register(
                FishingNetMaterial.of(metal).headId(),
                () -> new FishingNetHeadItem(new Item.Properties())
            ));
            METAL_FISHING_NETS.put(metal, ITEMS.register(
                FishingNetMaterial.of(metal).id(),
                () -> new FishingNetItem(FishingNetMaterial.of(metal), new Item.Properties())
            ));
        }
    }

    // Powered tools: v1 burns wood tar. Their speed comes from the item, not
    // from the enchantment system (TFC tools have no enchantable component).
    public static final DeferredItem<Item> JACKHAMMER_HEAD = ITEMS.register(
        "jackhammer_head",
        () -> new Item(new Item.Properties())
    );
    public static final DeferredItem<Item> CHAINSAW_HEAD = ITEMS.register(
        "chainsaw_head",
        () -> new Item(new Item.Properties())
    );
    public static final DeferredItem<HeadlessToolItem> HEADLESS_JACKHAMMER = ITEMS.register(
        "headless_jackhammer",
        () -> new HeadlessToolItem(new Item.Properties().stacksTo(1), "tooltip.vaporeora.headless_jackhammer")
    );
    public static final DeferredItem<HeadlessToolItem> HEADLESS_CHAINSAW = ITEMS.register(
        "headless_chainsaw",
        () -> new HeadlessToolItem(new Item.Properties().stacksTo(1), "tooltip.vaporeora.headless_chainsaw")
    );
    public static final DeferredItem<JackhammerItem> JACKHAMMER = ITEMS.register(
        "jackhammer",
        () -> new JackhammerItem(new Item.Properties()
            .attributes(ToolItem.productAttributes(TFCTiers.RED_STEEL, 0.75f, -2.8f)))
    );
    public static final DeferredItem<ChainsawItem> CHAINSAW = ITEMS.register(
        "chainsaw",
        () -> new ChainsawItem(new Item.Properties()
            .attributes(ToolItem.productAttributes(TFCTiers.RED_STEEL, 1.5f, -3.1f)))
    );

    public static DeferredItem<MineSupportItem> supportItem(MineSupportTier tier)
    {
        return switch (tier)
        {
            case WOOD -> throw new IllegalArgumentException("Vanilla wood supports use the TFC support item tag");
            case COPPER -> COPPER_SUPPORT;
            case STEEL -> STEEL_SUPPORT;
            case REINFORCED_CONCRETE -> REINFORCED_CONCRETE_SUPPORT;
        };
    }

    private static DeferredItem<Item> simple(String name)
    {
        return ITEMS.registerSimpleItem(name, new Item.Properties());
    }

    private ModItems() {}
}
