package com.vaporeora.vaporeoramod;

import com.vaporeora.vaporeoramod.content.trade.TradeLimitCalculator;

import java.util.List;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config
{
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    // Roasting furnace
    public static final ModConfigSpec.DoubleValue ROASTING_FURNACE_HAZARD_RADIUS = BUILDER
            .comment("Radius in blocks around an active roasting furnace that applies its hazard effect.")
            .defineInRange("roastingFurnaceHazardRadius", 5.0, 0.0, 32.0);

    public static final ModConfigSpec.IntValue ROASTING_FURNACE_HAZARD_DELAY_TICKS = BUILDER
            .comment("Ticks a player must stay near an active roasting furnace before the hazard effect starts.")
            .defineInRange("roastingFurnaceHazardDelayTicks", 300, 0, 12000);

    public static final ModConfigSpec.IntValue ROASTING_FURNACE_HAZARD_DURATION_TICKS = BUILDER
            .comment("Duration in ticks of the hazard effect applied by a roasting furnace.")
            .defineInRange("roastingFurnaceHazardDurationTicks", 200, 0, 12000);

    public static final ModConfigSpec.BooleanValue ROASTING_FURNACE_HAZARD_AFFECTS_CREATIVE = BUILDER
            .comment("Whether the roasting furnace hazard also affects creative-mode players. Useful for testing.")
            .define("roastingFurnaceHazardAffectsCreative", false);

    public static final ModConfigSpec.IntValue ROASTING_FURNACE_HAZARD_DECAY_PER_SECOND = BUILDER
            .comment("How many exposure points a toxin dose loses per second in fresh air.")
            .defineInRange("roastingFurnaceHazardDecayPerSecond", 4, 0, 100);

    // Smoke exhaust network
    public static final ModConfigSpec.IntValue ROASTING_GAS_PER_ROAST = BUILDER
            .comment("Toxic gas injected into an attached smoke pipe network per finished roasting item.")
            .defineInRange("roastingGasPerRoast", 200, 0, 10000);

    public static final ModConfigSpec.IntValue SMOKE_VENT_RELEASE_PER_SECOND = BUILDER
            .comment("Gas units a smoke vent releases per second. 200 per roast at 20/s gives a 10 second plume.")
            .defineInRange("smokeVentReleasePerSecond", 20, 1, 1000);

    public static final ModConfigSpec.IntValue SMOKE_VENT_BUFFER = BUILDER
            .comment("Maximum gas a smoke vent can store. Excess gas is vented and lost.")
            .defineInRange("smokeVentBuffer", 2000, 20, 100000);

    public static final ModConfigSpec.DoubleValue SMOKE_VENT_HAZARD_RADIUS = BUILDER
            .comment("Radius of the toxic cloud around an active smoke vent. A vent about 6 blocks above the ground keeps ground-level players out at the default 4.0.")
            .defineInRange("smokeVentHazardRadius", 4.0, 0.0, 32.0);

    public static final ModConfigSpec.IntValue SMOKE_PIPE_MAX_SCAN = BUILDER
            .comment("Maximum pipe/vent/chamber blocks scanned from a furnace when looking for outlets.")
            .defineInRange("smokePipeMaxScan", 256, 1, 4096);

    public static final ModConfigSpec.BooleanValue SMOKE_NETWORK_REQUIRES_CHAMBER = BUILDER
            .comment("Whether a valid exhaust network must contain at least one dust settling chamber. When true, a furnace without a chamber keeps its local toxic cloud.")
            .define("smokeNetworkRequiresChamber", true);

    public static final ModConfigSpec.IntValue SMOKE_DUST_CHAMBER_CAPACITY = BUILDER
            .comment("Dust a settling chamber can hold before it must be cleaned.")
            .defineInRange("smokeDustChamberCapacity", 64, 1, 100000);

    public static final ModConfigSpec.IntValue SMOKE_DUST_CLEANING_DOSE = BUILDER
            .comment("Exposure points released when a player empties a settling chamber or ash can. With 20 points per unprotected second, 100 is about 5 seconds. Split across the stored dust kinds.")
            .defineInRange("smokeDustCleaningDose", 100, 0, 1000);

    public static final ModConfigSpec.IntValue ASH_CAN_CAPACITY = BUILDER
            .comment("Dust units a large ash can holds. The default 2048 is about 256 roasts at 8 dust each.")
            .defineInRange("ashCanCapacity", 2048, 64, 65536);

    public static final ModConfigSpec.IntValue ASH_CAN_TRANSFER_PER_SECOND = BUILDER
            .comment("Dust units an ash can pulls from each adjacent settling chamber per second.")
            .defineInRange("ashCanTransferPerSecond", 64, 1, 4096);

    public static final ModConfigSpec.DoubleValue ASH_CAN_AIR_RADIUS = BUILDER
            .comment("Radius around an ash can where stored dust affects players. 0 disables the breath penalty.")
            .defineInRange("ashCanAirRadius", 5.0, 0.0, 32.0);

    public static final ModConfigSpec.DoubleValue ASH_CAN_MAX_BREATH_PENALTY = BUILDER
            .comment("Fraction of maximum breath removed while standing near a completely full ash can. 0.5 = at most half the breath meter.")
            .defineInRange("ashCanMaxBreathPenalty", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue ASH_CAN_RECOVERY_AT_FULL = BUILDER
            .comment("Breath recovery multiplier near a completely full ash can. 0.25 = recovery is four times slower.")
            .defineInRange("ashCanRecoveryAtFull", 0.25, 0.0, 1.0);

    // Dust separation: de-arsenic roast in the roasting furnace
    public static final ModConfigSpec.IntValue DEARSENIC_BATCH = BUILDER
            .comment("Dust units processed per de-arsenic cycle. The input NBT batch is reduced by this amount each cycle.")
            .defineInRange("dearsenicBatch", 64, 1, 2048);

    public static final ModConfigSpec.IntValue DEARSENIC_TIME_PER_BATCH = BUILDER
            .comment("Ticks per de-arsenic cycle (one batch).")
            .defineInRange("dearsenicTimePerBatch", 200, 20, 12000);

    public static final ModConfigSpec.DoubleValue DEARSENIC_ARSENIC_RECOVERY_HOT = BUILDER
            .comment("Fraction of arsenic driven off with hot air (air tier 1). 0.60 = 60% removed, 40% stays in the residue.")
            .defineInRange("dearsenicArsenicRecoveryHot", 0.60, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue DEARSENIC_ARSENIC_RECOVERY_HIGH = BUILDER
            .comment("Fraction of arsenic driven off with high-temperature air (air tier 2).")
            .defineInRange("dearsenicArsenicRecoveryHigh", 0.85, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue DEARSENIC_ZINC_LOSS = BUILDER
            .comment("Fraction of zinc carried into the arsenic fume and lost during the de-arsenic roast.")
            .defineInRange("dearsenicZincLoss", 0.05, 0.0, 1.0);

    public static final ModConfigSpec.IntValue DEARSENIC_GAS_PER_ARSENIC = BUILDER
            .comment("Toxic gas units injected into the smoke network per unit of arsenic driven off.")
            .defineInRange("dearsenicGasPerArsenic", 10, 1, 1000);

    // Dust separation: leaching vat
    public static final ModConfigSpec.IntValue LEACHING_BATCH = BUILDER
            .comment("Dearsenized dust units processed per leaching cycle.")
            .defineInRange("leachingBatch", 64, 1, 2048);

    public static final ModConfigSpec.IntValue LEACHING_TIME_PER_BATCH = BUILDER
            .comment("Ticks per leaching cycle.")
            .defineInRange("leachingTimePerBatch", 200, 20, 12000);

    public static final ModConfigSpec.IntValue LEACHING_WATER_PER_BATCH = BUILDER
            .comment("Water in mB consumed per leaching cycle.")
            .defineInRange("leachingWaterPerBatch", 1000, 0, 100000);

    public static final ModConfigSpec.IntValue LEACHING_WATER_TANK = BUILDER
            .comment("Water tank capacity of the leaching vat, in mB.")
            .defineInRange("leachingWaterTank", 4000, 100, 100000);

    public static final ModConfigSpec.DoubleValue LEACHING_ZINC_RECOVERY = BUILDER
            .comment("Fraction of zinc in the dearsenized dust that reports to molten zinc.")
            .defineInRange("leachingZincRecovery", 0.85, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue LEACHING_IRON_RECOVERY = BUILDER
            .comment("Fraction of iron that reports to the iron slag output.")
            .defineInRange("leachingIronRecovery", 0.90, 0.0, 1.0);

    public static final ModConfigSpec.IntValue LEACHING_ZINC_TANK = BUILDER
            .comment("Molten zinc tank capacity of the leaching vat, in mB. Excess zinc is destroyed.")
            .defineInRange("leachingZincTank", 500, 10, 10000);

    public static final ModConfigSpec.IntValue LEACHING_ZINC_MB_PER_UNIT = BUILDER
            .comment("Molten zinc mB produced per unit of zinc recovered. 10 mB matches the existing zinc bloom heating recipe.")
            .defineInRange("leachingZincMbPerUnit", 10, 1, 1000);

    public static final ModConfigSpec.IntValue LEACHING_ZINC_PUSH_PER_SECOND = BUILDER
            .comment("Molten zinc mB pushed into an adjacent TFC crucible per second.")
            .defineInRange("leachingZincPushPerSecond", 20, 1, 1000);

    public static final ModConfigSpec.IntValue LEACHING_ZINC_DEGRADE_DELAY_SECONDS = BUILDER
            .comment("Seconds the vat's molten zinc can sit unchanged before it starts degrading to low-yield zinc bloom.")
            .defineInRange("leachingZincDegradeDelaySeconds", 60, 5, 3600);

    public static final ModConfigSpec.IntValue LEACHING_ZINC_DEGRADE_INTERVAL_SECONDS = BUILDER
            .comment("Seconds between degradation steps once the delay has passed.")
            .defineInRange("leachingZincDegradeIntervalSeconds", 30, 1, 3600);

    public static final ModConfigSpec.DoubleValue LEACHING_ZINC_DEGRADE_FRACTION = BUILDER
            .comment("Fraction of the vat's molten zinc converted per degradation step.")
            .defineInRange("leachingZincDegradeFraction", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.IntValue LEACHING_DEGRADED_MB_PER_BLOOM = BUILDER
            .comment("Molten zinc mB consumed per zinc bloom powder when degrading. 20 mB is a 50% loss versus the normal 10 mB.")
            .defineInRange("leachingDegradedMbPerBloom", 20, 1, 1000);

    // Metal condenser
    public static final ModConfigSpec.IntValue METAL_CONDENSER_POUR_TICKS_PER_MB = BUILDER
            .comment("Ticks between pouring 1 mB from the crucible into a mold. 2 matches the TFC mold table.")
            .defineInRange("metalCondenserPourTicksPerMb", 2, 1, 100);

    public static final ModConfigSpec.IntValue METAL_CONDENSER_AUTO_OUTPUT_TICKS = BUILDER
            .comment("Ticks between attempts to push finished castings into the container below.")
            .defineInRange("metalCondenserAutoOutputTicks", 10, 1, 200);

    public static final ModConfigSpec.IntValue METAL_CONDENSER_GRAPHITE_MAX_TEMPERATURE = BUILDER
            .comment("Temperature cap for the graphite thermal plate. It never melts, but its temperature is clamped here.")
            .defineInRange("metalCondenserGraphiteMaxTemperature", 2000, 100, 5000);

    public static final ModConfigSpec.DoubleValue METAL_CONDENSER_SUBSTRATE_WARNING_FRACTION = BUILDER
            .comment("Fraction of a thermal plate's melting point where the temperature bar and smoke warning start.")
            .defineInRange("metalCondenserSubstrateWarningFraction", 0.8, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue METAL_CONDENSER_SUBSTRATE_HEAT_MARGIN = BUILDER
            .comment("How many degrees above the poured metal's melting point the thermal plate is heated toward. 0 matches the design table; higher values make plates melt sooner.")
            .defineInRange("metalCondenserSubstrateHeatMargin", 0.0, 0.0, 200.0);

    public static final ModConfigSpec.IntValue METAL_CONDENSER_COOLANT_TANK = BUILDER
            .comment("Capacity of the metal condenser coolant input and output tanks (mB).")
            .defineInRange("metalCondenserCoolantTank", 4000, 1000, 16000);

    public static final ModConfigSpec.IntValue METAL_CONDENSER_COOLANT_FLOW_PER_TICK = BUILDER
            .comment("Coolant consumed per tick while cooling the thermal plate (mB). Default 1 keeps a 4000 mB tank running for about 200 seconds of continuous cooling.")
            .defineInRange("metalCondenserCoolantFlowPerTick", 1, 1, 100);

    public static final ModConfigSpec.DoubleValue METAL_CONDENSER_WATER_COOLING = BUILDER
            .comment("Cooling strength of plain water per mB (TFC heat capacity units). Weak; use cold/ice water for hot batches. Calibrated for the default 1 mB/t flow.")
            .defineInRange("metalCondenserWaterCooling", 0.004, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue METAL_CONDENSER_COLD_WATER_COOLING = BUILDER
            .comment("Cooling strength of cold water per mB. Calibrated for the default 1 mB/t flow.")
            .defineInRange("metalCondenserColdWaterCooling", 0.02, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue METAL_CONDENSER_ICE_WATER_COOLING = BUILDER
            .comment("Cooling strength of ice water per mB. Calibrated for the default 1 mB/t flow.")
            .defineInRange("metalCondenserIceWaterCooling", 0.035, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue METAL_CONDENSER_COOLANT_MIN_PLATE_TEMPERATURE = BUILDER
            .comment("The thermal plate stops consuming coolant below this temperature (°C). Prevents ice water from draining forever at TFC's 0°C floor.")
            .defineInRange("metalCondenserCoolantMinPlateTemperature", 20.0, 0.0, 200.0);

    public static final ModConfigSpec.DoubleValue CLOTH_MASK_PROTECTION = BUILDER
            .comment("Fraction of fume exposure blocked by a clean cloth mask. 0.75 = 75% less. Arsenic is only partly filtered.")
            .defineInRange("clothMaskProtection", 0.75, 0.0, 1.0);

    // Chronic poisoning
    public static final ModConfigSpec.BooleanValue CHRONIC_POISONING_ENABLED = BUILDER
            .comment("Whether repeated exposure can develop chronic poisoning. Disable for a purely acute-hazard game.")
            .define("chronicPoisoningEnabled", true);

    public static final ModConfigSpec.IntValue CHRONIC_STAGE_1_POINTS = BUILDER
            .comment("Chronic exposure points needed for stage I.")
            .defineInRange("chronicStage1Points", 3, 1, 100);

    public static final ModConfigSpec.IntValue CHRONIC_STAGE_2_POINTS = BUILDER
            .comment("Chronic exposure points needed for stage II.")
            .defineInRange("chronicStage2Points", 6, 2, 200);

    public static final ModConfigSpec.IntValue CHRONIC_STAGE_3_POINTS = BUILDER
            .comment("Chronic exposure points needed for stage III.")
            .defineInRange("chronicStage3Points", 9, 3, 300);

    public static final ModConfigSpec.IntValue CHRONIC_NATURAL_HEAL_DAYS = BUILDER
            .comment("TFC calendar days without exposure needed for one point of natural chronic recovery.")
            .defineInRange("chronicNaturalHealDays", 5, 1, 100);

    public static final ModConfigSpec.DoubleValue DISEASE_HEALING_MULTIPLIER = BUILDER
            .comment("Multiplier applied to all healing while the player has any acute or chronic poisoning. 0.25 = 75% slower healing.")
            .defineInRange("diseaseHealingMultiplier", 0.25, 0.0, 1.0);

    // Charcoal kiln (3x3x2 multiblock)
    public static final ModConfigSpec.IntValue CHARCOAL_KILN_CAPACITY = BUILDER
            .comment("Maximum logs the charcoal kiln can hold. Default 72 (9 slots x 8).")
            .defineInRange("charcoalKilnCapacity", 72, 9, 72);

    public static final ModConfigSpec.IntValue CHARCOAL_KILN_BURN_TICKS = BUILDER
            .comment("Ticks to burn a full capacity batch. Default 9600 = 8 minutes for 72 logs.")
            .defineInRange("charcoalKilnBurnTicks", 9600, 200, 24000);

    public static final ModConfigSpec.DoubleValue CHARCOAL_KILN_FIRE_BRICK_SPEED_MULTIPLIER = BUILDER
            .comment("Speed multiplier when the 3x3x2 shell is mostly TFC fire bricks. 1.5 = 50% faster than vanilla bricks. Applied when the kiln is ignited.")
            .defineInRange("charcoalKilnFireBrickSpeedMultiplier", 1.5, 1.0, 4.0);

    public static final ModConfigSpec.DoubleValue CHARCOAL_KILN_CHARCOAL_CHANCE = BUILDER
            .comment("Chance for a converted log to produce a full charcoal.")
            .defineInRange("charcoalKilnCharcoalChance", 0.65, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CHARCOAL_KILN_SMALL_CHARCOAL_CHANCE = BUILDER
            .comment("Chance for a converted log to produce a small charcoal.")
            .defineInRange("charcoalKilnSmallCharcoalChance", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CHARCOAL_KILN_ASH_CHANCE = BUILDER
            .comment("Chance for a converted log to produce wood ash. The three chances should add up to 1.")
            .defineInRange("charcoalKilnAshChance", 0.10, 0.0, 1.0);

    public static final ModConfigSpec.IntValue CHARCOAL_KILN_TAR_PER_LOG = BUILDER
            .comment("Wood tar produced per converted log, in mB. High by design; the kiln output halves while tar is blocked.")
            .defineInRange("charcoalKilnTarPerLog", 60, 0, 1000);

    public static final ModConfigSpec.IntValue CHARCOAL_KILN_TAR_BUFFER = BUILDER
            .comment("Internal tar buffer in mB. When full, the kiln is blocked and converted logs only have a 50% chance to produce an item. Tar never spills into the world automatically.")
            .defineInRange("charcoalKilnTarBuffer", 2000, 100, 10000);

    // Mechanical hammer
    public static final ModConfigSpec.DoubleValue MECHANICAL_HAMMER_MIN_RPM = BUILDER
            .comment("Minimum rotation speed (RPM) required for the mechanical hammer to work.")
            .defineInRange("mechanicalHammerMinRpm", 10.0, 1.0, 30.0);

    public static final ModConfigSpec.DoubleValue MECHANICAL_HAMMER_HEAT_MODIFIER = BUILDER
            .comment("How quickly the mechanical hammer heats workpieces. Higher values heat faster.")
            .defineInRange("mechanicalHammerHeatModifier", 4.0, 1.0, 20.0);

    public static final ModConfigSpec.DoubleValue MECHANICAL_HAMMER_STRIKE_INTERVAL_FACTOR = BUILDER
            .comment("Multiplier for the time between hammer strikes. 1.0 matches TFC's trip hammer timing.")
            .defineInRange("mechanicalHammerStrikeIntervalFactor", 1.0, 0.2, 5.0);

    public static final ModConfigSpec.IntValue MECHANICAL_HAMMER_WELD_STRIKES = BUILDER
            .comment("Number of strikes required to complete an automatic weld.")
            .defineInRange("mechanicalHammerWeldStrikes", 3, 1, 10);

    // Deep-air / hypoxia system
    public static final ModConfigSpec.BooleanValue OXYGEN_ENABLED = BUILDER
            .comment("Master switch for the deep-air (hypoxia) system.")
            .define("oxygenEnabled", true);

    public static final ModConfigSpec.IntValue BREATH_MAX = BUILDER
            .comment("Maximum personal breath reserve. 1200 units is about 60 seconds at a drain of 20/s.")
            .defineInRange("breathMax", 1200, 100, 10000);

    public static final ModConfigSpec.DoubleValue OXYGEN_RECOVERY_PER_SECOND = BUILDER
            .comment("Breath units recovered per second in fresh air or near a working ventilation vent.")
            .defineInRange("oxygenRecoveryPerSecond", 60.0, 1.0, 1000.0);

    public static final ModConfigSpec.IntValue OXYGEN_THIN_START_Y = BUILDER
            .comment("Air starts becoming thin below this Y. TFC sea level is 63; y=30 keeps early surface iron mostly safe.")
            .defineInRange("oxygenThinStartY", 30, -64, 320);

    public static final ModConfigSpec.IntValue OXYGEN_LOW_START_Y = BUILDER
            .comment("Low-oxygen band starts below this Y.")
            .defineInRange("oxygenLowStartY", 0, -64, 320);

    public static final ModConfigSpec.IntValue OXYGEN_ANOXIC_START_Y = BUILDER
            .comment("Anoxic (no-breathable-air) band starts below this Y.")
            .defineInRange("oxygenAnoxicStartY", -25, -64, 320);

    public static final ModConfigSpec.DoubleValue OXYGEN_THIN_DRAIN_PER_SECOND = BUILDER
            .comment("Breath units drained per second at the top of the thin band.")
            .defineInRange("oxygenThinDrainPerSecond", 6.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_LOW_DRAIN_PER_SECOND = BUILDER
            .comment("Breath units drained per second at the top of the low-oxygen band.")
            .defineInRange("oxygenLowDrainPerSecond", 12.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_ANOXIC_DRAIN_PER_SECOND = BUILDER
            .comment("Breath units drained per second in the anoxic band.")
            .defineInRange("oxygenAnoxicDrainPerSecond", 30.0, 0.0, 1000.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_ENCLOSURE_ENABLED = BUILDER
            .comment("Whether a 5x5x5 air sample modifies the drain rate. Open caves are slightly better, tight dead ends worse.")
            .define("oxygenEnclosureEnabled", true);

    public static final ModConfigSpec.IntValue OXYGEN_ENCLOSURE_RADIUS = BUILDER
            .comment("Radius of the cube used to measure how open the player's space is. 2 = 5x5x5.")
            .defineInRange("oxygenEnclosureRadius", 2, 1, 4);

    public static final ModConfigSpec.DoubleValue OXYGEN_ENCLOSURE_OPEN_RATIO = BUILDER
            .comment("Air fraction at or above this counts as an open cavern (lower drain).")
            .defineInRange("oxygenEnclosureOpenRatio", 0.70, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_ENCLOSURE_CRAMPED_RATIO = BUILDER
            .comment("Air fraction at or below this counts as a cramped tunnel (higher drain).")
            .defineInRange("oxygenEnclosureCrampedRatio", 0.30, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_ENCLOSURE_OPEN_MULTIPLIER = BUILDER
            .comment("Drain multiplier in very open spaces. 0.75 = 25% slower.")
            .defineInRange("oxygenEnclosureOpenMultiplier", 0.75, 0.1, 2.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_ENCLOSURE_CRAMPED_MULTIPLIER = BUILDER
            .comment("Drain multiplier in tight spaces. 1.25 = 25% faster.")
            .defineInRange("oxygenEnclosureCrampedMultiplier", 1.25, 0.1, 3.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_OPEN_SKY_IS_SAFE = BUILDER
            .comment("Standing under open sky counts as fresh air, so open-pit mines and shafts are naturally ventilated.")
            .define("oxygenOpenSkyIsSafe", true);

    public static final ModConfigSpec.DoubleValue OXYGEN_UNDERWATER_SECONDS = BUILDER
            .comment("Seconds a full breath reserve lasts while submerged, matching vanilla's 15-second air bar. Depth does not change this.")
            .defineInRange("oxygenUnderwaterSeconds", 15.0, 1.0, 600.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_AFFECTS_CREATIVE = BUILDER
            .comment("Whether creative-mode players also lose breath. Useful for testing.")
            .define("oxygenAffectsCreative", false);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> OXYGEN_DIMENSIONS = BUILDER
            .comment("Dimensions where the deep-air system applies. Use \"*\" for all dimensions.")
            .defineListAllowEmpty("oxygenDimensions", List.of("minecraft:overworld"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.IntValue OXYGEN_LOGIN_GRACE_TICKS = BUILDER
            .comment("Grace period after login or dimension change before suffocation damage can start.")
            .defineInRange("oxygenLoginGraceTicks", 600, 0, 12000);

    public static final ModConfigSpec.IntValue OXYGEN_RESPAWN_GRACE_TICKS = BUILDER
            .comment("Grace period after respawn before suffocation damage can start.")
            .defineInRange("oxygenRespawnGraceTicks", 600, 0, 12000);

    public static final ModConfigSpec.IntValue OXYGEN_SUFFOCATION_GRACE_TICKS = BUILDER
            .comment("Ticks after breath reaches zero before the first suffocation damage. 200 = 10 seconds.")
            .defineInRange("oxygenSuffocationGraceTicks", 200, 0, 12000);

    public static final ModConfigSpec.IntValue OXYGEN_DAMAGE_INTERVAL_TICKS = BUILDER
            .comment("Ticks between suffocation damage hits after the grace period.")
            .defineInRange("oxygenDamageIntervalTicks", 40, 1, 1200);

    public static final ModConfigSpec.DoubleValue OXYGEN_DAMAGE_AMOUNT = BUILDER
            .comment("Damage per suffocation hit. 2.0 = one heart.")
            .defineInRange("oxygenDamageAmount", 2.0, 0.0, 40.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_LEAVES_ONE_HEART = BUILDER
            .comment("Standard mode: suffocation stops at one heart instead of killing. Turn off for hardcore.")
            .define("oxygenLeavesOneHeart", true);

    public static final ModConfigSpec.DoubleValue OXYGEN_FATIGUE_PERCENT = BUILDER
            .comment("Breath percentage below which Mining Fatigue I starts.")
            .defineInRange("oxygenFatiguePercent", 0.60, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_WEAKNESS_PERCENT = BUILDER
            .comment("Breath percentage below which Mining Fatigue II and Weakness start.")
            .defineInRange("oxygenWeaknessPercent", 0.40, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_CRITICAL_PERCENT = BUILDER
            .comment("Breath percentage below which nausea/blindness pulses and slowness start.")
            .defineInRange("oxygenCriticalPercent", 0.20, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_VIGNETTE_ENABLED = BUILDER
            .comment("Whether the client draws a dark vignette when breath is critically low.")
            .define("oxygenVignetteEnabled", true);

    public static final ModConfigSpec.IntValue OXYGEN_HUD_HIDE_AFTER_SECONDS = BUILDER
            .comment("Seconds without any breath/respirator change before the HUD status bar hides. 0 keeps it always visible.")
            .defineInRange("oxygenHudHideAfterSeconds", 5, 0, 60);

    public static final ModConfigSpec.DoubleValue OXYGEN_VENT_RADIUS = BUILDER
            .comment("Radius around a working ventilation vent that counts as fresh air.")
            .defineInRange("oxygenVentRadius", 8.0, 0.0, 32.0);

    public static final ModConfigSpec.IntValue OXYGEN_VENT_REFRESH_TICKS = BUILDER
            .comment("How long a vent's fresh-air supply stays valid after each refresh.")
            .defineInRange("oxygenVentRefreshTicks", 60, 20, 1200);

    public static final ModConfigSpec.IntValue OXYGEN_VENT_COLUMN_SCAN = BUILDER
            .comment("Maximum blocks a ventilation vent scans upward for sky, a wind cowl, or a blockage.")
            .defineInRange("oxygenVentColumnScan", 256, 32, 512);

    public static final ModConfigSpec.IntValue OXYGEN_WIND_COWL_RADIUS_BONUS = BUILDER
            .comment("Extra ventilation radius when a wind cowl is present in the shaft. Base radius is 8.")
            .defineInRange("oxygenWindCowlRadiusBonus", 4, 0, 16);

    public static final ModConfigSpec.DoubleValue OXYGEN_HAND_FAN_RADIUS = BUILDER
            .comment("Radius of fresh air supplied by one hand-cranked fan burst.")
            .defineInRange("oxygenHandFanRadius", 6.0, 0.0, 32.0);

    public static final ModConfigSpec.IntValue OXYGEN_HAND_FAN_DURATION_SECONDS = BUILDER
            .comment("How long one hand-fan crank supplies fresh air.")
            .defineInRange("oxygenHandFanDurationSeconds", 30, 1, 600);

    public static final ModConfigSpec.IntValue OXYGEN_HAND_FAN_COOLDOWN_SECONDS = BUILDER
            .comment("Cooldown after a hand-fan burst ends before it can be cranked again.")
            .defineInRange("oxygenHandFanCooldownSeconds", 10, 0, 600);

    public static final ModConfigSpec.DoubleValue OXYGEN_HAND_FAN_PUMP_SECONDS = BUILDER
            .comment("Seconds to fill an empty high-pressure cylinder with the hand fan's pump. Partial fills take less time.")
            .defineInRange("oxygenHandFanPumpSeconds", 5.0, 1.0, 60.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_HAND_FAN_PUMP_HUNGER = BUILDER
            .comment("Hunger points consumed to fill one empty cylinder. Partial fills cost proportionally less.")
            .defineInRange("oxygenHandFanPumpHunger", 2.0, 0.0, 20.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_HAND_FAN_PUMP_RANGE = BUILDER
            .comment("How far the player may move from the fan while pumping before it stops.")
            .defineInRange("oxygenHandFanPumpRange", 4.0, 1.0, 16.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_HAND_FAN_PUMP_REQUIRES_AIR = BUILDER
            .comment("Whether the hand fan's pump only works in normal air or near a vent.")
            .define("oxygenHandFanPumpRequiresAir", true);

    public static final ModConfigSpec.IntValue OXYGEN_CYLINDER_TENT_SECONDS = BUILDER
            .comment("Seconds of tent air supplied by one full cylinder. The cylinder holds 6000 units, so 300 = 20 units/s.")
            .defineInRange("oxygenCylinderTentSeconds", 300, 30, 3600);

    public static final ModConfigSpec.DoubleValue OXYGEN_TENT_DEPLOY_SECONDS = BUILDER
            .comment("Seconds between inserting a cylinder into the tent kit and the shell expanding.")
            .defineInRange("oxygenTentDeploySeconds", 10.0, 1.0, 60.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_TENT_SAFE_FRACTION = BUILDER
            .comment("Cylinder fraction above which the sealed tent counts as safe air. 0.40 gives 3 safe minutes out of a 5-minute cylinder.")
            .defineInRange("oxygenTentSafeFraction", 0.40, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue OXYGEN_TENT_LOW_FRACTION = BUILDER
            .comment("Cylinder fraction above which the sealed tent counts as low oxygen. Below it the tent is anoxic.")
            .defineInRange("oxygenTentLowFraction", 0.10, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue OXYGEN_TENT_BLOCKS_SMOKE = BUILDER
            .comment("Whether a sealed tent blocks toxic fume. An open door lets smoke in.")
            .define("oxygenTentBlocksSmoke", true);

    public static final ModConfigSpec.BooleanValue OXYGEN_CONSUMPTION_ENABLED = BUILDER
            .comment("Whether low oxygen slows eating/drinking and anoxic air prevents starting to eat/drink.")
            .define("oxygenConsumptionEnabled", true);

    public static final ModConfigSpec.IntValue OXYGEN_CONSUMPTION_SLOW_COOLDOWN_TICKS = BUILDER
            .comment("Ticks between allowed bites/sips in low oxygen. 40 = 2 seconds; 0 disables the slowdown.")
            .defineInRange("oxygenConsumptionSlowCooldownTicks", 40, 0, 200);

    // Deep-air torch behavior
    public static final ModConfigSpec.BooleanValue OXYGEN_TORCH_EFFECTS_ENABLED = BUILDER
            .comment("Whether TFC torches react to deep air. Thin/low air accelerates burnout; anoxic air snuffs them out.")
            .define("oxygenTorchEffectsEnabled", true);

    public static final ModConfigSpec.IntValue OXYGEN_TORCH_THIN_BURN_SECONDS = BUILDER
            .comment("Target burn time in seconds for a fresh TFC torch in thin air. 0 disables acceleration in this band.")
            .defineInRange("oxygenTorchThinBurnSeconds", 600, 0, 86400);

    public static final ModConfigSpec.IntValue OXYGEN_TORCH_LOW_BURN_SECONDS = BUILDER
            .comment("Target burn time in seconds for a fresh TFC torch in low-oxygen air. 0 disables acceleration in this band.")
            .defineInRange("oxygenTorchLowBurnSeconds", 120, 0, 86400);

    public static final ModConfigSpec.BooleanValue OXYGEN_TORCH_ANOXIC_EXTINGUISH = BUILDER
            .comment("Whether torches in anoxic air or toxic smoke are converted to TFC dead torches immediately.")
            .define("oxygenTorchAnoxicExtinguish", true);

    public static final ModConfigSpec.IntValue OXYGEN_TORCH_SCAN_RADIUS = BUILDER
            .comment("Horizontal radius around the player scanned for TFC torches. Keep small for server performance.")
            .defineInRange("oxygenTorchScanRadius", 8, 1, 24);

    public static final ModConfigSpec.IntValue OXYGEN_TORCH_SCAN_HEIGHT = BUILDER
            .comment("Vertical radius around the player scanned for TFC torches.")
            .defineInRange("oxygenTorchScanHeight", 4, 1, 16);

    public static final ModConfigSpec.DoubleValue RESPIRATOR_REFILL_PER_SECOND = BUILDER
            .comment("Respirator air restored per second while it is unequipped in fresh air outside toxic smoke.")
            .defineInRange("respiratorRefillPerSecond", 60.0, 0.0, 200.0);

    public static final ModConfigSpec.DoubleValue RESPIRATOR_FUME_PROTECTION = BUILDER
            .comment("Fraction of toxic fume blocked by a respirator. 1.0 = full protection.")
            .defineInRange("respiratorFumeProtection", 1.0, 0.0, 1.0);

    // Mine support
    public static final ModConfigSpec.BooleanValue MINESUPPORT_ENABLED = BUILDER
            .comment("Master switch for the tiered mine support load/failure system.")
            .define("mineSupportEnabled", true);

    public static final ModConfigSpec.IntValue MINESUPPORT_TICK_INTERVAL = BUILDER
            .comment("Ticks between load recalculations for a support beam. 20 = once per second.")
            .defineInRange("mineSupportTickInterval", 20, 1, 200);

    public static final ModConfigSpec.DoubleValue MINESUPPORT_PLAYER_RANGE = BUILDER
            .comment("Only supports within this distance of a player recalculate their load.")
            .defineInRange("mineSupportPlayerRange", 64.0, 8.0, 256.0);

    public static final ModConfigSpec.DoubleValue MINESUPPORT_STANDARD_SPAN = BUILDER
            .comment("Reference span for the capacity formula. A span longer than this lowers capacity quadratically.")
            .defineInRange("mineSupportStandardSpan", 4.0, 1.0, 8.0);

    public static final ModConfigSpec.IntValue MINESUPPORT_ROOF_DEPTH = BUILDER
            .comment("Roof volume depth perpendicular to the beam, in blocks. 3 = one block on each side.")
            .defineInRange("mineSupportRoofDepth", 3, 1, 9);

    public static final ModConfigSpec.IntValue MINESUPPORT_ROOF_HEIGHT = BUILDER
            .comment("Roof volume height above the beam, in blocks.")
            .defineInRange("mineSupportRoofHeight", 2, 1, 8);

    public static final ModConfigSpec.DoubleValue MINESUPPORT_DEPTH_STRESS_PER_20 = BUILDER
            .comment("Extra roof load per 20 blocks below y=0. 0.05 = +5% per 20 blocks.")
            .defineInRange("mineSupportDepthStressPer20", 0.05, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue MINESUPPORT_WARNING_RATIO = BUILDER
            .comment("Load ratio at which a support starts dropping dust and creaking.")
            .defineInRange("mineSupportWarningRatio", 0.60, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue MINESUPPORT_CRITICAL_RATIO = BUILDER
            .comment("Load ratio at which the warning becomes more frequent.")
            .defineInRange("mineSupportCriticalRatio", 0.80, 0.0, 1.0);

    public static final ModConfigSpec.IntValue MINESUPPORT_GRACE_TICKS = BUILDER
            .comment("Grace period after placement or repair before overload can break a support.")
            .defineInRange("mineSupportGraceTicks", 100, 0, 1200);

    public static final ModConfigSpec.IntValue MINESUPPORT_WARNING_TICKS = BUILDER
            .comment("Countdown length after a broken support is triggered again. 300 = 15 seconds.")
            .defineInRange("mineSupportWarningTicks", 300, 20, 2400);

    public static final ModConfigSpec.DoubleValue MINESUPPORT_COUNT_RADIUS = BUILDER
            .comment("Horizontal radius used to count intact supports around the trigger point.")
            .defineInRange("mineSupportCountRadius", 8.0, 1.0, 32.0);

    public static final ModConfigSpec.IntValue MINESUPPORT_COUNT_VERTICAL = BUILDER
            .comment("Vertical radius used to count intact supports around the trigger point.")
            .defineInRange("mineSupportCountVertical", 4, 1, 16);

    public static final ModConfigSpec.BooleanValue MINESUPPORT_COUNT_TFC_BEAMS = BUILDER
            .comment("Whether TFC's original horizontal support beams count as intact supports in the collapse check.")
            .define("mineSupportCountTfcBeams", true);

    public static final ModConfigSpec.IntValue MINESUPPORT_LOCAL_RADIUS = BUILDER
            .comment("Radius of the small local collapse when more than two intact supports are nearby.")
            .defineInRange("mineSupportLocalRadius", 2, 1, 8);

    public static final ModConfigSpec.IntValue MINESUPPORT_LOCAL_MAX_BLOCKS = BUILDER
            .comment("Maximum roof blocks removed by the small local collapse.")
            .defineInRange("mineSupportLocalMaxBlocks", 6, 1, 64);

    public static final ModConfigSpec.IntValue MINESUPPORT_MEDIUM_RADIUS = BUILDER
            .comment("Radius of the medium local collapse when zero to two intact supports are nearby.")
            .defineInRange("mineSupportMediumRadius", 3, 1, 8);

    public static final ModConfigSpec.IntValue MINESUPPORT_MEDIUM_MAX_BLOCKS = BUILDER
            .comment("Maximum roof blocks removed by the medium local collapse.")
            .defineInRange("mineSupportMediumMaxBlocks", 12, 1, 64);

    public static final ModConfigSpec.IntValue MINESUPPORT_DISTURB_TICKS = BUILDER
            .comment("How long a support shows the disturbed/warning status after a nearby fake or real collapse. 600 = 30 seconds.")
            .defineInRange("mineSupportDisturbTicks", 600, 20, 12000);

    // Quality-of-life containers
    public static final ModConfigSpec.IntValue BAG_CAPACITY_WEIGHT = BUILDER
            .comment("Total TFC weight a 16-slot filtered bag can hold. Ore blocks cost 2 each, seeds 1 each.")
            .defineInRange("bagCapacityWeight", 128, 16, 4096);

    public static final ModConfigSpec.DoubleValue THERMOS_INSULATION = BUILDER
            .comment("Fraction of normal cooling removed while an item is inside the thermos. 0.90 = 90% slower cooling.")
            .defineInRange("thermosInsulation", 0.90, 0.0, 1.0);

    public static final ModConfigSpec.IntValue BACKPACK_GENERAL_CAPACITY_WEIGHT = BUILDER
            .comment("Total TFC weight the 7 general backpack slots can hold. The tool and fluid slots are separate.")
            .defineInRange("backpackGeneralCapacityWeight", 192, 16, 4096);

    // Niter field
    public static final ModConfigSpec.IntValue NITER_FIELD_TICK_INTERVAL = BUILDER
            .comment("Ticks between niter field updates. 100 = 5 seconds, and the work smoke also uses this interval.")
            .defineInRange("niterFieldTickInterval", 100, 20, 1200);

    public static final ModConfigSpec.DoubleValue NITER_FIELD_NITRATE_PER_TICK = BUILDER
            .comment("Nitrate (0-100) gained per update under ideal conditions.")
            .defineInRange("niterFieldNitratePerTick", 0.25, 0.01, 10.0);

    public static final ModConfigSpec.DoubleValue NITER_FIELD_NITRATE_THRESHOLD = BUILDER
            .comment("Nitrate level required before a niter field performs a chain check.")
            .defineInRange("niterFieldNitrateThreshold", 80.0, 1.0, 100.0);

    public static final ModConfigSpec.DoubleValue NITER_FIELD_CHECK_COST = BUILDER
            .comment("Nitrate consumed by each chain check, whether it succeeds or fails.")
            .defineInRange("niterFieldCheckCost", 20.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue NITER_FIELD_MAX_CHECKS = BUILDER
            .comment("Chain checks a field can perform before it turns into the dirt below. Success and failure both count.")
            .defineInRange("niterFieldMaxChecks", 20, 1, 1000);

    public static final ModConfigSpec.DoubleValue NITER_FIELD_CHAIN_CHANCE = BUILDER
            .comment("Base chance for a chain check to grow one nitrate-rich soil layer.")
            .defineInRange("niterFieldChainChance", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue NITER_FIELD_NEIGHBOR_CHANCE_BONUS = BUILDER
            .comment("Extra chain chance per horizontally adjacent niter field (max 4 neighbors).")
            .defineInRange("niterFieldNeighborChanceBonus", 0.1, 0.0, 0.5);

    public static final ModConfigSpec.DoubleValue NITER_FIELD_NEIGHBOR_RATE_BONUS = BUILDER
            .comment("Extra nitrate rate per horizontally adjacent niter field.")
            .defineInRange("niterFieldNeighborRateBonus", 0.1, 0.0, 1.0);

    public static final ModConfigSpec.IntValue NITER_FIELD_CARE_INTERVAL_DAYS = BUILDER
            .comment("TFC calendar days between care visits. One urine container and one hoe/shovel turn restore the field.")
            .defineInRange("niterFieldCareIntervalDays", 3, 1, 30);

    public static final ModConfigSpec.IntValue NITER_FIELD_SMOKE_INTERVAL = BUILDER
            .comment("Average ticks between work smoke particles. 100 = about 5 seconds.")
            .defineInRange("niterFieldSmokeInterval", 100, 5, 1200);

    public static final ModConfigSpec.IntValue NITER_PILE_SETTLE_TICKS = BUILDER
            .comment("Ticks a full niter-mix pile waits before turning into a working niter field. 200 = 10 seconds.")
            .defineInRange("niterPileSettleTicks", 200, 20, 1200);

    // Pest control
    public static final ModConfigSpec.BooleanValue CAT_HUNT_ENABLED = BUILDER
            .comment("Whether cats actively hunt pest animals inside their territory.")
            .define("catHuntEnabled", true);

    public static final ModConfigSpec.BooleanValue CAT_HUNT_ONLY_TAMED = BUILDER
            .comment("Whether only tamed/owned cats hunt pests. Set false to let wild TFC cats hunt too.")
            .define("catHuntOnlyTamed", true);

    public static final ModConfigSpec.IntValue CAT_HUNT_RADIUS = BUILDER
            .comment("Territory radius in blocks around the cat's HOME position. Cats chase pests inside it and stop at the edge.")
            .defineInRange("catHuntRadius", 16, 4, 48);

    public static final ModConfigSpec.IntValue CAT_BOUNDARY_WAIT_TICKS = BUILDER
            .comment("Ticks a cat waits at the territory boundary after a pest escapes. 200 = 10 seconds.")
            .defineInRange("catBoundaryWaitTicks", 200, 0, 2400);

    public static final ModConfigSpec.DoubleValue CAT_HUNT_DAMAGE_BONUS = BUILDER
            .comment("Extra attack damage a cat gains while hunting a pest. 6 makes a 2-damage cat one-shot an 8 HP rat; 9 is roughly Strength III.")
            .defineInRange("catHuntDamageBonus", 6.0, 0.0, 30.0);

    public static final ModConfigSpec.BooleanValue RAT_BAIT_STATION_ENABLED = BUILDER
            .comment("Whether rat bait stations attract and poison pests.")
            .define("ratBaitStationEnabled", true);

    public static final ModConfigSpec.IntValue RAT_BAIT_STATION_RADIUS = BUILDER
            .comment("Radius in blocks a bait station lures pests from.")
            .defineInRange("ratBaitStationRadius", 12, 2, 32);

    public static final ModConfigSpec.IntValue RAT_BAIT_STATION_CAPACITY = BUILDER
            .comment("Maximum poison bait a station can hold.")
            .defineInRange("ratBaitStationCapacity", 8, 1, 64);

    public static final ModConfigSpec.DoubleValue RAT_BAIT_STATION_EAT_RADIUS = BUILDER
            .comment("Distance at which a pest eats bait from the station.")
            .defineInRange("ratBaitStationEatRadius", 2.5, 1.0, 8.0);

    public static final ModConfigSpec.IntValue RAT_BAIT_STATION_POISON_TICKS = BUILDER
            .comment("Ticks between eating bait and death. 100 = 5 seconds.")
            .defineInRange("ratBaitStationPoisonTicks", 100, 20, 1200);

    public static final ModConfigSpec.IntValue RAT_BAIT_STATION_SCAN_INTERVAL = BUILDER
            .comment("Ticks between bait-station scans. 20 = 1 second.")
            .defineInRange("ratBaitStationScanInterval", 20, 5, 200);

    // Powered tools (v1 fuel: wood tar)
    public static final ModConfigSpec.IntValue POWERED_TOOL_FUEL_CAPACITY = BUILDER
            .comment("Fuel capacity of a powered tool, in wood tar units. 1 mB tar = 1 unit in v1.")
            .defineInRange("poweredToolFuelCapacity", 1000, 1, 100000);

    public static final ModConfigSpec.IntValue POWERED_TOOL_FUEL_PER_BLOCK = BUILDER
            .comment("Wood tar units consumed per block converted or broken by a powered tool.")
            .defineInRange("poweredToolFuelPerBlock", 1, 0, 1000);

    public static final ModConfigSpec.IntValue POWERED_TOOL_FUEL_PER_LOG = BUILDER
            .comment("Wood tar units consumed per log felled by the chainsaw.")
            .defineInRange("poweredToolFuelPerLog", 2, 0, 1000);

    public static final ModConfigSpec.DoubleValue POWERED_TOOL_SPEED = BUILDER
            .comment("Mining speed of powered tools on their correct blocks. 22 matches red steel plus Efficiency III, without using enchantments.")
            .defineInRange("poweredToolSpeed", 22.0, 1.0, 100.0);

    public static final ModConfigSpec.BooleanValue POWERED_TOOL_CREATIVE_INFINITE_FUEL = BUILDER
            .comment("Whether creative-mode players consume no fuel from powered tools.")
            .define("poweredToolCreativeInfiniteFuel", true);

    public static final ModConfigSpec.IntValue OIL_FILLER_TANK_CAPACITY = BUILDER
            .comment("Wood tar tank capacity (mB) of the oil filler.")
            .defineInRange("oilFillerTankCapacity", 4000, 100, 100000);

    public static final ModConfigSpec.IntValue OIL_FILLER_FILL_PER_TICK = BUILDER
            .comment("Wood tar (mB) the oil filler transfers into a tool each tick. 10 fills 1000 units in 5 seconds.")
            .defineInRange("oilFillerFillPerTick", 10, 1, 1000);

    // Fertigation: tank + copper pipe network + drip emitters
    public static final ModConfigSpec.IntValue FERTIGATION_TANK_CAPACITY = BUILDER
            .comment("Liquid fertilizer tank capacity (mB).")
            .defineInRange("fertigationTankCapacity", 8000, 1000, 64000);

    public static final ModConfigSpec.IntValue FERTIGATION_MAX_PIPE_LENGTH = BUILDER
            .comment("Maximum number of fertilizer pipe blocks an emitter scans when looking for a tank.")
            .defineInRange("fertigationMaxPipeLength", 64, 1, 256);

    public static final ModConfigSpec.IntValue DRIP_EMITTER_INTERVAL = BUILDER
            .comment("Ticks between drip emitter fertilization pulses.")
            .defineInRange("dripEmitterInterval", 100, 20, 1200);

    public static final ModConfigSpec.IntValue DRIP_EMITTER_RADIUS = BUILDER
            .comment("Horizontal radius (blocks) for drip mode. 0 = 1x1.")
            .defineInRange("dripEmitterRadius", 0, 0, 8);

    public static final ModConfigSpec.IntValue DRIP_EMITTER_DEPTH = BUILDER
            .comment("How many blocks below an emitter are scanned for farmland in drip mode.")
            .defineInRange("dripEmitterDepth", 3, 1, 8);

    public static final ModConfigSpec.IntValue SPRAY_EMITTER_RADIUS = BUILDER
            .comment("Horizontal radius (blocks) for spray mode. 2 = 5x5.")
            .defineInRange("sprayEmitterRadius", 2, 0, 12);

    public static final ModConfigSpec.IntValue SPRAY_EMITTER_DEPTH = BUILDER
            .comment("How many blocks below an emitter are scanned in spray mode.")
            .defineInRange("sprayEmitterDepth", 3, 1, 8);

    public static final ModConfigSpec.IntValue SPRAY_PARTICLES_PER_TICK = BUILDER
            .comment("Client-side liquid droplets spawned per tick by an active spray emitter. Lower this if many sprayers hurt FPS.")
            .defineInRange("sprayParticlesPerTick", 5, 1, 20);

    public static final ModConfigSpec.DoubleValue DRIP_MB_PER_FARMLAND = BUILDER
            .comment("Drip mode: liquid fertilizer (mB) per farmland per pulse. Drip is narrow but fast.")
            .defineInRange("dripMbPerFarmland", 1.4, 0.01, 100.0);

    public static final ModConfigSpec.DoubleValue SPRAY_MB_PER_FARMLAND = BUILDER
            .comment("Spray mode: liquid fertilizer (mB) per farmland per pulse. Spray is wide but slower per block.")
            .defineInRange("sprayMbPerFarmland", 0.7, 0.01, 100.0);

    public static final ModConfigSpec.IntValue SIDE_EMITTER_RADIUS = BUILDER
            .comment("Side mode: Manhattan distance (blocks) around the emitter to fertilize. 1 = the four directly adjacent columns.")
            .defineInRange("sideEmitterRadius", 1, 1, 8);

    public static final ModConfigSpec.IntValue SIDE_EMITTER_DEPTH = BUILDER
            .comment("How many blocks below an emitter are scanned for farmland in side mode.")
            .defineInRange("sideEmitterDepth", 1, 1, 8);

    public static final ModConfigSpec.DoubleValue SIDE_MB_PER_FARMLAND = BUILDER
            .comment("Side mode: liquid fertilizer (mB) per farmland per pulse. Side mode targets the crop rows next to the emitter.")
            .defineInRange("sideMbPerFarmland", 1.0, 0.01, 100.0);

    public static final ModConfigSpec.BooleanValue DRIP_ONLY_WITH_CROP = BUILDER
            .comment("Only fertilize farmland that has a TFC crop directly above it.")
            .define("dripOnlyWithCrop", true);

    public static final ModConfigSpec.BooleanValue DRIP_DEFICIT_FERTILIZATION = BUILDER
            .comment("Skip a farmland only when nitrogen, phosphorus and potassium are all at or above 98%. "
                + "If any one is below 98%, the normal per-farmland dose is applied. "
                + "Mixed liquid fertilizer carries all three nutrients, so this avoids starving one nutrient; "
                + "full per-nutrient saving needs single-nutrient liquid fertilizers.")
            .define("dripDeficitFertilization", true);

    public static final ModConfigSpec.DoubleValue LIQUID_FERTILIZER_FERTILITY_MULTIPLIER = BUILDER
            .comment("Multiplier applied to the solid source item's N/P/K when it is cooked into 1000 mB of liquid fertilizer. "
                + "100 means one bucket carries 100 items' worth of nutrients. Applies to all liquid fertilizer types.")
            .defineInRange("liquidFertilizerFertilityMultiplier", 100.0, 1.0, 1000.0);

    // Greenhouse
    public static final ModConfigSpec.DoubleValue GREENHOUSE_DEFAULT_TEMPERATURE_BUFFER = BUILDER
            .comment("How far the greenhouse target temperature moves from the world temperature without an external heater or cooler. "
                + "5 means a 15C world can warm to 20C or cool to 10C.")
            .defineInRange("greenhouseDefaultTemperatureBuffer", 5.0, 0.0, 30.0);

    public static final ModConfigSpec.DoubleValue GREENHOUSE_TEMPERATURE_CHANGE_PER_SECOND = BUILDER
            .comment("How many degrees Celsius the greenhouse current temperature moves toward its target each second. "
                + "0.25 means a 5C change takes about 20 seconds.")
            .defineInRange("greenhouseTemperatureChangePerSecond", 0.25, 0.01, 20.0);

    public static final ModConfigSpec.DoubleValue GREENHOUSE_GROWTH_MULTIPLIER = BUILDER
            .comment("Growth speed multiplier for crops, fruit tree saplings and seasonal bushes inside a valid greenhouse. "
                + "1.0 = vanilla. 1.09375 turns a 7-day crop into about 6.4 days.")
            .defineInRange("greenhouseGrowthMultiplier", 1.09375, 1.0, 10.0);

    public static final ModConfigSpec.IntValue GREENHOUSE_RESCAN_INTERVAL = BUILDER
            .comment("Ticks between automatic greenhouse re-scans. A wall change can be noticed sooner by random ticks or adjacent block changes.")
            .defineInRange("greenhouseRescanInterval", 200, 20, 12000);

    public static final ModConfigSpec.DoubleValue GREENHOUSE_FERTILIZER_CONSUMPTION = BUILDER
            .comment("Liquid fertilizer consumption multiplier for farmland inside a valid greenhouse. "
                + "0.85 means 15% less liquid fertilizer for the same nutrient effect. 1.0 disables the saving.")
            .defineInRange("greenhouseFertilizerConsumption", 0.85, 0.1, 1.0);

    // Electric greenhouse
    public static final ModConfigSpec.IntValue ELECTRIC_GREENHOUSE_ENERGY_PER_TICK = BUILDER
            .comment("FE consumed per tick by a powered electric greenhouse controller. "
                + "If the buffer cannot pay this, the electric greenhouse stops completely (crops fall back to outdoor climate).")
            .defineInRange("electricGreenhouseEnergyPerTick", 100, 1, 100000);

    public static final ModConfigSpec.IntValue ELECTRIC_GREENHOUSE_ENERGY_BUFFER = BUILDER
            .comment("Internal FE buffer of an electric greenhouse controller. The buffer only bridges short supply gaps.")
            .defineInRange("electricGreenhouseEnergyBuffer", 20000, 1000, 10000000);

    public static final ModConfigSpec.DoubleValue ELECTRIC_GREENHOUSE_TEMPERATURE = BUILDER
            .comment("Fixed temperature reported by a powered electric greenhouse. Temperature is automatic; "
                + "crop temperature and season checks are bypassed entirely while powered.")
            .defineInRange("electricGreenhouseTemperature", 20.0, -100.0, 100.0);

    public static final ModConfigSpec.DoubleValue ELECTRIC_GREENHOUSE_GROWTH_MULTIPLIER = BUILDER
            .comment("Growth speed multiplier for crops, fruit tree saplings and seasonal bushes inside a powered electric greenhouse. "
                + "2.0 = twice as fast as outdoors.")
            .defineInRange("electricGreenhouseGrowthMultiplier", 2.0, 1.0, 20.0);

    public static final ModConfigSpec.DoubleValue ELECTRIC_GREENHOUSE_YIELD_MULTIPLIER = BUILDER
            .comment("Harvest yield multiplier for crops inside a powered electric greenhouse. "
                + "2.0 means roughly double the normal amount of produce.")
            .defineInRange("electricGreenhouseYieldMultiplier", 2.0, 1.0, 20.0);

    public static final ModConfigSpec.DoubleValue ELECTRIC_GREENHOUSE_FERTILIZER_CONSUMPTION = BUILDER
            .comment("Liquid fertilizer consumption multiplier for farmland inside a powered electric greenhouse. "
                + "0.75 means 25% less liquid fertilizer for the same nutrient effect. "
                + "Takes priority over the normal greenhouse value.")
            .defineInRange("electricGreenhouseFertilizerConsumption", 0.75, 0.1, 1.0);

    // Creative energy source (testing)
    public static final ModConfigSpec.IntValue CREATIVE_ENERGY_PUSH_PER_TICK = BUILDER
            .comment("FE per tick pushed by a creative energy block into each adjacent energy storage. "
                + "It also exposes an infinite energy capability so machines can pull from it directly.")
            .defineInRange("creativeEnergyPushPerTick", 10000, 1, 100000000);

    // Hot blast stove
    public static final ModConfigSpec.DoubleValue HOT_BLAST_STOVE_HEAT_RATE = BUILDER
            .comment("Degrees per tick the hot blast stove heats toward its valve target.")
            .defineInRange("hotBlastStoveHeatRate", 3.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue HOT_BLAST_STOVE_COOL_RATE = BUILDER
            .comment("Degrees per tick the hot blast stove cools when the valve target is lower.")
            .defineInRange("hotBlastStoveCoolRate", 1.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue HOT_BLAST_STOVE_BELLOWS_BONUS_FRACTION = BUILDER
            .comment("Fraction of the fuel temperature that a bellows blast adds on top of the valve target. "
                + "The result is capped at the fuel temperature.")
            .defineInRange("hotBlastStoveBellowsBonusFraction", 0.5, 0.0, 1.0);

    public static final ModConfigSpec.IntValue HOT_BLAST_STOVE_MELT_TIME = BUILDER
            .comment("Ticks the melting trough needs at the metal's melting temperature before one item is consumed.")
            .defineInRange("hotBlastStoveMeltTime", 40, 1, 12000);

    public static final ModConfigSpec.IntValue HOT_BLAST_STOVE_MELT_SLOT_LIMIT = BUILDER
            .comment("Maximum stack size accepted by the hot blast stove melting trough.")
            .defineInRange("hotBlastStoveMeltSlotLimit", 8, 1, 64);

    // Retort
    public static final ModConfigSpec.IntValue RETORT_WATER_CAPACITY = BUILDER
            .comment("Water tank capacity of the retort, in mB.")
            .defineInRange("retortWaterCapacity", 2000, 1000, 64000);

    public static final ModConfigSpec.IntValue RETORT_WATER_PER_BATCH = BUILDER
            .comment("Water consumed by one water-bath retort batch, in mB.")
            .defineInRange("retortWaterPerBatch", 1000, 0, 64000);

    public static final ModConfigSpec.IntValue RETORT_WATER_PER_PRESSURE_BATCH = BUILDER
            .comment("Water consumed by one pressure retort batch, in mB.")
            .defineInRange("retortWaterPerPressureBatch", 1500, 0, 64000);

    public static final ModConfigSpec.DoubleValue RETORT_HEAT_RATE = BUILDER
            .comment("Degrees per tick the retort heats toward the temperature supplied by the hot blast stove.")
            .defineInRange("retortHeatRate", 2.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue RETORT_COOL_RATE = BUILDER
            .comment("Degrees per tick the retort cools when the stove is colder or removed.")
            .defineInRange("retortCoolRate", 1.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue RETORT_PRESSURE_RISE_PER_TICK = BUILDER
            .comment("Pressure percentage points gained per tick while the pressure-mode retort is above 100°C. "
                + "At 0.2, an empty gauge takes about 25 seconds to reach 100%.")
            .defineInRange("retortPressureRisePerTick", 0.2, 0.01, 10.0);

    public static final ModConfigSpec.DoubleValue RETORT_PRESSURE_FALL_PER_TICK = BUILDER
            .comment("Pressure percentage points lost per tick when the target pressure is lower.")
            .defineInRange("retortPressureFallPerTick", 0.4, 0.01, 10.0);

    public static final ModConfigSpec.IntValue RETORT_PRESSURE_WARNING = BUILDER
            .comment("Pressure percentage at which the retort starts warning (hiss).")
            .defineInRange("retortPressureWarning", 80, 1, 100);

    public static final ModConfigSpec.IntValue RETORT_PRESSURE_DANGER = BUILDER
            .comment("Pressure percentage at which the retort enters the red danger zone.")
            .defineInRange("retortPressureDanger", 90, 1, 100);

    public static final ModConfigSpec.IntValue RETORT_RELIEF_SAFE_PRESSURE = BUILDER
            .comment("Pressure percentage the relief valve holds while the retort is at or below its rated temperature.")
            .defineInRange("retortReliefSafePressure", 80, 1, 100);

    public static final ModConfigSpec.DoubleValue RETORT_RELIEF_MAX_TEMPERATURE = BUILDER
            .comment("Highest retort temperature the relief valve can keep safe, in °C. Above this the valve is overwhelmed.")
            .defineInRange("retortReliefMaxTemperature", 203.0, 100.0, 500.0);

    public static final ModConfigSpec.DoubleValue RETORT_OVERDRIVE_START_TEMPERATURE = BUILDER
            .comment("Temperature above which the retort starts accelerating the batch, in °C.")
            .defineInRange("retortOverdriveStartTemperature", 180.0, 100.0, 500.0);

    public static final ModConfigSpec.DoubleValue RETORT_OVERDRIVE_MAX_TEMPERATURE = BUILDER
            .comment("Temperature at which the retort reaches its maximum overdrive speed, in °C.")
            .defineInRange("retortOverdriveMaxTemperature", 200.0, 100.0, 500.0);

    public static final ModConfigSpec.DoubleValue RETORT_OVERDRIVE_MAX_SPEED = BUILDER
            .comment("Progress speed multiplier at the overdrive max temperature. 1.5 = 50% faster.")
            .defineInRange("retortOverdriveMaxSpeed", 1.5, 1.0, 5.0);

    public static final ModConfigSpec.DoubleValue RETORT_HIGH_TEMP_WATER_MULTIPLIER = BUILDER
            .comment("Extra water multiplier at the overdrive max temperature. 2.0 = twice the normal water use.")
            .defineInRange("retortHighTempWaterMultiplier", 2.0, 1.0, 10.0);

    public static final ModConfigSpec.DoubleValue RETORT_EXPLOSION_RADIUS = BUILDER
            .comment("Radius of the retort steam burst that damages players.")
            .defineInRange("retortExplosionRadius", 4.0, 0.0, 16.0);

    public static final ModConfigSpec.DoubleValue RETORT_EXPLOSION_DAMAGE = BUILDER
            .comment("Damage dealt to players caught in a retort burst.")
            .defineInRange("retortExplosionDamage", 6.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue RETORT_EXPLOSION_KNOCKBACK = BUILDER
            .comment("Horizontal knockback strength of a retort burst.")
            .defineInRange("retortExplosionKnockback", 0.8, 0.0, 5.0);

    public static final ModConfigSpec.IntValue RETORT_EXPLOSION_COOLDOWN = BUILDER
            .comment("Ticks the retort cannot be used after a burst.")
            .defineInRange("retortExplosionCooldown", 200, 0, 24000);

    // Tinning pot
    public static final ModConfigSpec.IntValue TINNING_POT_CAPACITY = BUILDER
            .comment("Molten tin capacity of the tinning pot, in mB. Four tin ingots are 400 mB.")
            .defineInRange("tinningPotCapacity", 400, 10, 64000);

    public static final ModConfigSpec.IntValue TINNING_POT_TIN_PER_CAN = BUILDER
            .comment("Molten tin consumed by tinning one can body, in mB.")
            .defineInRange("tinningPotTinPerCan", 10, 1, 1000);

    public static final ModConfigSpec.DoubleValue TINNING_POT_HEAT_RATE = BUILDER
            .comment("Degrees per tick the tinning pot heats toward the temperature supplied by its heat source.")
            .defineInRange("tinningPotHeatRate", 2.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue TINNING_POT_COOL_RATE = BUILDER
            .comment("Degrees per tick the tinning pot cools when its heat source is colder or removed.")
            .defineInRange("tinningPotCoolRate", 1.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue TINNING_POT_MELT_TEMPERATURE = BUILDER
            .comment("Temperature at which tin is molten and can be used for tinning, in °C.")
            .defineInRange("tinningPotMeltTemperature", 232.0, 0.0, 2000.0);

    public static final ModConfigSpec.DoubleValue TINNING_POT_EVAPORATION_TEMPERATURE = BUILDER
            .comment("Temperature above which tin evaporates from the pot, in °C.")
            .defineInRange("tinningPotEvaporationTemperature", 300.0, 0.0, 2000.0);

    public static final ModConfigSpec.IntValue TINNING_POT_EVAPORATION_TICKS_PER_MB = BUILDER
            .comment("Ticks per 1 mB of tin lost while the pot is above the evaporation temperature. "
                + "10 ticks = 2 mB/s; a full 400 mB pot lasts about 3.3 minutes.")
            .defineInRange("tinningPotEvaporationTicksPerMb", 10, 1, 1200);

    public static final ModConfigSpec.IntValue TINNING_POT_WIPE_TICKS = BUILDER
            .comment("Ticks the brush must be held on the pot to wipe one tinned can.")
            .defineInRange("tinningPotWipeTicks", 32, 1, 200);

    public static final ModConfigSpec.IntValue TINNING_POT_BRUSH_DAMAGE = BUILDER
            .comment("Durability the brush loses per wiped can.")
            .defineInRange("tinningPotBrushDamage", 1, 0, 100);

    // Firebox
    public static final ModConfigSpec.IntValue FIREBOX_TANK_CAPACITY = BUILDER
            .comment("Water tank capacity of a greenhouse firebox, in mB.")
            .defineInRange("fireboxTankCapacity", 4000, 1000, 64000);

    public static final ModConfigSpec.IntValue FIREBOX_HEAT_BUFFER_CAPACITY = BUILDER
            .comment("Heat buffer capacity of a greenhouse firebox. The GUI heat bar shows this value.")
            .defineInRange("fireboxHeatBufferCapacity", 1000, 100, 100000);

    public static final ModConfigSpec.DoubleValue FIREBOX_PASSIVE_HEAT_LOSS_PER_SECOND = BUILDER
            .comment("Heat buffer units lost per second to passive cooling, even when the firebox is idle.")
            .defineInRange("fireboxPassiveHeatLossPerSecond", 0.5, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue FIREBOX_HEAT_PER_FUEL_TICK = BUILDER
            .comment("Heat buffer units added per tick while fuel is burning.")
            .defineInRange("fireboxHeatPerFuelTick", 2.0, 0.01, 100.0);

    public static final ModConfigSpec.DoubleValue FIREBOX_HEATING_DRAW_BASE_PER_SECOND = BUILDER
            .comment("Base heat buffer units consumed per second while the greenhouse is being heated.")
            .defineInRange("fireboxHeatingDrawBasePerSecond", 2.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue FIREBOX_HEATING_DRAW_PER_DEGREE_PER_SECOND = BUILDER
            .comment("Extra heat buffer units consumed per second for each degree the greenhouse is below its target.")
            .defineInRange("fireboxHeatingDrawPerDegreePerSecond", 2.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue FIREBOX_WATER_MB_PER_30_SECONDS = BUILDER
            .comment("Water consumed by an active firebox every 30 seconds, in mB.")
            .defineInRange("fireboxWaterMbPer30Seconds", 10.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue FIREBOX_FUEL_MULTIPLIER = BUILDER
            .comment("Multiplier applied to TFC fuel burn duration in the firebox.")
            .defineInRange("fireboxFuelMultiplier", 1.0, 0.01, 100.0);

    public static final ModConfigSpec.IntValue FIREBOX_TARGET_MIN = BUILDER
            .comment("Minimum target temperature the firebox GUI can set.")
            .defineInRange("fireboxTargetMin", 0, -100, 100);

    public static final ModConfigSpec.IntValue FIREBOX_TARGET_MAX = BUILDER
            .comment("Maximum target temperature the firebox GUI can set.")
            .defineInRange("fireboxTargetMax", 50, 0, 200);

    public static final ModConfigSpec.IntValue FIREBOX_DEFAULT_TARGET = BUILDER
            .comment("Default target temperature of a newly placed firebox.")
            .defineInRange("fireboxDefaultTarget", 30, -100, 200);

    public static final ModConfigSpec.DoubleValue FIREBOX_HEAT_RATE_BONUS_PER_SECOND = BUILDER
            .comment("Extra greenhouse temperature change per second while a firebox is actively supplying heat.")
            .defineInRange("fireboxHeatRateBonusPerSecond", 0.25, 0.0, 20.0);

    // Cold tank
    public static final ModConfigSpec.IntValue COLD_TANK_INPUT_CAPACITY = BUILDER
            .comment("Cold/ice water input tank capacity of a cold tank, in mB.")
            .defineInRange("coldTankInputCapacity", 4000, 1000, 64000);

    public static final ModConfigSpec.IntValue COLD_TANK_OUTPUT_CAPACITY = BUILDER
            .comment("Recovered normal water output tank capacity of a cold tank, in mB.")
            .defineInRange("coldTankOutputCapacity", 4000, 1000, 64000);

    public static final ModConfigSpec.DoubleValue COLD_TANK_CONSUMPTION_MB_PER_30_SECONDS = BUILDER
            .comment("Cold/ice water consumed by an active cold tank every 30 seconds, in mB.")
            .defineInRange("coldTankConsumptionMbPer30Seconds", 10.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue COLD_TANK_RECOVERY_RATE = BUILDER
            .comment("Fraction of consumed cold/ice water recovered as normal water. 0.85 = 85%.")
            .defineInRange("coldTankRecoveryRate", 0.85, 0.0, 1.0);

    public static final ModConfigSpec.IntValue COLD_TANK_COLD_WATER_MIN = BUILDER
            .comment("Lowest target temperature allowed while using cold water.")
            .defineInRange("coldTankColdWaterMin", 10, -100, 100);

    public static final ModConfigSpec.IntValue COLD_TANK_ICE_WATER_MIN = BUILDER
            .comment("Lowest target temperature allowed while using ice water.")
            .defineInRange("coldTankIceWaterMin", -10, -100, 100);

    public static final ModConfigSpec.IntValue COLD_TANK_TARGET_MAX = BUILDER
            .comment("Highest target temperature the cold tank GUI can set.")
            .defineInRange("coldTankTargetMax", 30, -100, 100);

    public static final ModConfigSpec.IntValue COLD_TANK_DEFAULT_TARGET = BUILDER
            .comment("Default target temperature of a newly placed cold tank.")
            .defineInRange("coldTankDefaultTarget", 10, -100, 100);

    public static final ModConfigSpec.DoubleValue COLD_TANK_COOL_RATE_BONUS_PER_SECOND = BUILDER
            .comment("Extra greenhouse temperature change per second while a cold tank is actively cooling.")
            .defineInRange("coldTankCoolRateBonusPerSecond", 0.25, 0.0, 20.0);

    public static final ModConfigSpec.IntValue COLD_TANK_BUFFER_CAPACITY = BUILDER
            .comment("Cold buffer capacity of a cold tank. The GUI buffer bar shows this value.")
            .defineInRange("coldTankBufferCapacity", 1000, 100, 100000);

    public static final ModConfigSpec.DoubleValue COLD_TANK_COLD_PER_MB = BUILDER
            .comment("Cold buffer units added per mB of consumed cold/ice water. With 1000 capacity and 100 per mB, a full buffer costs 10 mB.")
            .defineInRange("coldTankColdPerMb", 100.0, 0.01, 10000.0);

    public static final ModConfigSpec.DoubleValue COLD_TANK_PASSIVE_WARMING_PER_SECOND = BUILDER
            .comment("Cold buffer units lost per second to passive warming, even when the cold tank is idle. "
                + "2.0 means a typical residual buffer drains in one to two minutes before the cold tank restarts.")
            .defineInRange("coldTankPassiveWarmingPerSecond", 2.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue COLD_TANK_COOLING_DRAW_BASE_PER_SECOND = BUILDER
            .comment("Base cold buffer units consumed per second while the greenhouse is being cooled.")
            .defineInRange("coldTankCoolingDrawBasePerSecond", 2.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue COLD_TANK_COOLING_DRAW_PER_DEGREE_PER_SECOND = BUILDER
            .comment("Extra cold buffer units consumed per second for each degree the greenhouse is above its target.")
            .defineInRange("coldTankCoolingDrawPerDegreePerSecond", 2.0, 0.0, 1000.0);

    // Ice cellar
    public static final ModConfigSpec.IntValue ICE_CELLAR_SCAN_RADIUS = BUILDER
            .comment("Maximum distance from the ice cellar controller to the sealed-brick shell.")
            .defineInRange("iceCellarScanRadius", 15, 1, 64);

    public static final ModConfigSpec.IntValue ICE_CELLAR_MAX_VOLUME = BUILDER
            .comment("Maximum interior volume of a valid ice cellar, in blocks.")
            .defineInRange("iceCellarMaxVolume", 29791, 64, 262144);

    public static final ModConfigSpec.IntValue ICE_CELLAR_RESCAN_INTERVAL = BUILDER
            .comment("Ticks between automatic ice cellar structure rescans.")
            .defineInRange("iceCellarRescanInterval", 200, 20, 12000);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_TARGET_TEMPERATURE = BUILDER
            .comment("Temperature the cold water tank tries to hold inside the ice cellar.")
            .defineInRange("iceCellarTargetTemperature", -20.0, -100.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_TARGET_HUMIDITY = BUILDER
            .comment("Relative humidity (0-100) the dryer tries to hold inside the ice cellar.")
            .defineInRange("iceCellarTargetHumidity", 30.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_INITIAL_HUMIDITY_MULTIPLIER = BUILDER
            .comment("When a cellar first forms (or re-forms after being broken), its humidity starts at this multiple of the outside humidity. 1.25 makes the dryer work before full preservation is reached.")
            .defineInRange("iceCellarInitialHumidityMultiplier", 1.25, 0.0, 4.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_COLD_SCORE_WARM_TEMPERATURE = BUILDER
            .comment("At or above this temperature the coldness score is 0.")
            .defineInRange("iceCellarColdScoreWarmTemperature", 10.0, -100.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_COLD_SCORE_COLD_TEMPERATURE = BUILDER
            .comment("At or below this temperature the coldness score is 1.")
            .defineInRange("iceCellarColdScoreColdTemperature", -20.0, -100.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_DRY_SCORE_WET_HUMIDITY = BUILDER
            .comment("At or above this humidity the dryness score is 0.")
            .defineInRange("iceCellarDryScoreWetHumidity", 80.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_DRY_SCORE_DRY_HUMIDITY = BUILDER
            .comment("At or below this humidity the dryness score is 1.")
            .defineInRange("iceCellarDryScoreDryHumidity", 30.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_BASE_MULTIPLIER = BUILDER
            .comment("Preservation multiplier of a valid but warm/humid ice cellar.")
            .defineInRange("iceCellarBaseMultiplier", 2.5, 1.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_MAX_MULTIPLIER = BUILDER
            .comment("Preservation multiplier at perfect coldness and dryness.")
            .defineInRange("iceCellarMaxMultiplier", 8.0, 1.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_TEMPERATURE_EXCHANGE_PER_SECOND = BUILDER
            .comment("Fraction of the temperature difference exchanged with the outside per second, before volume load.")
            .defineInRange("iceCellarTemperatureExchangePerSecond", 0.004, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_HUMIDITY_EXCHANGE_PER_SECOND = BUILDER
            .comment("Fraction of the humidity difference exchanged with the outside per second, before volume load.")
            .defineInRange("iceCellarHumidityExchangePerSecond", 0.006, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_VOLUME_LOAD_PER_BLOCK = BUILDER
            .comment("Extra thermal/moisture load per interior block. 0.0005 means +1 load per 2000 blocks.")
            .defineInRange("iceCellarVolumeLoadPerBlock", 0.0005, 0.0, 0.01);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_COLD_WATER_COOLING_PER_SECOND = BUILDER
            .comment("Degrees per second removed while the cold tank is supplied with cold water.")
            .defineInRange("iceCellarColdWaterCoolingPerSecond", 0.35, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_ICE_WATER_COOLING_PER_SECOND = BUILDER
            .comment("Degrees per second removed while the cold tank is supplied with ice water.")
            .defineInRange("iceCellarIceWaterCoolingPerSecond", 0.70, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_COLD_TANK_MB_PER_SECOND = BUILDER
            .comment("Cold/ice water consumed per second while the ice cellar cold tank is cooling.")
            .defineInRange("iceCellarColdTankMbPerSecond", 1.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_COLD_TANK_RECOVERY_RATE = BUILDER
            .comment("Fraction of consumed cold/ice water recovered as normal water. 0.85 = 85%.")
            .defineInRange("iceCellarColdTankRecoveryRate", 0.85, 0.0, 1.0);

    public static final ModConfigSpec.IntValue ICE_CELLAR_COLD_TANK_INPUT_CAPACITY = BUILDER
            .comment("Cold/ice water input tank capacity of the ice cellar cold tank, in mB.")
            .defineInRange("iceCellarColdTankInputCapacity", 4000, 1000, 64000);

    public static final ModConfigSpec.IntValue ICE_CELLAR_COLD_TANK_OUTPUT_CAPACITY = BUILDER
            .comment("Recovered normal water output tank capacity of the ice cellar cold tank, in mB.")
            .defineInRange("iceCellarColdTankOutputCapacity", 4000, 1000, 64000);

    public static final ModConfigSpec.IntValue ICE_CELLAR_DRYER_BURN_TICKS_PER_FUEL = BUILDER
            .comment("Ticks of drying provided by one coal/charcoal item.")
            .defineInRange("iceCellarDryerBurnTicksPerFuel", 1200, 20, 24000);

    public static final ModConfigSpec.DoubleValue ICE_CELLAR_DRYER_HUMIDITY_PER_SECOND = BUILDER
            .comment("Humidity percentage points removed per second by the dryer, before volume load.")
            .defineInRange("iceCellarDryerHumidityPerSecond", 1.0, 0.0, 100.0);

    // Smelting furnace
    public static final ModConfigSpec.DoubleValue SMELTING_HOT_TARGET_TEMPERATURE = BUILDER
            .comment("Target temperature of a smelting furnace fed by normal hot air.")
            .defineInRange("smeltingHotTargetTemperature", 950.0, 0.0, 3000.0);

    public static final ModConfigSpec.DoubleValue SMELTING_HIGH_TARGET_TEMPERATURE = BUILDER
            .comment("Target temperature of a smelting furnace fed by high-temperature air.")
            .defineInRange("smeltingHighTargetTemperature", 1350.0, 0.0, 3000.0);

    public static final ModConfigSpec.DoubleValue SMELTING_HEAT_RATE = BUILDER
            .comment("Degrees per tick the smelting furnace heats up toward its target.")
            .defineInRange("smeltingHeatRate", 2.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue SMELTING_COOL_RATE = BUILDER
            .comment("Degrees per tick the smelting furnace cools down when the target is lower.")
            .defineInRange("smeltingCoolRate", 1.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue SMELTING_WASTE_HEAT_FRACTION = BUILDER
            .comment("Fraction of the furnace temperature provided to adjacent TFC crucibles as waste heat.")
            .defineInRange("smeltingWasteHeatFraction", 0.85, 0.0, 1.0);

    // Converting furnace
    public static final ModConfigSpec.DoubleValue CONVERTING_FURNACE_HAZARD_RADIUS = BUILDER
            .comment("Radius of the local sulfur dioxide cloud when the converting furnace has no complete exhaust network.")
            .defineInRange("convertingFurnaceHazardRadius", 6.0, 0.0, 32.0);

    // Animal carcass / butchering
    public static final ModConfigSpec.IntValue CARCASS_MIN_HUNGER = BUILDER
            .comment("Minimum food level required to butcher a carcass. 3 = three hunger bars.")
            .defineInRange("carcassMinHunger", 3, 0, 20);

    public static final ModConfigSpec.IntValue CARCASS_PROGRESS = BUILDER
            .comment("Base progress required to extract one item from a carcass. The actual value varies by +/-10% per carcass.")
            .defineInRange("carcassProgress", 100, 1, 1000);

    public static final ModConfigSpec.IntValue CARCASS_KNIFE_EFFICIENCY = BUILDER
            .comment("Progress added per right-click with a knife. With the default 25, one item takes about four clicks.")
            .defineInRange("carcassKnifeEfficiency", 25, 1, 1000);

    public static final ModConfigSpec.DoubleValue CARCASS_EXHAUSTION = BUILDER
            .comment("Exhaustion added per knife use on a carcass.")
            .defineInRange("carcassExhaustion", 1.0, 0.0, 40.0);

    public static final ModConfigSpec.IntValue CARCASS_BUTCHER_EFFICIENCY = BUILDER
            .comment("Progress added per right-click when butchering on a butcher's block. Higher than the ground carcass, so the table is faster.")
            .defineInRange("carcassButcherEfficiency", 40, 1, 1000);

    public static final ModConfigSpec.DoubleValue CARCASS_BUTCHER_EXHAUSTION = BUILDER
            .comment("Exhaustion added per knife use at a butcher's block.")
            .defineInRange("carcassButcherExhaustion", 0.75, 0.0, 40.0);

    public static final ModConfigSpec.DoubleValue CARCASS_BUTCHER_BONUS_CHANCE = BUILDER
            .comment("Chance that an item butchered at a butcher's block is produced twice. 0.2 = one extra item per five, on average. Hides are never duplicated.")
            .defineInRange("carcassButcherBonusChance", 0.2, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CARCASS_SKINNING_FAT_BONUS_CHANCE = BUILDER
            .comment("Per successful cut with a Skinning knife, chance to additionally produce 1 animal fat. Applies on both the ground carcass and the butcher's block.")
            .defineInRange("carcassSkinningFatBonusChance", 0.4, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CARCASS_CUTTING_MEAT_BONUS_CHANCE = BUILDER
            .comment("Per successful cut with a Cutting knife, chance to additionally produce 1 raw meat of the carcass's own type. Applies on both the ground carcass and the butcher's block. Hides are never duplicated.")
            .defineInRange("carcassCuttingMeatBonusChance", 0.4, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CARCASS_BLOOD_PARTICLE_CHANCE = BUILDER
            .comment("Chance per butchering action to spawn a small red blood particle burst. 0 disables the effect.")
            .defineInRange("carcassBloodParticleChance", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CARCASS_STRENGTH_BONUS_PER_LEVEL = BUILDER
            .comment("Extra knife progress per Strength level. 0.5 = Strength I is 1.5x, Strength II is 2x, and so on.")
            .defineInRange("carcassStrengthBonusPerLevel", 0.5, 0.0, 5.0);

    // Carcass freshness / spoilage
    public static final ModConfigSpec.BooleanValue CARCASS_FRESHNESS_ENABLED = BUILDER
            .comment("Whether carcasses spoil over time. When false, the hidden carcass aging trait is removed and a carcass stays fresh forever.")
            .define("carcassFreshnessEnabled", true);

    public static final ModConfigSpec.DoubleValue CARCASS_AGING_DECAY_MODIFIER = BUILDER
            .comment("Hidden food trait multiplier applied to food inside a carcass. Higher = faster spoilage. With raw meat's 2.0 decay modifier, 4.0 gives about 2.75 TFC days until fully rotten and 1.4 days until stale.")
            .defineInRange("carcassAgingDecayModifier", 4.0, 1.0, 100.0);

    public static final ModConfigSpec.BooleanValue CARCASS_ICE_CELLAR_SLOWS_FRESHNESS = BUILDER
            .comment("Whether a placed carcass inside a valid ice cellar passes ice cellar preservation to its contents. This is the only way to extend carcass freshness.")
            .define("carcassIceCellarSlowsFreshness", true);

    public static final ModConfigSpec.BooleanValue CARCASS_RAT_ATTRACTION_ENABLED = BUILDER
            .comment("Whether stale and rotten carcasses attract TFC pests, and whether those pests steal food from the carcass.")
            .define("carcassRatAttractionEnabled", true);

    public static final ModConfigSpec.IntValue CARCASS_RAT_SUMMON_INTERVAL = BUILDER
            .comment("Ticks between rat summon attempts for a stale or rotten carcass. 1200 = one minute.")
            .defineInRange("carcassRatSummonInterval", 600, 20, 24000);

    public static final ModConfigSpec.DoubleValue CARCASS_RAT_SUMMON_CHANCE = BUILDER
            .comment("Chance per summon attempt to spawn a pest. Rotten carcasses use 1.5x this value.")
            .defineInRange("carcassRatSummonChance", 0.2, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CARCASS_RAT_CHAIN_CHANCE = BUILDER
            .comment("After one pest spawns, chance to immediately summon another one. This creates the occasional swarm.")
            .defineInRange("carcassRatChainChance", 0.35, 0.0, 1.0);

    public static final ModConfigSpec.IntValue CARCASS_RAT_CHAIN_MAX = BUILDER
            .comment("Maximum number of pests added by a single chain summon.")
            .defineInRange("carcassRatChainMax", 3, 1, 8);

    public static final ModConfigSpec.IntValue CARCASS_RAT_MAX_NEARBY = BUILDER
            .comment("If this many pests are already within 32 blocks, the carcass stops summoning more.")
            .defineInRange("carcassRatMaxNearby", 4, 1, 32);

    public static final ModConfigSpec.IntValue CARCASS_RAT_STEAL_INTERVAL = BUILDER
            .comment("Ticks between theft checks when a pest is next to a carcass. 100 = five seconds.")
            .defineInRange("carcassRatStealInterval", 100, 20, 24000);

    public static final ModConfigSpec.DoubleValue CARCASS_RAT_STEAL_CHANCE = BUILDER
            .comment("Chance per theft check that a nearby pest eats one food item from the carcass. Rotten carcasses use 1.5x this value.")
            .defineInRange("carcassRatStealChance", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue CARCASS_RAT_STEAL_RADIUS = BUILDER
            .comment("How close a pest must be to the carcass to steal food, in blocks.")
            .defineInRange("carcassRatStealRadius", 2.5, 0.5, 8.0);

    // Knife quenching
    public static final ModConfigSpec.BooleanValue KNIFE_QUENCH_REQUIRES_FORGING_TEMPERATURE = BUILDER
            .comment("Whether a knife must be heated to its metal's forging temperature before it can be quenched. When false, any temperature above 80 C works.")
            .define("knifeQuenchRequiresForgingTemperature", true);

    public static final ModConfigSpec.BooleanValue KNIFE_QUENCH_ALLOW_REQUENCH = BUILDER
            .comment("Whether a quenched knife can be reheated and quenched again to replace its trait.")
            .define("knifeQuenchAllowRequench", true);

    public static final ModConfigSpec.DoubleValue KNIFE_QUENCH_COMPLETE_TEMPERATURE = BUILDER
            .comment("Temperature at which a barrel quench finishes and the trait is applied. The knife is still much hotter than ambient at 100 C.")
            .defineInRange("knifeQuenchCompleteTemperature", 100.0, 0.0, 500.0);

    public static final ModConfigSpec.DoubleValue KNIFE_BARREL_QUENCH_COOLING_MULTIPLIER = BUILDER
            .comment("Multiplier for the cooling speed of every barrel quenching medium. 1.0 uses the medium values: water 120, brine 90, plant oil 45, tallow 30 C per right-click.")
            .defineInRange("knifeBarrelQuenchCoolingMultiplier", 1.0, 0.1, 10.0);

    // Tool heat treatment
    public static final ModConfigSpec.BooleanValue TOOL_CARBURIZE_REQUIRES_FORGING_TEMPERATURE = BUILDER
            .comment("Whether the anvil carburizing step requires the tool to be at its metal's forging temperature.")
            .define("toolCarburizeRequiresForgingTemperature", true);

    public static final ModConfigSpec.DoubleValue TOOL_TEMPER_MIN_TEMPERATURE = BUILDER
            .comment("Minimum temperature for a tempering quench. 210 C is the start of TFC's very hot band.")
            .defineInRange("toolTemperMinTemperature", 210.0, 0.0, 1600.0);

    public static final ModConfigSpec.DoubleValue TOOL_TEMPER_MAX_TEMPERATURE = BUILDER
            .comment("Maximum temperature for a tempering quench. Above this the tool is re-hardened instead of tempered.")
            .defineInRange("toolTemperMaxTemperature", 480.0, 0.0, 1600.0);

    public static final ModConfigSpec.DoubleValue TOOL_COLD_WORK_STEP_PERCENT = BUILDER
            .comment("Maximum durability gained per cold-forging step, as a percentage of the tool's base durability.")
            .defineInRange("toolColdWorkStepPercent", 5.0, 0.0, 50.0);

    public static final ModConfigSpec.IntValue TOOL_COLD_WORK_MAX_STEPS = BUILDER
            .comment("Maximum number of cold-forging steps on one copper-alloy tool.")
            .defineInRange("toolColdWorkMaxSteps", 4, 0, 20);

    public static final ModConfigSpec.DoubleValue TOOL_COLD_WORK_REQUIRED_DAMAGE_PERCENT = BUILDER
            .comment("A cold-forging step can only advance when the tool has lost at least this percentage of its maximum durability. 25 means the tool must be worn below 75% durability.")
            .defineInRange("toolColdWorkRequiredDamagePercent", 25.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue TOOL_COLD_WORK_REPAIR_PERCENT = BUILDER
            .comment("Durability restored per cold-forging step, as a percentage of the tool's maximum durability.")
            .defineInRange("toolColdWorkRepairPercent", 10.0, 0.0, 100.0);

    public static final ModConfigSpec.IntValue TOOL_COLD_WORK_HAMMER_DAMAGE = BUILDER
            .comment("Durability consumed from the offhand hammer per cold-forging step.")
            .defineInRange("toolColdWorkHammerDamage", 1, 0, 100);

    public static final ModConfigSpec.IntValue TOOL_UNBREAKING_MAX_LEVEL = BUILDER
            .comment("Maximum Unbreaking level the carburizing/tempering line will apply.")
            .defineInRange("toolUnbreakingMaxLevel", 3, 1, 5);

    public static final ModConfigSpec.DoubleValue TOOL_EDGE_FINISH_MAX_TEMPERATURE = BUILDER
            .comment("A clay-quenched tool must be below this temperature before the anvil finish applies Sharpness or Efficiency.")
            .defineInRange("toolEdgeFinishMaxTemperature", 210.0, 0.0, 1600.0);

    public static final ModConfigSpec.IntValue TOOL_EDGE_MAX_LEVEL = BUILDER
            .comment("Maximum Sharpness or Efficiency level the clay edge treatment will apply.")
            .defineInRange("toolEdgeMaxLevel", 3, 1, 5);

    // Bessemer converter (P2)
    public static final ModConfigSpec.IntValue BESSEMER_CONVERTER_BATCH_MB = BUILDER
            .comment("Minimum molten iron needed to start a batch, in mB. The player can smelt any amount from this up to the tank capacity; 1000 mB is 10 TFC ingots.")
            .defineInRange("bessemerConverterBatchMb", 1000, 100, 64000);

    public static final ModConfigSpec.IntValue BESSEMER_CONVERTER_TANK_CAPACITY = BUILDER
            .comment("Capacity of the converter input and output tanks, in mB. Default 4000 mB = 40 TFC ingots.")
            .defineInRange("bessemerConverterTankCapacity", 4000, 100, 64000);

    public static final ModConfigSpec.IntValue BESSEMER_CONVERTER_BLOW_TICKS = BUILDER
            .comment("Reference time for a full decarburization blow, in ticks. 6000 = 5 minutes. The overblow penalty is scaled from this value.")
            .defineInRange("bessemerConverterBlowTicks", 6000, 20, 24000);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_MIN_START_TEMPERATURE = BUILDER
            .comment("Minimum bath temperature before a blow can start, in C. The hot blast stove caps at charcoal 1350 / coal 1415, so 1300 lets either fuel preheat the charge; the blow then raises the bath to the working temperature.")
            .defineInRange("bessemerConverterMinStartTemperature", 1300.0, 500.0, 2000.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_WORKING_TEMPERATURE = BUILDER
            .comment("Temperature the exothermic blow climbs toward, in C. No external fuel is consumed while blowing.")
            .defineInRange("bessemerConverterWorkingTemperature", 1700.0, 1000.0, 2200.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_HEAT_RATE = BUILDER
            .comment("Degrees per tick the converter heats toward the hot blast stove or the working temperature.")
            .defineInRange("bessemerConverterHeatRate", 2.0, 0.1, 100.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_COOL_RATE = BUILDER
            .comment("Degrees per tick the converter cools when no hot blast stove is attached.")
            .defineInRange("bessemerConverterCoolRate", 1.0, 0.1, 100.0);

    // The original key name is kept so existing configs keep their value; this
    // range now belongs to cast iron, the cheap feed with no blast furnace cost.
    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_CARBON_MIN = BUILDER
            .comment("Minimum initial carbon percentage rolled for a new cast iron batch. Cheap cast iron starts high and needs a longer blow. Kept under the original key name for config compatibility.")
            .defineInRange("bessemerConverterCarbonMin", 3.6, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_CARBON_MAX = BUILDER
            .comment("Maximum initial carbon percentage rolled for a new cast iron batch.")
            .defineInRange("bessemerConverterCarbonMax", 4.5, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_PIG_IRON_CARBON_MIN = BUILDER
            .comment("Minimum initial carbon percentage rolled for a new pig iron batch. Pig iron costs a blast furnace, so it starts lower and needs a shorter blow than cast iron.")
            .defineInRange("bessemerConverterPigIronCarbonMin", 2.4, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_PIG_IRON_CARBON_MAX = BUILDER
            .comment("Maximum initial carbon percentage rolled for a new pig iron batch.")
            .defineInRange("bessemerConverterPigIronCarbonMax", 3.6, 0.0, 10.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_STEEL_INPUT_IMPURITY_SCALE = BUILDER
            .comment("Multiplier applied to rolled Si/P/S when finished steel is poured in as feed. 0.02 keeps phosphorus below 0.024% and sulfur below 0.003%. Manganese is not scaled because it is a normal steel alloying element. Set to 1.0 to use the same impurity ranges as iron.")
            .defineInRange("bessemerConverterSteelInputImpurityScale", 0.02, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_CARBON_BURN_RATE = BUILDER
            .comment("Carbon burn coefficient per tick. The actual drop is rate * (carbon + 0.05); 0.00072 reaches about 0.005% carbon in roughly 6000 ticks (5 minutes), independent of batch size.")
            .defineInRange("bessemerConverterCarbonBurnRate", 0.00072, 0.00001, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_WROUGHT_MAX_CARBON = BUILDER
            .comment("Carbon percentage at or below which the tapped fluid is wrought iron.")
            .defineInRange("bessemerConverterWroughtMaxCarbon", 0.10, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_STEEL_MAX_CARBON = BUILDER
            .comment("Carbon percentage at or below which the tapped fluid is steel. Above this it returns as cast iron.")
            .defineInRange("bessemerConverterSteelMaxCarbon", 2.0, 0.0, 6.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_WROUGHT_BAND_MIN = BUILDER
            .comment("Lower edge of the wrought iron target band. Inside the band the yield is 98%.")
            .defineInRange("bessemerConverterWroughtBandMin", 0.02, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_WROUGHT_BAND_MAX = BUILDER
            .comment("Upper edge of the wrought iron target band.")
            .defineInRange("bessemerConverterWroughtBandMax", 0.08, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_STEEL_BAND_MIN = BUILDER
            .comment("Lower edge of the steel target band. Inside the band the yield is 98%. Steel poured in as converter feed also rolls its starting carbon inside this band.")
            .defineInRange("bessemerConverterSteelBandMin", 0.35, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_STEEL_BAND_MAX = BUILDER
            .comment("Upper edge of the steel target band.")
            .defineInRange("bessemerConverterSteelBandMax", 0.75, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_SILICON_MIN = BUILDER
            .comment("Minimum initial silicon percentage rolled for a new batch. Silicon contributes heat during the blow.")
            .defineInRange("bessemerConverterSiliconMin", 0.4, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_SILICON_MAX = BUILDER
            .comment("Maximum initial silicon percentage rolled for a new batch.")
            .defineInRange("bessemerConverterSiliconMax", 2.0, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_MANGANESE_MIN = BUILDER
            .comment("Minimum initial manganese percentage rolled for a new batch.")
            .defineInRange("bessemerConverterManganeseMin", 0.2, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_MANGANESE_MAX = BUILDER
            .comment("Maximum initial manganese percentage rolled for a new batch.")
            .defineInRange("bessemerConverterManganeseMax", 0.8, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_PHOSPHORUS_MIN = BUILDER
            .comment("Minimum initial phosphorus percentage rolled for a new batch. P3 uses it for the basic-lining dephosphorization step.")
            .defineInRange("bessemerConverterPhosphorusMin", 0.02, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_PHOSPHORUS_MAX = BUILDER
            .comment("Maximum initial phosphorus percentage rolled for a new batch.")
            .defineInRange("bessemerConverterPhosphorusMax", 1.2, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_SULFUR_MIN = BUILDER
            .comment("Minimum initial sulfur percentage rolled for a new batch.")
            .defineInRange("bessemerConverterSulfurMin", 0.02, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_SULFUR_MAX = BUILDER
            .comment("Maximum initial sulfur percentage rolled for a new batch.")
            .defineInRange("bessemerConverterSulfurMax", 0.15, 0.0, 5.0);

    public static final ModConfigSpec.IntValue BESSEMER_CONVERTER_FLUX_PER_TAP = BUILDER
            .comment("Maximum flux items consumed per tap in P2. P3 will make basic-lining flux remove phosphorus.")
            .defineInRange("bessemerConverterFluxPerTap", 1, 0, 16);

    public static final ModConfigSpec.BooleanValue BESSEMER_CONVERTER_SHOW_PORT_PARTICLES = BUILDER
            .comment("Whether an idle converter shows small coloured dust above its fixed ports: cyan = input (left), orange = output (right).")
            .define("bessemerConverterShowPortParticles", true);

    public static final ModConfigSpec.IntValue BESSEMER_CONVERTER_MAX_AIR_TICKS = BUILDER
            .comment("Maximum air ticks the converter can store from TFC bellows. Each bellows push adds 200; the blow consumes one per tick when no hot blast stove is supplying air.")
            .defineInRange("bessemerConverterMaxAirTicks", 4000, 200, 64000);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_SOLIDIFICATION_TEMPERATURE = BUILDER
            .comment("If a loaded batch cools below this temperature with no air supply, it freezes: the molten metal is cleared and a placeholder frozen slag item is produced for future recycling. Default 1100 C.")
            .defineInRange("bessemerConverterSolidificationTemperature", 1100.0, 0.0, 2000.0);

    // Bessemer converter alloying (P5)
    public static final ModConfigSpec.IntValue BESSEMER_CONVERTER_ALLOY_TICKS = BUILDER
            .comment("Ticks the converter stirs after nickel and black bronze are charged. 100 = 5 seconds. Air is required while stirring.")
            .defineInRange("bessemerConverterAlloyTicks", 100, 20, 2400);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_NICKEL_MIN = BUILDER
            .comment("Minimum nickel fraction of the total bath for a valid TFC weak steel alloy, as a fraction (0.15 = 15%).")
            .defineInRange("bessemerConverterAlloyNickelMin", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_NICKEL_MAX = BUILDER
            .comment("Maximum nickel fraction of the total bath for a valid TFC weak steel alloy.")
            .defineInRange("bessemerConverterAlloyNickelMax", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_BRONZE_MIN = BUILDER
            .comment("Minimum black bronze fraction of the total bath for a valid TFC weak steel alloy.")
            .defineInRange("bessemerConverterAlloyBronzeMin", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_BRONZE_MAX = BUILDER
            .comment("Maximum black bronze fraction of the total bath for a valid TFC weak steel alloy.")
            .defineInRange("bessemerConverterAlloyBronzeMax", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_CARBON_MIN = BUILDER
            .comment("Lower edge of the high carbon band, in percent carbon. Tapping inside this band yields tfc:metal/high_carbon_black_steel; outside it yields weak steel.")
            .defineInRange("bessemerConverterAlloyCarbonMin", 0.80, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_CARBON_MAX = BUILDER
            .comment("Upper edge of the high carbon band, in percent carbon.")
            .defineInRange("bessemerConverterAlloyCarbonMax", 1.20, 0.0, 5.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_MIN_TEMPERATURE = BUILDER
            .comment("Minimum bath temperature, in C, before nickel and black bronze can be stirred in.")
            .defineInRange("bessemerConverterAlloyMinTemperature", 1400.0, 500.0, 2000.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_CHILL_PER_INGOT = BUILDER
            .comment("Degrees the bath loses when each alloy ingot melts into it.")
            .defineInRange("bessemerConverterAlloyChillPerIngot", 12.0, 0.0, 100.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_MAX_CHILL = BUILDER
            .comment("Maximum total ingot chill for one alloying step. Blue/red steel use about 30 ingots, so the cap keeps a normal 1700 C bath from freezing.")
            .defineInRange("bessemerConverterAlloyMaxChill", 120.0, 0.0, 1000.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_YIELD_MIN = BUILDER
            .comment("Minimum alloy tap yield (0.90 = 90%). The loss becomes slag.")
            .defineInRange("bessemerConverterAlloyYieldMin", 0.90, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_YIELD_MAX = BUILDER
            .comment("Best alloy tap yield (0.95 = 95%), before overblow / phosphorus / sulfur penalties.")
            .defineInRange("bessemerConverterAlloyYieldMax", 0.95, 0.0, 1.0);

    // Blue / red steel have four bath components (TFC weak_blue_steel and
    // weak_red_steel use the same numeric bands, only the item types differ).
    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_STEEL_MIN = BUILDER
            .comment("Minimum steel fraction for blue/red steel, matching TFC weak_blue/weak_red steel.")
            .defineInRange("bessemerConverterAlloyAdvancedSteelMin", 0.20, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_STEEL_MAX = BUILDER
            .comment("Maximum steel fraction for blue/red steel.")
            .defineInRange("bessemerConverterAlloyAdvancedSteelMax", 0.25, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_PRIMARY_MIN = BUILDER
            .comment("Minimum black steel fraction for blue/red steel (TFC: 0.50-0.55).")
            .defineInRange("bessemerConverterAlloyAdvancedPrimaryMin", 0.50, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_PRIMARY_MAX = BUILDER
            .comment("Maximum black steel fraction for blue/red steel.")
            .defineInRange("bessemerConverterAlloyAdvancedPrimaryMax", 0.55, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_SECONDARY_MIN = BUILDER
            .comment("Minimum secondary alloy fraction for blue/red steel (bismuth bronze or brass).")
            .defineInRange("bessemerConverterAlloyAdvancedSecondaryMin", 0.10, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_SECONDARY_MAX = BUILDER
            .comment("Maximum secondary alloy fraction for blue/red steel.")
            .defineInRange("bessemerConverterAlloyAdvancedSecondaryMax", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_TERTIARY_MIN = BUILDER
            .comment("Minimum tertiary alloy fraction for blue/red steel (sterling silver or rose gold).")
            .defineInRange("bessemerConverterAlloyAdvancedTertiaryMin", 0.10, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue BESSEMER_CONVERTER_ALLOY_ADVANCED_TERTIARY_MAX = BUILDER
            .comment("Maximum tertiary alloy fraction for blue/red steel.")
            .defineInRange("bessemerConverterAlloyAdvancedTertiaryMax", 0.15, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue ANIMAL_ENVIRONMENT = BUILDER
        .define("animalEnvironmentEnabled", true);
    public static final ModConfigSpec.BooleanValue ANIMAL_HEAT_ENABLED = BUILDER
        .define("animalEnvironmentHeatEnabled", true);
    public static final ModConfigSpec.DoubleValue ANIMAL_HEAT_SHADE_BONUS = BUILDER
        .defineInRange("animalEnvironmentMaxShadeBonus", 8.0, 0.0, 20.0);
    public static final ModConfigSpec.BooleanValue ANIMAL_HEAT_WIND = BUILDER
        .define("animalEnvironmentHeatWindCooling", false);
    public static final ModConfigSpec.BooleanValue ANIMAL_HEAT_HUMIDITY = BUILDER
        .define("animalEnvironmentHumidityEnabled", true);
    public static final ModConfigSpec.BooleanValue ANIMAL_HEAT_WAVES = BUILDER
        .define("animalEnvironmentHeatWavesEnabled", false);
    public static final ModConfigSpec.DoubleValue ANIMAL_HEAT_WAVE_BONUS = BUILDER
        .defineInRange("animalEnvironmentHeatWaveBonus", 5.0, 0.0, 20.0);
    public static final ModConfigSpec.BooleanValue ANIMAL_HEAT_BREEDING = BUILDER
        .define("animalEnvironmentHeatBreedingRestriction", false);
    public static final ModConfigSpec.BooleanValue ANIMAL_HEAT_DEATH = BUILDER
        .define("animalEnvironmentExtremeHeatDeathEnabled", false);
    public static final ModConfigSpec.DoubleValue ANIMAL_HEAT_DEATH_CHANCE = BUILDER
        .defineInRange("animalEnvironmentExtremeHeatDeathChance", 0.10, 0.0, 1.0);
    public static final ModConfigSpec.IntValue ANIMAL_HEAT_EXTREME_DAYS = BUILDER
        .defineInRange("animalEnvironmentExtremeHeatDays", 3, 1, 30);
    public static final ModConfigSpec.BooleanValue ANIMAL_ALLOW_GREENHOUSE = BUILDER
        .define("animalEnvironmentAllowGreenhouse", true);
    public static final ModConfigSpec.IntValue ANIMAL_FULL_INSULATION_HEIGHT = BUILDER
        .defineInRange("animalEnvironmentFullInsulationHeight", 4, 1, 16);
    public static final ModConfigSpec.IntValue ANIMAL_MAX_ROOF_HEIGHT = BUILDER
        .defineInRange("animalEnvironmentMaxRoofHeight", 8, 1, 32);
    public static final ModConfigSpec.DoubleValue ANIMAL_SHELTER_BONUS = BUILDER
        .defineInRange("animalEnvironmentMaxShelterBonus", 10.0, 0.0, 15.0);
    public static final ModConfigSpec.DoubleValue ANIMAL_PET_COMFORT_BONUS = BUILDER
        .defineInRange("animalEnvironmentPetComfortBonus", 8.0, 0.0, 15.0);
    public static final ModConfigSpec.DoubleValue ANIMAL_WET_PENALTY = BUILDER
        .defineInRange("animalEnvironmentWetnessPenalty", 8.0, 0.0, 20.0);
    public static final ModConfigSpec.DoubleValue ANIMAL_FAMILIARITY_FLOOR = BUILDER
        .defineInRange("animalEnvironmentFamiliarityFloor", 0.10, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ANIMAL_PRODUCT_MULTIPLIER = BUILDER
        .comment("Extra cooldown scales with cold stress and is capped at the original cooldown.")
        .defineInRange("animalEnvironmentProductCooldownMultiplier", 1.0, 0.0, 5.0);
    public static final ModConfigSpec.IntValue ANIMAL_EXTREME_DAYS = BUILDER
        .comment("Continuous loaded TFC days at extreme cold pressure before death rolls begin.")
        .defineInRange("animalEnvironmentExtremeColdDays", 3, 1, 30);
    public static final ModConfigSpec.BooleanValue ANIMAL_EXTREME_DEATH = BUILDER
        .define("animalEnvironmentExtremeColdDeathEnabled", true);
    public static final ModConfigSpec.DoubleValue ANIMAL_DEATH_CHANCE = BUILDER
        .defineInRange("animalEnvironmentExtremeColdDeathChance", 0.10, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue ANIMAL_PET_DEATH = BUILDER
        .define("animalEnvironmentPetDeathEnabled", true);

    public static final ModConfigSpec.BooleanValue TRADE_QUALITY_ENABLED = BUILDER
        .comment("Assign or transfer stars to newly produced livestock goods.")
        .define("tradeQualityEnabled", true);

    public static final ModConfigSpec.DoubleValue TRADE_QUALITY_COPPER_FAMILIARITY = BUILDER
        .comment("Minimum TFC familiarity for copper quality. The highest qualifying tier wins.")
        .defineInRange("tradeQualityCopperFamiliarity", 0.40, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue TRADE_QUALITY_IRON_FAMILIARITY = BUILDER
        .comment("Minimum TFC familiarity for iron quality.")
        .defineInRange("tradeQualityIronFamiliarity", 0.65, 0.0, 1.0);

    public static final ModConfigSpec.DoubleValue TRADE_QUALITY_STEEL_FAMILIARITY = BUILDER
        .comment("Minimum TFC familiarity for steel quality.")
        .defineInRange("tradeQualitySteelFamiliarity", 0.90, 0.0, 1.0);

    public static final ModConfigSpec.IntValue COMMERCIAL_MILK_LIFETIME_DAYS = BUILDER
        .comment("Shelf life of newly bottled milk in TFC calendar days.")
        .defineInRange("commercialMilkLifetimeDays", 3, 1, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue COMMERCIAL_MILK_QUALITY_NONE = BUILDER
        .comment("Relative weight of a batch with no stars. If all four weights are zero, the batch has no stars.")
        .defineInRange("commercialMilkQualityNone", 55, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue COMMERCIAL_MILK_QUALITY_COPPER = BUILDER
        .defineInRange("commercialMilkQualityCopper", 25, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue COMMERCIAL_MILK_QUALITY_IRON = BUILDER
        .defineInRange("commercialMilkQualityIron", 15, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue COMMERCIAL_MILK_QUALITY_STEEL = BUILDER
        .defineInRange("commercialMilkQualitySteel", 5, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.EnumValue<TradeLimitCalculator.Mode> TRADE_LIMIT_MODE = BUILDER
        .comment("Rule used by formal trade posts.")
        .defineEnum("tradeLimitMode", TradeLimitCalculator.Mode.DYNAMIC_PRICE);

    public static final ModConfigSpec.IntValue TRADE_REGION_SIZE = BUILDER
        .comment("Region width in chunks. Changing it starts a separate set of regional accounts.")
        .defineInRange("tradeRegionSizeChunks", 32, 1, 1024);

    public static final ModConfigSpec.IntValue TRADE_MONTH_DAYS = BUILDER
        .comment("Zero uses the TFC calendar month. Positive values use fixed windows in TFC days.")
        .defineInRange("tradeLimitMonthDays", 0, 0, 3650);

    public static final ModConfigSpec.IntValue TRADE_REGION_COIN_CAP = BUILDER
        .comment("Base regional monthly payout cap in coins.")
        .defineInRange("tradeRegionMonthlyCoinCap", 200, 1, 100000000);

    public static final ModConfigSpec.BooleanValue TRADE_REGION_CAP_ENABLED = BUILDER
        .comment("Apply the regional payout cap, including in NONE mode.")
        .define("tradeRegionCapEnabled", true);

    public static final ModConfigSpec.BooleanValue TRADE_REGION_CAP_STOPS_ALL = BUILDER
        .comment("Close purchases and exchanges too when the regional cap is exhausted.")
        .define("tradeRegionCapStopsAllTrades", false);

    public static final ModConfigSpec.EnumValue<TradeLimitCalculator.Scope> TRADE_SELL_SCOPE = BUILDER
        .comment("Dynamic sale tiers can count the player's sales or all sales in the region.")
        .defineEnum("tradeSellCountScope", TradeLimitCalculator.Scope.PLAYER);

    public static final ModConfigSpec.IntValue TRADE_HALF_AFTER = BUILDER
        .comment("Successful sales before half-price.")
        .defineInRange("tradeDynamicHalfAfter", 10, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue TRADE_ONE_COIN_AFTER = BUILDER
        .comment("Successful sales before the fixed one-coin tier.")
        .defineInRange("tradeDynamicOneCoinAfter", 15, 0, Integer.MAX_VALUE);

    public static final ModConfigSpec.EnumValue<TradeLimitCalculator.ScaleMode> TRADE_SCALE_MODE = BUILDER
        .comment("Player scaling curve.")
        .defineEnum("tradePlayerScaleMode", TradeLimitCalculator.ScaleMode.LINEAR);

    public static final ModConfigSpec.DoubleValue TRADE_SCALE_STEP = BUILDER
        .comment("Linear multiplier added per additional player.")
        .defineInRange("tradePlayerScaleStep", 1.0, 0.0, 16.0);

    public static final ModConfigSpec.DoubleValue TRADE_SCALE_MAX = BUILDER
        .comment("Maximum player multiplier.")
        .defineInRange("tradePlayerScaleMax", 4.0, 1.0, 16.0);

    public static final ModConfigSpec.EnumValue<TradeLimitCalculator.PlayerScope> TRADE_PLAYER_SCOPE = BUILDER
        .comment("Count online players in the shop region or across the server.")
        .defineEnum("tradePlayerCountScope", TradeLimitCalculator.PlayerScope.REGION);

    public static final ModConfigSpec.BooleanValue TRADE_SCALE_BUY = BUILDER
        .comment("Scale purchase prices.")
        .define("tradeScaleBuyPrices", true);

    public static final ModConfigSpec.BooleanValue TRADE_SCALE_SELL_COUNT = BUILDER
        .comment("Scale sale bundle sizes.")
        .define("tradeScaleSellCounts", true);

    public static final ModConfigSpec.BooleanValue TRADE_SCALE_SELL_PAYOUT = BUILDER
        .comment("Scale sale payouts.")
        .define("tradeScaleSellPayouts", true);

    public static final ModConfigSpec.BooleanValue TRADE_SCALE_CAP = BUILDER
        .comment("Scale the regional monthly payout cap.")
        .define("tradeScaleRegionCap", true);

    public static final ModConfigSpec.BooleanValue TRADE_SCALE_BARTER = BUILDER
        .comment("Scale the material requirements for compost barter in player-scaled mode.")
        .define("tradeScaleBarterCounts", true);

    public static final ModConfigSpec.DoubleValue TRADE_SHOP_BASE_CHANCE = BUILDER
        .defineInRange("tradeShopBaseChance", 0.30, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue TRADE_SHOP_CHANCE_STEP = BUILDER
        .defineInRange("tradeShopChanceStep", 0.30, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue TRADE_SHOP_MAX_CHANCE = BUILDER
        .defineInRange("tradeShopMaxChance", 1.0, 0.0, 1.0);
    public static final ModConfigSpec.BooleanValue TRADE_MERCHANT_INVULNERABLE = BUILDER
        .comment("Whether merchants are immune to damage. Merchants never drop items or experience.")
        .define("tradeMerchantInvulnerable", true);
    public static final ModConfigSpec.DoubleValue TRADE_WILD_DAILY_CHANCE = BUILDER
        .defineInRange("tradeWildDailyChance", 0.10, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue TRADE_WILD_REGION_CHANCE = BUILDER
        .defineInRange("tradeWildRegionChance", 0.10, 0.0, 1.0);
    public static final ModConfigSpec.IntValue TRADE_WILD_PER_DAY_LIMIT = BUILDER
        .defineInRange("tradeWildPerDayLimit", 1, 1, 64);
    public static final ModConfigSpec.BooleanValue TRADE_WILD_SITE_PREVIEW = BUILDER
        .comment("Show newly built wild camp coordinates in chat for testing.")
        .define("tradeWildSitePreview", false);
    public static final ModConfigSpec.BooleanValue TRADE_DAILY_DEMAND_ENABLED = BUILDER
        .comment("Show daily category bonuses on regular trade post buyback offers.")
        .define("tradeDailyDemandEnabled", true);
    // High-temperature compost tower v3
    public static final ModConfigSpec.IntValue COMPOST_TOWER_BATCH_TICKS = BUILDER
        .defineInRange("compostTowerBatchTicks", 24000, 1, 2400000);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_WATER_CAPACITY = BUILDER
        .defineInRange("compostTowerWaterCapacity", 4000, 1000, 32000);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_WATER_PER_BATCH = BUILDER
        .defineInRange("compostTowerWaterPerBatch", 1000, 1, 32000);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_SPRAY_WATER_PER_TICK = BUILDER
        .defineInRange("compostTowerSprayWaterPerTick", 5, 1, 32000);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_SPRAY_COOLING = BUILDER
        .defineInRange("compostTowerSprayCooling", 0.06, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_FIREBOX_HEATING = BUILDER
        .defineInRange("compostTowerFireboxHeating", 0.06, 0.0, 10.0);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_FUEL_MULTIPLIER = BUILDER
        .defineInRange("compostTowerFuelMultiplier", 10, 1, 1000);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_BASE_HEAT = BUILDER
        .defineInRange("compostTowerBaseHeat", 0.06, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_BASE_LOSS = BUILDER
        .defineInRange("compostTowerBaseLoss", 0.0018, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_POWERED_HEAT = BUILDER
        .defineInRange("compostTowerPoweredHeat", 0.10, 0.0, 10.0);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_POWERED_LOSS = BUILDER
        .defineInRange("compostTowerPoweredLoss", 0.0032, 0.0, 1.0);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_TEMPERATURE_BAND_MIN = BUILDER
        .defineInRange("compostTowerTemperatureBandMin", 40, -100, 200);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_TEMPERATURE_BAND_MAX = BUILDER
        .defineInRange("compostTowerTemperatureBandMax", 70, -100, 200);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_COMPACTION_PER_TICK = BUILDER
        .defineInRange("compostTowerCompactionPerTick", 0.01, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_TURN_HEAT = BUILDER
        .defineInRange("compostTowerTurnHeat", 6.0, 0.0, 100.0);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_POWER_TURN_INTERVAL = BUILDER
        .defineInRange("compostTowerPowerTurnInterval", 4000, 1, 2400000);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_POWERED_RATIO_MIN = BUILDER
        .defineInRange("compostTowerPoweredRatioMin", 12, 8, 16);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_POWERED_RATIO_MAX = BUILDER
        .defineInRange("compostTowerPoweredRatioMax", 20, 16, 24);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_BASE_OUTPUT = BUILDER
        .defineInRange("compostTowerBaseOutput", 8, 1, 64);

    public static final ModConfigSpec.IntValue COMPOST_TOWER_MOISTURE_BAND_MIN = BUILDER
        .defineInRange("compostTowerMoistureBandMin", 40, 0, 100);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_MOISTURE_BAND_MAX = BUILDER
        .defineInRange("compostTowerMoistureBandMax", 90, 0, 100);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_COMPACTION_BAND_MAX = BUILDER
        .defineInRange("compostTowerCompactionBandMax", 70, 0, 100);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_CRISIS_WARNING_TICKS = BUILDER
        .defineInRange("compostTowerCrisisWarningTicks", 200, 1, 12000);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_CRISIS_TOLERANCE_MIN = BUILDER
        .defineInRange("compostTowerCrisisToleranceMin", 0.20, 0.01, 1.0);
    public static final ModConfigSpec.DoubleValue COMPOST_TOWER_CRISIS_TOLERANCE_MAX = BUILDER
        .defineInRange("compostTowerCrisisToleranceMax", 0.30, 0.01, 1.0);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_CRISIS_STABLE_TICKS = BUILDER
        .defineInRange("compostTowerCrisisStableTicks", 100, 1, 12000);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_CRISIS_NOTIFY_RADIUS = BUILDER
        .defineInRange("compostTowerCrisisNotifyRadius", 32, 0, 128);
    public static final ModConfigSpec.BooleanValue COMPOST_TOWER_CRISIS_NOTIFY_OWNER = BUILDER
        .define("compostTowerCrisisNotifyOwner", true);
    public static final ModConfigSpec.BooleanValue COMPOST_TOWER_RAT_RAID_ENABLED = BUILDER
        .define("compostTowerRatRaidEnabled", true);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_RAT_COUNT_MIN = BUILDER
        .defineInRange("compostTowerRatCountMin", 4, 1, 32);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_RAT_COUNT_MAX = BUILDER
        .defineInRange("compostTowerRatCountMax", 6, 1, 32);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_RAT_SEARCH_RADIUS = BUILDER
        .defineInRange("compostTowerRatSearchRadius", 64, 1, 128);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_RAT_THEFT_CAP = BUILDER
        .defineInRange("compostTowerRatTheftCap", 6, 0, 32);
    public static final ModConfigSpec.IntValue COMPOST_TOWER_RAT_LIFETIME_TICKS = BUILDER
        .defineInRange("compostTowerRatLifetimeTicks", 1200, 1, 12000);

    public static final ModConfigSpec.IntValue ALGAE_POND_CONSUME_N = BUILDER
        .defineInRange("algaePondConsumeN", 8, 0, 100);
    public static final ModConfigSpec.IntValue ALGAE_POND_CONSUME_P = BUILDER
        .defineInRange("algaePondConsumeP", 2, 0, 100);
    public static final ModConfigSpec.IntValue ALGAE_POND_CONSUME_K = BUILDER
        .defineInRange("algaePondConsumeK", 2, 0, 100);
    public static final ModConfigSpec.IntValue ALGAE_POND_LOW_P = BUILDER
        .defineInRange("algaePondLowPThreshold", 3, 1, 100);
    public static final ModConfigSpec.IntValue ALGAE_POND_LOW_K = BUILDER
        .defineInRange("algaePondLowKThreshold", 3, 1, 100);
    public static final ModConfigSpec.IntValue ALGAE_POND_AERATION_TICKS = BUILDER
        .defineInRange("algaePondAerationTicks", 24_000, 100, 240_000);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_ENRICH_UPTAKE = BUILDER
        .defineInRange("algaePondEnrichmentUptakePerDay", 12.0, 0.1, 100.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_HARMFUL_CHANCE = BUILDER
        .defineInRange("algaePondHarmfulChance", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_GROWTH_RATE = BUILDER
        .defineInRange("algaePondGrowthRate", 1.1, 0.05, 5.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_INOCULUM = BUILDER
        .defineInRange("algaePondInoculum", 0.05, 0.01, 0.5);
    public static final ModConfigSpec.IntValue ALGAE_POND_ASH_REPLACEMENT_TICKS = BUILDER
        .defineInRange("algaePondAshReplacementTicks", 24000, 1, 240000);
    public static final ModConfigSpec.IntValue POND_MAX_AREA = BUILDER.defineInRange("algaePondMaxArea", 256, 1, 1024);
    public static final ModConfigSpec.IntValue POND_MAX_DEPTH = BUILDER.defineInRange("algaePondMaxDepth", 8, 1, 16);
    public static final ModConfigSpec.IntValue POND_MAX_RIM = BUILDER.defineInRange("algaePondMaxRim", 128, 8, 256);
    public static final ModConfigSpec.IntValue ALGAE_POND_FISH_GENERATION_TICKS = BUILDER
        .defineInRange("algaePondFishGenerationTicks", 48_000, 100, 240_000);
    public static final ModConfigSpec.BooleanValue ALGAE_POND_FISH_FAST_TEST = BUILDER
        .define("algaePondFishFastTest", true);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_GENERALIST_GENERATION_MULTIPLIER = BUILDER
        .defineInRange("algaePondFishGeneralistGenerationMultiplier", 1.5, 1.0, 5.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_FATTY_FAT_CHANCE = BUILDER
        .defineInRange("algaePondFishFattyFatChance", 0.7, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_FATTY_MAW_CHANCE = BUILDER
        .defineInRange("algaePondFishFattyMawChance", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_MAW_FAT_CHANCE = BUILDER
        .defineInRange("algaePondFishMawFatChance", 0.15, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_MAW_MAW_CHANCE = BUILDER
        .defineInRange("algaePondFishMawMawChance", 0.7, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_GENERALIST_FAT_CHANCE = BUILDER
        .defineInRange("algaePondFishGeneralistFatChance", 0.6, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_GENERALIST_MAW_CHANCE = BUILDER
        .defineInRange("algaePondFishGeneralistMawChance", 0.6, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_SMALL_MULTIPLIER = BUILDER
        .defineInRange("algaePondFishSmallMultiplier", 0.6, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_LARGE_MULTIPLIER = BUILDER
        .defineInRange("algaePondFishLargeMultiplier", 1.1, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_DENSITY_PENALTY = BUILDER
        .defineInRange("algaePondFishDensityPenalty", 0.3, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_WATER_PENALTY = BUILDER
        .defineInRange("algaePondFishWaterPenalty", 0.7, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_DISEASE_PENALTY = BUILDER
        .defineInRange("algaePondFishDiseasePenalty", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_FEED_BONUS = BUILDER
        .defineInRange("algaePondFishFeedBonus", 1.1, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue ALGAE_POND_FISH_HUNGER_PENALTY = BUILDER
        .defineInRange("algaePondFishHungerPenalty", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.IntValue ALGAE_POND_FISH_PER_WATER = BUILDER
        .defineInRange("algaePondFishPerWater", 4, 1, 13);

    static final ModConfigSpec SPEC = BUILDER.build();
}
