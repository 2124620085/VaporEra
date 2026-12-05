package com.vaporeora.vaporeoramod;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.dries007.tfc.common.blocks.devices.IBellowsConsumer;

import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModCapabilities;
import com.vaporeora.vaporeoramod.registry.ModCreativeTabs;
import com.vaporeora.vaporeoramod.registry.ModDataComponents;
import com.vaporeora.vaporeoramod.registry.ModEntities;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import com.vaporeora.vaporeoramod.registry.ModMobEffects;
import com.vaporeora.vaporeoramod.registry.ModRecipeSerializers;
import com.vaporeora.vaporeoramod.registry.ModItemStackModifiers;
import com.vaporeora.vaporeoramod.registry.ModRecipeTypes;
import com.vaporeora.vaporeoramod.worldgen.CityRockProcessor;
import com.vaporeora.vaporeoramod.worldgen.MetallurgyCourt;
import com.vaporeora.vaporeoramod.worldgen.WootzCityStructure;
import com.vaporeora.vaporeoramod.worldgen.CityMetalLoot;
import com.vaporeora.vaporeoramod.network.ModNetwork;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(vaporeora.MODID)
public class vaporeora
{
    public static final String MODID = "vaporeora";

    public vaporeora(IEventBus modEventBus, ModContainer modContainer)
    {
        ModBlocks.BLOCKS.register(modEventBus);
        ModDataComponents.DATA_COMPONENTS.register(modEventBus);
        ModFoodTraits.TRAITS.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModFluids.FLUID_TYPES.register(modEventBus);
        ModFluids.FLUIDS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        ModEntities.ENTITIES.register(modEventBus);
        ModRecipeTypes.RECIPE_TYPES.register(modEventBus);
        ModRecipeSerializers.RECIPE_SERIALIZERS.register(modEventBus);
        ModItemStackModifiers.TYPES.register(modEventBus);
        CityRockProcessor.TYPES.register(modEventBus);
        CityMetalLoot.TYPES.register(modEventBus);
        WootzCityStructure.TYPES.register(modEventBus);
        MetallurgyCourt.PIECES.register(modEventBus);
        ModMenus.MENUS.register(modEventBus);
        ModMobEffects.MOB_EFFECTS.register(modEventBus);
        ModCreativeTabs.CREATIVE_MODE_TABS.register(modEventBus);
        modEventBus.addListener(ModCapabilities::register);
        modEventBus.addListener(ModEntities::registerAttributes);
        modEventBus.addListener(ModNetwork::register);

        // Make sure the default same-level / one-below bellows offsets are
        // present even if TFC's own initializer runs later.
        IBellowsConsumer.registerDefaultOffsets();

        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }
}
