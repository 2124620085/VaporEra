package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.sawmill.SawmillBlock;
import com.vaporeora.vaporeoramod.content.sawmill.SawmillPileBlock;
import com.vaporeora.vaporeoramod.content.animal.ButcherBlock;
import com.vaporeora.vaporeoramod.content.animal.CarcassBlock;
import com.vaporeora.vaporeoramod.content.animal.CarcassPartBlock;
import com.vaporeora.vaporeoramod.content.animal.environment.StrawBeddingBlock;
import com.vaporeora.vaporeoramod.content.animal.environment.AnimalWaterTroughBlock;
import com.vaporeora.vaporeoramod.content.animal.environment.AnimalAirDuctBlock;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaeMatBlock;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondControllerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondSedimentBlock;
import com.vaporeora.vaporeoramod.content.agriculture.pond.PondRoeBlock;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerTopBlock;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerPartBlock;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ColdTankBlock;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarColdTankBlock;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarControllerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarDryerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ElectricGreenhouseControllerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxBlock;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseControllerBlock;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhousePortBlock;
import com.vaporeora.vaporeoramod.content.energy.CreativeEnergyBlock;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.DripEmitterBlock;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankBlock;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertilizerPipeBlock;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.SmartDripEmitterBlock;
import com.vaporeora.vaporeoramod.content.agriculture.niter.NiterFieldBlock;
import com.vaporeora.vaporeoramod.content.agriculture.niter.NiterPileBlock;
import com.vaporeora.vaporeoramod.content.agriculture.niter.RichNitrateSoilBlock;
import com.vaporeora.vaporeoramod.content.agriculture.pest.RatBaitStationBlock;
import com.vaporeora.vaporeoramod.content.breath.AirVentBlock;
import com.vaporeora.vaporeoramod.content.breath.BreathEnvironment;
import com.vaporeora.vaporeoramod.content.breath.HandFanBlock;
import com.vaporeora.vaporeoramod.content.breath.OxygenTentBlock;
import com.vaporeora.vaporeoramod.content.breath.SafetyLampBlock;
import com.vaporeora.vaporeoramod.content.breath.TentDoorBlock;
import com.vaporeora.vaporeoramod.content.breath.TentWallBlock;
import com.vaporeora.vaporeoramod.content.breath.WindCowlBlock;
import com.vaporeora.vaporeoramod.content.casting.MetalCondenserBlock;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnBlock;
import com.vaporeora.vaporeoramod.content.food.canning.RetortBlock;
import com.vaporeora.vaporeoramod.content.food.drying.DryingKilnBlock;
import com.vaporeora.vaporeoramod.content.food.tinning.TinningPotBlock;
import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenBlock;
import com.vaporeora.vaporeoramod.content.charcoal.KilnOutputPortBlock;
import com.vaporeora.vaporeoramod.content.fuel.OilFillerBlock;
import com.vaporeora.vaporeoramod.content.hammer.HammerAnvilBlock;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerBlock;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerBlockEntity;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveBlock;
import com.vaporeora.vaporeoramod.content.minesupport.DecorativeSupportPillarBlock;
import com.vaporeora.vaporeoramod.content.minesupport.MineSupportTier;
import com.vaporeora.vaporeoramod.content.minesupport.TieredSupportBeamBlock;
import com.vaporeora.vaporeoramod.content.minesupport.TieredSupportBeamBlockEntity;
import com.vaporeora.vaporeoramod.content.roasting.LeachingVatBlock;
import com.vaporeora.vaporeoramod.content.roasting.RoastingFurnaceBlock;
import com.vaporeora.vaporeoramod.content.roasting.RoastingFurnaceTopBlock;
import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceBlock;
import com.vaporeora.vaporeoramod.content.FurnaceExtensionBlock;
import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceTopBlock;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlock;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleBlock;
import com.vaporeora.vaporeoramod.content.crucible.LargeCruciblePartBlock;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleLidBlock;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterFrameBlock;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceBlock;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceTopBlock;
import com.vaporeora.vaporeoramod.content.smoke.AshCanBlock;
import com.vaporeora.vaporeoramod.content.smoke.SmokeDustChamberBlock;
import com.vaporeora.vaporeoramod.content.smoke.SmokePipeBlock;
import com.vaporeora.vaporeoramod.content.smoke.SmokeVentBlock;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import com.vaporeora.vaporeoramod.content.trade.TestTradePostBlock;
import com.vaporeora.vaporeoramod.content.trade.TradePostBlock;
import com.vaporeora.vaporeoramod.content.trade.TradeTier;

