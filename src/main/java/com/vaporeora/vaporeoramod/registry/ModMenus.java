package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerMenu;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondMenu;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ColdTankMenu;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxMenu;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankMenu;
import com.vaporeora.vaporeoramod.content.casting.MetalCondenserMenu;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnMenu;
import com.vaporeora.vaporeoramod.content.food.drying.DryingKilnMenu;
import com.vaporeora.vaporeoramod.content.food.canning.RetortMenu;
import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenMenu;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerMenu;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveMenu;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleMenu;
import com.vaporeora.vaporeoramod.content.qol.backpack.BackpackMenu;
import com.vaporeora.vaporeoramod.content.qol.bag.BagMenu;
import com.vaporeora.vaporeoramod.content.qol.thermos.ThermosMenu;
import com.vaporeora.vaporeoramod.content.roasting.LeachingVatMenu;
import com.vaporeora.vaporeoramod.content.roasting.RoastingFurnaceMenu;
import com.vaporeora.vaporeoramod.content.converting.ConvertingFurnaceMenu;
import com.vaporeora.vaporeoramod.content.steelmaking.BessemerConverterMenu;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceMenu;
import com.vaporeora.vaporeoramod.vaporeora;
import com.vaporeora.vaporeoramod.content.trade.TestTradePostMenu;
import com.vaporeora.vaporeoramod.content.trade.TradeMenu;
import com.vaporeora.vaporeoramod.content.trade.TradePostView;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus
{
    public static final DeferredRegister<MenuType<?>> MENUS =
        DeferredRegister.create(Registries.MENU, vaporeora.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<TestTradePostMenu>> TEST_TRADE_POST =
        MENUS.register("test_trade_post", () -> IMenuTypeExtension.create((id, inventory, data) ->
            new TestTradePostMenu(id, inventory, net.minecraft.world.inventory.ContainerLevelAccess.NULL)));

    public static final DeferredHolder<MenuType<?>, MenuType<TradeMenu>> TRADE_POST =
        MENUS.register("trade_post", () -> IMenuTypeExtension.create((id, inventory, data) ->
            new TradeMenu(id, inventory, TradePostView.read(data))));

    public static final DeferredHolder<MenuType<?>, MenuType<RoastingFurnaceMenu>> ROASTING_FURNACE =
        MENUS.register("roasting_furnace", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new RoastingFurnaceMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<LeachingVatMenu>> LEACHING_VAT =
        MENUS.register("leaching_vat", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new LeachingVatMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<MetalCondenserMenu>> METAL_CONDENSER =
        MENUS.register("metal_condenser", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new MetalCondenserMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<SmokingOvenMenu>> SMOKING_OVEN =
        MENUS.register("smoking_oven", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new SmokingOvenMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<DryingKilnMenu>> DRYING_KILN =
        MENUS.register("drying_kiln", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new DryingKilnMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<SmeltingFurnaceMenu>> SMELTING_FURNACE =
        MENUS.register("smelting_furnace", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new SmeltingFurnaceMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<ConvertingFurnaceMenu>> CONVERTING_FURNACE =
        MENUS.register("converting_furnace", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new ConvertingFurnaceMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<BessemerConverterMenu>> BESSEMER_CONVERTER =
        MENUS.register("bessemer_converter", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new BessemerConverterMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<CharcoalKilnMenu>> CHARCOAL_KILN =
        MENUS.register("charcoal_kiln", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new CharcoalKilnMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<MechanicalHammerMenu>> MECHANICAL_HAMMER =
        MENUS.register("mechanical_hammer", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new MechanicalHammerMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<CompostTowerMenu>> COMPOST_TOWER =
        MENUS.register("compost_tower", () -> IMenuTypeExtension.create(
            (id, inventory, buffer) -> new CompostTowerMenu(id, inventory, buffer)));

    public static final DeferredHolder<MenuType<?>, MenuType<AlgaePondMenu>> ALGAE_POND =
        MENUS.register("algae_pond", () -> new MenuType<>(AlgaePondMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<FireboxMenu>> FIREBOX =
        MENUS.register("firebox", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new FireboxMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<ColdTankMenu>> COLD_TANK =
        MENUS.register("cold_tank", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new ColdTankMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<FertigationTankMenu>> FERTIGATION_TANK =
        MENUS.register("fertigation_tank", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new FertigationTankMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<BagMenu>> BAG =
        MENUS.register("bag", () -> IMenuTypeExtension.create(BagMenu::create));

    public static final DeferredHolder<MenuType<?>, MenuType<ThermosMenu>> THERMOS =
        MENUS.register("thermos", () -> IMenuTypeExtension.create(ThermosMenu::create));

    public static final DeferredHolder<MenuType<?>, MenuType<BackpackMenu>> BACKPACK =
        MENUS.register("backpack", () -> IMenuTypeExtension.create(BackpackMenu::create));

    public static final DeferredHolder<MenuType<?>, MenuType<HotBlastStoveMenu>> HOT_BLAST_STOVE =
        MENUS.register("hot_blast_stove", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new HotBlastStoveMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<RetortMenu>> RETORT =
        MENUS.register("retort", () -> IMenuTypeExtension.create((containerId, inventory, data) ->
            new RetortMenu(containerId, inventory, data)));

    public static final DeferredHolder<MenuType<?>, MenuType<LargeCrucibleMenu>> LARGE_CRUCIBLE =
        MENUS.register("large_crucible", () -> IMenuTypeExtension.create((id, inventory, data) -> new LargeCrucibleMenu(id, inventory, data)));

    private ModMenus() {}
}
