package com.vaporeora.vaporeoramod.registry;

import java.util.Arrays;

import com.vaporeora.vaporeoramod.content.sawmill.SawmillBlockEntity;
import com.vaporeora.vaporeoramod.content.sawmill.StonePowderPileBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondControllerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerPowerPort;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ColdTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarColdTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarControllerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.icecellar.IceCellarDryerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.GreenhouseControllerBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.DripEmitterBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.niter.NiterFieldBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.niter.NiterPileBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.pest.RatBaitStationBlockEntity;
import com.vaporeora.vaporeoramod.content.animal.ButcherBlockEntity;
import com.vaporeora.vaporeoramod.content.animal.CarcassBlockEntity;
import com.vaporeora.vaporeoramod.content.breath.AirVentBlockEntity;
import com.vaporeora.vaporeoramod.content.breath.HandFanBlockEntity;
import com.vaporeora.vaporeoramod.content.breath.OxygenTentBlockEntity;
import com.vaporeora.vaporeoramod.content.breath.SafetyLampBlockEntity;
import com.vaporeora.vaporeoramod.content.casting.MetalCondenserBlockEntity;
import com.vaporeora.vaporeoramod.content.energy.CreativeEnergyBlockEntity;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnBlockEntity;
import com.vaporeora.vaporeoramod.content.charcoal.KilnOutputPortBlockEntity;
import com.vaporeora.vaporeoramod.content.food.canning.RetortBlockEntity;
import com.vaporeora.vaporeoramod.content.food.drying.DryingKilnBlockEntity;
import com.vaporeora.vaporeoramod.content.food.tinning.TinningPotBlockEntity;
import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenBlockEntity;
import com.vaporeora.vaporeoramod.content.fuel.OilFillerBlockEntity;
import com.vaporeora.vaporeoramod.content.hammer.HammerAnvilBlockEntity;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerBlockEntity;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveBlockEntity;
import com.vaporeora.vaporeoramod.content.minesupport.TieredSupportBeamBlockEntity;
import com.vaporeora.vaporeoramod.content.minesupport.VanillaWoodSupportBeamBlockEntity;
import com.vaporeora.vaporeoramod.content.roasting.LeachingVatBlockEntity;
import com.vaporeora.vaporeoramod.content.roasting.RoastingFurnaceBlockEntity;
import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceBlockEntity;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterBlockEntity;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleBlockEntity;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleBasinBlockEntity;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceBlockEntity;
import com.vaporeora.vaporeoramod.content.smoke.AshCanBlockEntity;
import com.vaporeora.vaporeoramod.content.smoke.SmokeDustChamberBlockEntity;
import com.vaporeora.vaporeoramod.content.smoke.SmokeVentBlockEntity;
import com.vaporeora.vaporeoramod.vaporeora;
import com.vaporeora.vaporeoramod.content.trade.TradePostBlockEntity;
import net.dries007.tfc.common.blocks.TFCBlocks;
import net.dries007.tfc.common.blocks.wood.Wood;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities
{
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, vaporeora.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TradePostBlockEntity>> TRADE_POST =
        BLOCK_ENTITIES.register("trade_post", () -> BlockEntityType.Builder
            .of(TradePostBlockEntity::new, ModBlocks.COPPER_TRADE_POST.get(), ModBlocks.IRON_TRADE_POST.get(),
                ModBlocks.STEEL_TRADE_POST.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RoastingFurnaceBlockEntity>> ROASTING_FURNACE =
        BLOCK_ENTITIES.register("roasting_furnace", () -> BlockEntityType.Builder
            .of(RoastingFurnaceBlockEntity::new, ModBlocks.ROASTING_FURNACE.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmokeDustChamberBlockEntity>> SMOKE_DUST_CHAMBER =
        BLOCK_ENTITIES.register("smoke_dust_chamber", () -> BlockEntityType.Builder
            .of(SmokeDustChamberBlockEntity::new, ModBlocks.SMOKE_DUST_CHAMBER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LeachingVatBlockEntity>> LEACHING_VAT =
        BLOCK_ENTITIES.register("leaching_vat", () -> BlockEntityType.Builder
            .of(LeachingVatBlockEntity::new, ModBlocks.LEACHING_VAT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MetalCondenserBlockEntity>> METAL_CONDENSER =
        BLOCK_ENTITIES.register("metal_condenser", () -> BlockEntityType.Builder
            .of(MetalCondenserBlockEntity::new, ModBlocks.METAL_CONDENSER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmokingOvenBlockEntity>> SMOKING_OVEN =
        BLOCK_ENTITIES.register("smoking_oven", () -> BlockEntityType.Builder
            .of(SmokingOvenBlockEntity::new, ModBlocks.SMOKING_OVEN.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DryingKilnBlockEntity>> DRYING_KILN =
        BLOCK_ENTITIES.register("drying_kiln", () -> BlockEntityType.Builder
            .of(DryingKilnBlockEntity::new, ModBlocks.DRYING_KILN.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RetortBlockEntity>> RETORT =
        BLOCK_ENTITIES.register("retort", () -> BlockEntityType.Builder
            .of(RetortBlockEntity::new, ModBlocks.RETORT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TinningPotBlockEntity>> TINNING_POT =
        BLOCK_ENTITIES.register("tinning_pot", () -> BlockEntityType.Builder
            .of(TinningPotBlockEntity::new, ModBlocks.TINNING_POT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmeltingFurnaceBlockEntity>> SMELTING_FURNACE =
        BLOCK_ENTITIES.register("smelting_furnace", () -> BlockEntityType.Builder
            .of(SmeltingFurnaceBlockEntity::new, ModBlocks.SMELTING_FURNACE.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConvertingFurnaceBlockEntity>> CONVERTING_FURNACE =
        BLOCK_ENTITIES.register("converting_furnace", () -> BlockEntityType.Builder
            .of(ConvertingFurnaceBlockEntity::new, ModBlocks.CONVERTING_FURNACE.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeCrucibleBlockEntity>> LARGE_CRUCIBLE =
        BLOCK_ENTITIES.register("large_crucible", () -> BlockEntityType.Builder
            .of(LargeCrucibleBlockEntity::new, ModBlocks.LARGE_CRUCIBLE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LargeCrucibleBasinBlockEntity>> LARGE_CRUCIBLE_BASIN =
        BLOCK_ENTITIES.register("large_crucible_basin", () -> BlockEntityType.Builder
            .of(LargeCrucibleBasinBlockEntity::new, ModBlocks.LARGE_CRUCIBLE_BASIN.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BessemerConverterBlockEntity>> BESSEMER_CONVERTER =
        BLOCK_ENTITIES.register("bessemer_converter", () -> BlockEntityType.Builder
            .of(BessemerConverterBlockEntity::new, ModBlocks.BESSEMER_CONVERTER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AshCanBlockEntity>> ASH_CAN =
        BLOCK_ENTITIES.register("ash_can", () -> BlockEntityType.Builder
            .of(AshCanBlockEntity::new, ModBlocks.ASH_CAN.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OilFillerBlockEntity>> OIL_FILLER =
        BLOCK_ENTITIES.register("oil_filler", () -> BlockEntityType.Builder
            .of(OilFillerBlockEntity::new, ModBlocks.OIL_FILLER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SmokeVentBlockEntity>> SMOKE_VENT =
        BLOCK_ENTITIES.register("smoke_vent", () -> BlockEntityType.Builder
            .of(SmokeVentBlockEntity::new, ModBlocks.SMOKE_VENT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StonePowderPileBlockEntity>> STONE_POWDER_PILE =
        BLOCK_ENTITIES.register("stone_powder_pile", () -> BlockEntityType.Builder
            .of(StonePowderPileBlockEntity::new, ModBlocks.STONE_POWDER_PILE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SawmillBlockEntity>> SAWMILL =
        BLOCK_ENTITIES.register("sawmill", () -> BlockEntityType.Builder
            .of(SawmillBlockEntity::new, ModBlocks.SAWMILL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HotBlastStoveBlockEntity>> HOT_BLAST_STOVE =
        BLOCK_ENTITIES.register("hot_blast_stove", () -> BlockEntityType.Builder
            .of(HotBlastStoveBlockEntity::new, ModBlocks.HOT_BLAST_STOVE.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HammerAnvilBlockEntity>> HAMMER_ANVIL =
        BLOCK_ENTITIES.register("hammer_anvil", () -> BlockEntityType.Builder
            .of(HammerAnvilBlockEntity::new, ModBlocks.HAMMER_ANVIL.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CharcoalKilnBlockEntity>> CHARCOAL_KILN =
        BLOCK_ENTITIES.register("charcoal_kiln", () -> BlockEntityType.Builder
            .of(CharcoalKilnBlockEntity::new, ModBlocks.CHARCOAL_KILN.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KilnOutputPortBlockEntity>> KILN_OUTPUT_PORT =
        BLOCK_ENTITIES.register("kiln_output_port", () -> BlockEntityType.Builder
            .of(KilnOutputPortBlockEntity::new, ModBlocks.KILN_OUTPUT_PORT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MechanicalHammerBlockEntity>> MECHANICAL_HAMMER =
        BLOCK_ENTITIES.register("mechanical_hammer", () -> BlockEntityType.Builder
            .of(MechanicalHammerBlockEntity::new, ModBlocks.MECHANICAL_HAMMER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AirVentBlockEntity>> AIR_VENT =
        BLOCK_ENTITIES.register("air_vent", () -> BlockEntityType.Builder
            .of(AirVentBlockEntity::new, ModBlocks.AIR_VENT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HandFanBlockEntity>> HAND_FAN =
        BLOCK_ENTITIES.register("hand_fan", () -> BlockEntityType.Builder
            .of(HandFanBlockEntity::new, ModBlocks.HAND_FAN.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SafetyLampBlockEntity>> SAFETY_LAMP =
        BLOCK_ENTITIES.register("safety_lamp", () -> BlockEntityType.Builder
            .of(SafetyLampBlockEntity::new, ModBlocks.SAFETY_LAMP.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OxygenTentBlockEntity>> OXYGEN_TENT =
        BLOCK_ENTITIES.register("oxygen_tent", () -> BlockEntityType.Builder
            .of(OxygenTentBlockEntity::new, ModBlocks.OXYGEN_TENT.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TieredSupportBeamBlockEntity>> SUPPORT_BEAM =
        BLOCK_ENTITIES.register("support_beam", () -> BlockEntityType.Builder
            .of(TieredSupportBeamBlockEntity::new,
                ModBlocks.COPPER_SUPPORT_BEAM.get(),
                ModBlocks.STEEL_SUPPORT_BEAM.get(),
                ModBlocks.REINFORCED_CONCRETE_SUPPORT_BEAM.get(),
                ModBlocks.BROKEN_COPPER_SUPPORT_BEAM.get(),
                ModBlocks.BROKEN_STEEL_SUPPORT_BEAM.get(),
                ModBlocks.BROKEN_REINFORCED_CONCRETE_SUPPORT_BEAM.get(),
                ModBlocks.BROKEN_WOODEN_SUPPORT_BEAM.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VanillaWoodSupportBeamBlockEntity>> VANILLA_WOOD_SUPPORT_BEAM =
        BLOCK_ENTITIES.register("vanilla_wood_support_beam", () -> BlockEntityType.Builder
            .of(VanillaWoodSupportBeamBlockEntity::new, tfcHorizontalSupportBlocks())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NiterPileBlockEntity>> NITER_PILE =
        BLOCK_ENTITIES.register("niter_pile", () -> BlockEntityType.Builder
            .of(NiterPileBlockEntity::new, ModBlocks.NITER_PILE.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NiterFieldBlockEntity>> NITER_FIELD =
        BLOCK_ENTITIES.register("niter_field", () -> BlockEntityType.Builder
            .of(NiterFieldBlockEntity::new, ModBlocks.NITER_FIELD.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RatBaitStationBlockEntity>> RAT_BAIT_STATION =
        BLOCK_ENTITIES.register("rat_bait_station", () -> BlockEntityType.Builder
            .of(RatBaitStationBlockEntity::new, ModBlocks.RAT_BAIT_STATION.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CarcassBlockEntity>> CARCASS =
        BLOCK_ENTITIES.register("carcass", () -> BlockEntityType.Builder
            .of(CarcassBlockEntity::new, ModBlocks.CARCASS.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ButcherBlockEntity>> BUTCHER_BLOCK =
        BLOCK_ENTITIES.register("butcher_block", () -> BlockEntityType.Builder
            .of(ButcherBlockEntity::new, ModBlocks.BUTCHER_BLOCK.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GreenhouseControllerBlockEntity>> GREENHOUSE_CONTROLLER =
        BLOCK_ENTITIES.register("greenhouse_controller", () -> BlockEntityType.Builder
            .of(GreenhouseControllerBlockEntity::new,
                ModBlocks.GREENHOUSE_CONTROLLER.get(),
                ModBlocks.ELECTRIC_GREENHOUSE_CONTROLLER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CreativeEnergyBlockEntity>> CREATIVE_ENERGY =
        BLOCK_ENTITIES.register("creative_energy", () -> BlockEntityType.Builder
            .of(CreativeEnergyBlockEntity::new, ModBlocks.CREATIVE_ENERGY.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlgaePondControllerBlockEntity>> ALGAE_POND_CONTROLLER =
        BLOCK_ENTITIES.register("algae_pond_controller", () -> BlockEntityType.Builder
            .of(AlgaePondControllerBlockEntity::new, ModBlocks.ALGAE_POND_CONTROLLER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompostTowerBlockEntity>> COMPOST_TOWER =
        BLOCK_ENTITIES.register("compost_tower", () -> BlockEntityType.Builder
            .of(CompostTowerBlockEntity::new, ModBlocks.COMPOST_TOWER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompostTowerPowerPort>> COMPOST_TOWER_POWER_PORT =
        BLOCK_ENTITIES.register("compost_tower_power_port", () -> BlockEntityType.Builder
            .of(CompostTowerPowerPort::new, ModBlocks.COMPOST_TOWER_TOP.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FireboxBlockEntity>> FIREBOX =
        BLOCK_ENTITIES.register("firebox", () -> BlockEntityType.Builder
            .of(FireboxBlockEntity::new, ModBlocks.FIREBOX.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ColdTankBlockEntity>> COLD_TANK =
        BLOCK_ENTITIES.register("cold_tank", () -> BlockEntityType.Builder
            .of(ColdTankBlockEntity::new, ModBlocks.COLD_TANK.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IceCellarControllerBlockEntity>> ICE_CELLAR_CONTROLLER =
        BLOCK_ENTITIES.register("ice_cellar_controller", () -> BlockEntityType.Builder
            .of(IceCellarControllerBlockEntity::new, ModBlocks.ICE_CELLAR_CONTROLLER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IceCellarColdTankBlockEntity>> ICE_CELLAR_COLD_TANK =
        BLOCK_ENTITIES.register("ice_cellar_cold_tank", () -> BlockEntityType.Builder
            .of(IceCellarColdTankBlockEntity::new, ModBlocks.ICE_CELLAR_COLD_TANK.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<IceCellarDryerBlockEntity>> ICE_CELLAR_DRYER =
        BLOCK_ENTITIES.register("ice_cellar_dryer", () -> BlockEntityType.Builder
            .of(IceCellarDryerBlockEntity::new, ModBlocks.ICE_CELLAR_DRYER.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FertigationTankBlockEntity>> FERTIGATION_TANK =
        BLOCK_ENTITIES.register("fertigation_tank", () -> BlockEntityType.Builder
            .of(FertigationTankBlockEntity::new, ModBlocks.FERTIGATION_TANK.get())
            .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DripEmitterBlockEntity>> DRIP_EMITTER =
        BLOCK_ENTITIES.register("drip_emitter", () -> BlockEntityType.Builder
            .of(DripEmitterBlockEntity::new,
                ModBlocks.DRIP_EMITTER.get(),
                ModBlocks.SMART_DRIP_EMITTER.get())
            .build(null));

    private static Block[] tfcHorizontalSupportBlocks()
    {
        return Arrays.stream(Wood.values())
            .map(wood -> TFCBlocks.WOODS.get(wood).get(Wood.BlockType.HORIZONTAL_SUPPORT).get())
            .toArray(Block[]::new);
    }

    private ModBlockEntities() {}
}