public final class ModBlocks
{
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(vaporeora.MODID);
    public static final DeferredBlock<TestTradePostBlock> TEST_TRADE_POST = BLOCKS.register("test_trade_post",
        () -> new TestTradePostBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.WOOD)));
    public static final DeferredBlock<TradePostBlock> COPPER_TRADE_POST = registerTradePost(TradeTier.COPPER);
    public static final DeferredBlock<TradePostBlock> IRON_TRADE_POST = registerTradePost(TradeTier.IRON);
    public static final DeferredBlock<TradePostBlock> STEEL_TRADE_POST = registerTradePost(TradeTier.STEEL);

    private static DeferredBlock<TradePostBlock> registerTradePost(TradeTier tier)
    {
        return BLOCKS.register(tier.getSerializedName() + "_trade_post",
            () -> new TradePostBlock(BlockBehaviour.Properties.of().strength(1.5f).sound(SoundType.WOOD), tier));
    }

    public static final DeferredBlock<RoastingFurnaceBlock> ROASTING_FURNACE = BLOCKS.register(
        "roasting_furnace",
        () -> new RoastingFurnaceBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(RoastingFurnaceBlock.LIT) ? 10 : 0))
    );

    public static final DeferredBlock<RoastingFurnaceTopBlock> ROASTING_FURNACE_TOP = BLOCKS.register(
        "roasting_furnace_top",
        () -> new RoastingFurnaceTopBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .sound(SoundType.STONE)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SmokingOvenBlock> SMOKING_OVEN = BLOCKS.register(
        "smoking_oven",
        () -> new SmokingOvenBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .lightLevel(state -> state.getValue(SmokingOvenBlock.LIT) ? 8 : 0)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<DryingKilnBlock> DRYING_KILN = BLOCKS.register(
        "drying_kiln",
        () -> new DryingKilnBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<RetortBlock> RETORT = BLOCKS.register(
        "retort",
        () -> new RetortBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .lightLevel(state -> state.getValue(RetortBlock.LIT) ? 13 : 0)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<TinningPotBlock> TINNING_POT = BLOCKS.register(
        "tinning_pot",
        () -> new TinningPotBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SmokePipeBlock> SMOKE_PIPE = BLOCKS.register(
        "smoke_pipe",
        () -> new SmokePipeBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SmokeDustChamberBlock> SMOKE_DUST_CHAMBER = BLOCKS.register(
        "smoke_dust_chamber",
        () -> new SmokeDustChamberBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<LeachingVatBlock> LEACHING_VAT = BLOCKS.register(
        "leaching_vat",
        () -> new LeachingVatBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<MetalCondenserBlock> METAL_CONDENSER = BLOCKS.register(
        "metal_condenser",
        () -> new MetalCondenserBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<FurnaceExtensionBlock> FURNACE_EXTENSION = BLOCKS.register(
        "furnace_extension",
        () -> new FurnaceExtensionBlock(BlockBehaviour.Properties.of()
            .strength(3.5f, 6.0f)
            .sound(SoundType.STONE)
            .noOcclusion()
            .dynamicShape()
            .noLootTable()
            .randomTicks()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SmeltingFurnaceBlock> SMELTING_FURNACE = BLOCKS.register(
        "smelting_furnace",
        () -> new SmeltingFurnaceBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(SmeltingFurnaceBlock.LIT) ? 10 : 0))
    );

    public static final DeferredBlock<SmeltingFurnaceTopBlock> SMELTING_FURNACE_TOP = BLOCKS.register(
        "smelting_furnace_top",
        () -> new SmeltingFurnaceTopBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .sound(SoundType.STONE)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<ConvertingFurnaceBlock> CONVERTING_FURNACE = BLOCKS.register(
        "converting_furnace",
        () -> new ConvertingFurnaceBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(ConvertingFurnaceBlock.LIT) ? 10 : 0))
    );

    public static final DeferredBlock<ConvertingFurnaceTopBlock> CONVERTING_FURNACE_TOP = BLOCKS.register(
        "converting_furnace_top",
        () -> new ConvertingFurnaceTopBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .sound(SoundType.STONE)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<LargeCrucibleBlock> LARGE_CRUCIBLE = BLOCKS.register("large_crucible",
        () -> new LargeCrucibleBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.STONE)
            .noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<LargeCruciblePartBlock> LARGE_CRUCIBLE_CASING = BLOCKS.register("large_crucible_casing",
        () -> new LargeCruciblePartBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.STONE)
            .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK), false));

    public static final DeferredBlock<LargeCruciblePartBlock> LARGE_CRUCIBLE_BASIN = BLOCKS.register("large_crucible_basin",
        () -> new LargeCruciblePartBlock(BlockBehaviour.Properties.of().strength(3.5f).sound(SoundType.STONE)
            .noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK), true));

    public static final DeferredBlock<LargeCrucibleLidBlock> LARGE_CRUCIBLE_LID_COLLISION = BLOCKS.register("large_crucible_lid_collision",
        () -> new LargeCrucibleLidBlock(BlockBehaviour.Properties.of()
            .strength(-1).noLootTable().noOcclusion().pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<BessemerConverterBlock> BESSEMER_CONVERTER = BLOCKS.register(
        "bessemer_converter",
        () -> new BessemerConverterBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(5.0f, 8.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(BessemerConverterBlock.LIT) ? 12 : 0))
    );

    public static final DeferredBlock<BessemerConverterFrameBlock> BESSEMER_CONVERTER_VESSEL = BLOCKS.register(
        "bessemer_converter_vessel",
        () -> new BessemerConverterFrameBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(4.0f, 8.0f).requiresCorrectToolForDrops()
            .sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<BessemerConverterFrameBlock> BESSEMER_CONVERTER_FRAME = BLOCKS.register(
        "bessemer_converter_frame",
        () -> new BessemerConverterFrameBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(4.0f, 8.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<AshCanBlock> ASH_CAN = BLOCKS.register(
        "ash_can",
        () -> new AshCanBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<OilFillerBlock> OIL_FILLER = BLOCKS.register(
        "oil_filler",
        () -> new OilFillerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SmokeVentBlock> SMOKE_VENT = BLOCKS.register(
        "smoke_vent",
        () -> new SmokeVentBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SawmillPileBlock> WOOD_CHIPS_PILE = BLOCKS.register("wood_chips_pile",
        () -> new SawmillPileBlock(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD)
            .strength(0.2f).sound(SoundType.GRAVEL).noOcclusion().pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<SawmillPileBlock> STONE_POWDER_PILE = BLOCKS.register("stone_powder_pile",
        () -> new SawmillPileBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
            .strength(0.2f).sound(SoundType.GRAVEL).noOcclusion().pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<SawmillBlock> SAWMILL = BLOCKS.register("sawmill",
        () -> new SawmillBlock(BlockBehaviour.Properties.of().mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f).sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<HotBlastStoveBlock> HOT_BLAST_STOVE = BLOCKS.register(
        "hot_blast_stove",
        () -> new HotBlastStoveBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(HotBlastStoveBlock.LIT) ? 13 : 0))
    );

    public static final DeferredBlock<HammerAnvilBlock> HAMMER_ANVIL = BLOCKS.register(
        "hammer_anvil",
        () -> new HammerAnvilBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE))
    );

    // Wood tar is an actual fluid so buckets can place it and barrels can hold it.
    public static final DeferredBlock<LiquidBlock> TAR = BLOCKS.register(
        "tar",
        () -> new LiquidBlock(ModFluids.TAR_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> URINE = BLOCKS.register(
        "urine",
        () -> new LiquidBlock(ModFluids.URINE_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> BLOOD = BLOCKS.register(
        "blood",
        () -> new LiquidBlock(ModFluids.BLOOD_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> REFINED_TALLOW_OIL = BLOCKS.register(
        "refined_tallow_oil",
        () -> new LiquidBlock(ModFluids.REFINED_TALLOW_OIL_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> NITER_LIQUOR = BLOCKS.register(
        "niter_liquor",
        () -> new LiquidBlock(ModFluids.NITER_LIQUOR_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> POTASSIUM_BRINE = BLOCKS.register(
        "potassium_brine",
        () -> new LiquidBlock(ModFluids.POTASSIUM_BRINE_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> LIQUID_FERTILIZER = BLOCKS.register(
        "liquid_fertilizer",
        () -> new LiquidBlock(ModFluids.LIQUID_FERTILIZER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> FISH_FERTILIZER = BLOCKS.register(
        "fish_fertilizer",
        () -> new LiquidBlock(ModFluids.FISH_FERTILIZER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> FEATHER_FERTILIZER = BLOCKS.register(
        "feather_fertilizer",
        () -> new LiquidBlock(ModFluids.FEATHER_FERTILIZER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> POTASSIUM_FERTILIZER = BLOCKS.register(
        "potassium_fertilizer",
        () -> new LiquidBlock(ModFluids.POTASSIUM_FERTILIZER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> NITROGEN_SOLUTION = BLOCKS.register(
        "nitrogen_solution",
        () -> new LiquidBlock(ModFluids.NITROGEN_SOLUTION_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> PHOSPHORUS_SOLUTION = BLOCKS.register(
        "phosphorus_solution",
        () -> new LiquidBlock(ModFluids.PHOSPHORUS_SOLUTION_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> POTASSIUM_SOLUTION = BLOCKS.register(
        "potassium_solution",
        () -> new LiquidBlock(ModFluids.POTASSIUM_SOLUTION_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> IRON_ACETATE_SOLUTION = BLOCKS.register(
        "iron_acetate_solution",
        () -> new LiquidBlock(ModFluids.IRON_ACETATE_SOLUTION_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> ALGAE_LIQUOR = BLOCKS.register(
        "algae_liquor",
        () -> new LiquidBlock(ModFluids.ALGAE_LIQUOR_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> MANURE_FERTILIZER = BLOCKS.register(
        "manure_fertilizer",
        () -> new LiquidBlock(ModFluids.MANURE_FERTILIZER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> MIXED_FERTILIZER = BLOCKS.register(
        "mixed_fertilizer",
        () -> new LiquidBlock(ModFluids.MIXED_FERTILIZER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> COLD_WATER = BLOCKS.register(
        "cold_water",
        () -> new LiquidBlock(ModFluids.COLD_WATER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    public static final DeferredBlock<LiquidBlock> ICE_WATER = BLOCKS.register(
        "ice_water",
        () -> new LiquidBlock(ModFluids.ICE_WATER_SOURCE.get(),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).noLootTable())
    );

    // Fertigation system: a tank feeds a copper pipe network, and drip
    // emitters under the pipes fertilize TFC farmland below.
    public static final DeferredBlock<FertilizerPipeBlock> FERTILIZER_PIPE = BLOCKS.register(
        "fertilizer_pipe",
        () -> new FertilizerPipeBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .strength(2f)
            .sound(SoundType.METAL)
            .noOcclusion())
    );

    public static final DeferredBlock<FertigationTankBlock> FERTIGATION_TANK = BLOCKS.register(
        "fertigation_tank",
        () -> new FertigationTankBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .strength(3f, 6f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion())
    );

    public static final DeferredBlock<DripEmitterBlock> DRIP_EMITTER = BLOCKS.register(
        "drip_emitter",
        () -> new DripEmitterBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .strength(2f)
            .sound(SoundType.METAL)
            .noOcclusion())
    );

    public static final DeferredBlock<SmartDripEmitterBlock> SMART_DRIP_EMITTER = BLOCKS.register(
        "smart_drip_emitter",
        () -> new SmartDripEmitterBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE)
            .strength(2f)
            .sound(SoundType.METAL)
            .noOcclusion())
    );

    // Niter field: a temporary hay/ash/compost heap, the field it becomes,
    // and the snow-like nitrate-rich soil that grows on top.
    public static final DeferredBlock<NiterPileBlock> NITER_PILE = BLOCKS.register(
        "niter_pile",
        () -> new NiterPileBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.GRASS)
            .strength(0.2f)
            .sound(SoundType.GRASS)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<NiterFieldBlock> NITER_FIELD = BLOCKS.register(
        "niter_field",
        () -> new NiterFieldBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIRT)
            .strength(0.5f)
            .sound(SoundType.GRAVEL)
            .noLootTable())
    );

    public static final DeferredBlock<RichNitrateSoilBlock> RICH_NITRATE_SOIL = BLOCKS.register(
        "rich_nitrate_soil",
        () -> new RichNitrateSoilBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIRT)
            .strength(0.2f)
            .sound(SoundType.GRAVEL)
            .noOcclusion()
            .noLootTable()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<RatBaitStationBlock> RAT_BAIT_STATION = BLOCKS.register(
        "rat_bait_station",
        () -> new RatBaitStationBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD)
            .strength(1.5f, 3.0f)
            .sound(SoundType.WOOD)
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY))
    );

    /**
     * Animal carcass. It has no loot table: drops are built in code so the
     * remaining contents can be written back into the carcass item.
     */
    public static final DeferredBlock<CarcassBlock> CARCASS = BLOCKS.register(
        "carcass",
        () -> new CarcassBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_BROWN)
            .strength(0.25f)
            .sound(SoundType.SLIME_BLOCK)
            .noOcclusion()
            .dynamicShape()
            .noLootTable()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<StrawBeddingBlock> STRAW_BEDDING =
        BLOCKS.register("straw_bedding", () -> new StrawBeddingBlock(
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).strength(0.15f)
                .sound(SoundType.GRASS).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<AnimalWaterTroughBlock> ANIMAL_TROUGH = BLOCKS.register("animal_water_trough",
        () -> new AnimalWaterTroughBlock(BlockBehaviour.Properties.of().strength(2).sound(SoundType.WOOD).noOcclusion()));
    public static final DeferredBlock<AnimalWaterTroughBlock> ANIMAL_COLD_TROUGH = BLOCKS.register("animal_cold_trough",
        () -> new AnimalWaterTroughBlock(BlockBehaviour.Properties.of().strength(2).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredBlock<AnimalAirDuctBlock> ANIMAL_AIR_DUCT = BLOCKS.register("animal_air_duct",
        () -> new AnimalAirDuctBlock(BlockBehaviour.Properties.of().strength(2).sound(SoundType.METAL)));

    public static final DeferredBlock<CarcassPartBlock> CARCASS_PART = BLOCKS.register(
        "carcass_part", () -> new CarcassPartBlock(BlockBehaviour.Properties.of()
            .strength(0.25f).sound(SoundType.SLIME_BLOCK).noOcclusion().dynamicShape()
            .noLootTable().pushReaction(PushReaction.BLOCK)));

    /** One-slot butcher's block: insert a carcass item and cut it with a knife. */
    public static final DeferredBlock<ButcherBlock> BUTCHER_BLOCK = BLOCKS.register(
        "butcher_block",
        () -> new ButcherBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOD)
            .strength(2.0f, 3.0f)
            .sound(SoundType.WOOD)
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY))
    );

    // Greenhouse controller for growing ordinary TFC crops on farmland inside
    // a sealed Firmalife greenhouse shell. The port is a shell-compatible
    // fluid interface for the future water/fertilizer system.
    public static final DeferredBlock<GreenhouseControllerBlock> GREENHOUSE_CONTROLLER = BLOCKS.register(
        "greenhouse_controller",
        () -> new GreenhouseControllerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .randomTicks()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<ElectricGreenhouseControllerBlock> ELECTRIC_GREENHOUSE_CONTROLLER = BLOCKS.register(
        "electric_greenhouse_controller",
        () -> new ElectricGreenhouseControllerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .randomTicks()
            .lightLevel(state -> state.getValue(GreenhouseControllerBlock.FORMED) ? 7 : 0)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<CreativeEnergyBlock> CREATIVE_ENERGY = BLOCKS.register(
        "creative_energy",
        () -> new CreativeEnergyBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .lightLevel(state -> 15)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<GreenhousePortBlock> GREENHOUSE_PORT = BLOCKS.register(
        "greenhouse_port",
        () -> new GreenhousePortBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<Block> POND_RIM = BLOCKS.register("pond_rim",
        () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f, 4f).sound(SoundType.WOOD)));

    public static final DeferredBlock<AlgaePondControllerBlock> ALGAE_POND_CONTROLLER = BLOCKS.register(
        "algae_pond_controller", () -> new AlgaePondControllerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(2.5f, 6f).sound(SoundType.METAL)
            .pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<AlgaeMatBlock> ALGAE_MAT = BLOCKS.register(
        "algae_mat", () -> new AlgaeMatBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.PLANT).instabreak().noCollission().sound(SoundType.GRASS)
            .pushReaction(PushReaction.DESTROY)));

    public static final DeferredBlock<PondRoeBlock> POND_ROE = BLOCKS.register(
        "pond_roe", () -> new PondRoeBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_ORANGE).instabreak().noCollission().noOcclusion().sound(SoundType.SLIME_BLOCK)
            .pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<PondSedimentBlock> POND_SEDIMENT = BLOCKS.register(
        "pond_sediment", () -> new PondSedimentBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.DIRT).strength(0.5f).noOcclusion().sound(SoundType.MUD)
            .pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<CompostTowerBlock> COMPOST_TOWER = BLOCKS.register(
        "compost_tower", () -> new CompostTowerBlock(BlockBehaviour.Properties.of()
            .strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(CompostTowerBlock.LIT) ? 10 : 0)));

    public static final DeferredBlock<CompostTowerTopBlock> COMPOST_TOWER_TOP = BLOCKS.register(
        "compost_tower_top", () -> new CompostTowerTopBlock(BlockBehaviour.Properties.of()
            .strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion().noLootTable()
            .pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<CompostTowerPartBlock> COMPOST_TOWER_PART = BLOCKS.register(
        "compost_tower_part", () -> new CompostTowerPartBlock(BlockBehaviour.Properties.of()
            .strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion().noLootTable()
            .pushReaction(PushReaction.BLOCK)));

    public static final DeferredBlock<FireboxBlock> FIREBOX = BLOCKS.register(
        "firebox",
        () -> new FireboxBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(FireboxBlock.LIT) ? 10 : 0))
    );

    public static final DeferredBlock<ColdTankBlock> COLD_TANK = BLOCKS.register(
        "cold_tank",
        () -> new ColdTankBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    // Advanced ice cellar: a sealed-brick room with active cooling and drying.
    public static final DeferredBlock<IceCellarControllerBlock> ICE_CELLAR_CONTROLLER = BLOCKS.register(
        "ice_cellar_controller",
        () -> new IceCellarControllerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<IceCellarColdTankBlock> ICE_CELLAR_COLD_TANK = BLOCKS.register(
        "ice_cellar_cold_tank",
        () -> new IceCellarColdTankBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<IceCellarDryerBlock> ICE_CELLAR_DRYER = BLOCKS.register(
        "ice_cellar_dryer",
        () -> new IceCellarDryerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<CharcoalKilnBlock> CHARCOAL_KILN = BLOCKS.register(
        "charcoal_kiln",
        () -> new CharcoalKilnBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.STONE)
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(CharcoalKilnBlock.LIT) ? 10 : 0))
    );

    public static final DeferredBlock<KilnOutputPortBlock> KILN_OUTPUT_PORT = BLOCKS.register(
        "kiln_output_port",
        () -> new KilnOutputPortBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.5f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<MechanicalHammerBlock> MECHANICAL_HAMMER = BLOCKS.register(
        "mechanical_hammer",
        () -> new MechanicalHammerBlock(ExtendedProperties.of()
            .sound(SoundType.METAL)
            .strength(3f)
            .noOcclusion()
            .pushReaction(PushReaction.DESTROY)
            .blockEntity(ModBlockEntities.MECHANICAL_HAMMER)
            .serverTicks(MechanicalHammerBlockEntity::serverTick))
    );

    public static final DeferredBlock<AirVentBlock> AIR_VENT = BLOCKS.register(
        "air_vent",
        () -> new AirVentBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK)
            .lightLevel(state -> state.getValue(AirVentBlock.ACTIVE) ? 7 : 0))
    );

    public static final DeferredBlock<WindCowlBlock> WIND_COWL = BLOCKS.register(
        "wind_cowl",
        () -> new WindCowlBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .noCollission()
            .pushReaction(PushReaction.DESTROY))
    );

    public static final DeferredBlock<HandFanBlock> HAND_FAN = BLOCKS.register(
        "hand_fan",
        () -> new HandFanBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(3.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.METAL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<SafetyLampBlock> SAFETY_LAMP = BLOCKS.register(
        "safety_lamp",
        () -> new SafetyLampBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL)
            .strength(2.0f, 6.0f)
            .requiresCorrectToolForDrops()
            .sound(SoundType.LANTERN)
            .noOcclusion()
            .lightLevel(state -> state.getValue(SafetyLampBlock.AIR) == BreathEnvironment.ANOXIC.ordinal()
                && state.getValue(SafetyLampBlock.PULSE) ? 8 : 15))
    );

    public static final DeferredBlock<OxygenTentBlock> OXYGEN_TENT = BLOCKS.register(
        "oxygen_tent",
        () -> new OxygenTentBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .strength(1.0f, 3.0f)
            .sound(SoundType.WOOL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<TentWallBlock> TENT_WALL = BLOCKS.register(
        "tent_wall",
        () -> new TentWallBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .strength(0.4f, 1.0f)
            .sound(SoundType.WOOL)
            .pushReaction(PushReaction.BLOCK))
    );

    public static final DeferredBlock<TentDoorBlock> TENT_DOOR = BLOCKS.register(
        "tent_door",
        () -> new TentDoorBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .strength(0.4f, 1.0f)
            .sound(SoundType.WOOL)
            .noOcclusion()
            .pushReaction(PushReaction.BLOCK))
    );

    // Mine support: decorative pillars (no support range) and functional beams.
    public static final DeferredBlock<DecorativeSupportPillarBlock> COPPER_SUPPORT_PILLAR =
        registerPillar("copper_support_pillar", MapColor.COLOR_ORANGE, SoundType.COPPER);
    public static final DeferredBlock<DecorativeSupportPillarBlock> STEEL_SUPPORT_PILLAR =
        registerPillar("steel_support_pillar", MapColor.METAL, SoundType.METAL);
    public static final DeferredBlock<DecorativeSupportPillarBlock> REINFORCED_CONCRETE_SUPPORT_PILLAR =
        registerPillar("reinforced_concrete_support_pillar", MapColor.COLOR_GRAY, SoundType.STONE);

    public static final DeferredBlock<TieredSupportBeamBlock> COPPER_SUPPORT_BEAM =
        registerBeam("copper_support_beam", MineSupportTier.COPPER, false, MapColor.COLOR_ORANGE, SoundType.COPPER);
    public static final DeferredBlock<TieredSupportBeamBlock> STEEL_SUPPORT_BEAM =
        registerBeam("steel_support_beam", MineSupportTier.STEEL, false, MapColor.METAL, SoundType.METAL);
    public static final DeferredBlock<TieredSupportBeamBlock> REINFORCED_CONCRETE_SUPPORT_BEAM =
        registerBeam("reinforced_concrete_support_beam", MineSupportTier.REINFORCED_CONCRETE, false, MapColor.COLOR_GRAY, SoundType.STONE);

    public static final DeferredBlock<TieredSupportBeamBlock> BROKEN_WOODEN_SUPPORT_BEAM =
        registerBeam("broken_wooden_support_beam", MineSupportTier.WOOD, true, MapColor.WOOD, SoundType.WOOD);
    public static final DeferredBlock<TieredSupportBeamBlock> BROKEN_COPPER_SUPPORT_BEAM =
        registerBeam("broken_copper_support_beam", MineSupportTier.COPPER, true, MapColor.COLOR_ORANGE, SoundType.COPPER);
    public static final DeferredBlock<TieredSupportBeamBlock> BROKEN_STEEL_SUPPORT_BEAM =
        registerBeam("broken_steel_support_beam", MineSupportTier.STEEL, true, MapColor.METAL, SoundType.METAL);
    public static final DeferredBlock<TieredSupportBeamBlock> BROKEN_REINFORCED_CONCRETE_SUPPORT_BEAM =
        registerBeam("broken_reinforced_concrete_support_beam", MineSupportTier.REINFORCED_CONCRETE, true, MapColor.COLOR_GRAY, SoundType.STONE);

    private static DeferredBlock<DecorativeSupportPillarBlock> registerPillar(String name, MapColor color, SoundType sound)
    {
        return BLOCKS.register(name, () -> new DecorativeSupportPillarBlock(
            ExtendedProperties.of(BlockBehaviour.Properties.of()
                .mapColor(color)
                .strength(1.0F)
                .noOcclusion()
                .sound(sound)
                .pushReaction(PushReaction.DESTROY))
        ));
    }

    private static DeferredBlock<TieredSupportBeamBlock> registerBeam(String name, MineSupportTier tier, boolean broken, MapColor color, SoundType sound)
    {
        final ExtendedProperties properties = ExtendedProperties.of(BlockBehaviour.Properties.of()
                .mapColor(color)
                .strength(1.0F)
                .noOcclusion()
                .sound(sound)
                .pushReaction(PushReaction.DESTROY))
            .blockEntity(() -> ModBlockEntities.SUPPORT_BEAM.get())
            .serverTicks(TieredSupportBeamBlockEntity::serverTick);
        if (broken)
        {
            properties.noLootTable();
        }
        return BLOCKS.register(name, () -> new TieredSupportBeamBlock(properties, tier, broken));
    }

    public static DeferredBlock<TieredSupportBeamBlock> intactBeam(MineSupportTier tier)
    {
        return switch (tier)
        {
            case WOOD -> throw new IllegalArgumentException("Vanilla wood supports do not use a modded intact beam");
            case COPPER -> COPPER_SUPPORT_BEAM;
            case STEEL -> STEEL_SUPPORT_BEAM;
            case REINFORCED_CONCRETE -> REINFORCED_CONCRETE_SUPPORT_BEAM;
        };
    }

    public static DeferredBlock<TieredSupportBeamBlock> brokenBeam(MineSupportTier tier)
    {
        return switch (tier)
        {
            case WOOD -> BROKEN_WOODEN_SUPPORT_BEAM;
            case COPPER -> BROKEN_COPPER_SUPPORT_BEAM;
            case STEEL -> BROKEN_STEEL_SUPPORT_BEAM;
            case REINFORCED_CONCRETE -> BROKEN_REINFORCED_CONCRETE_SUPPORT_BEAM;
        };
    }

    private ModBlocks() {}
}
