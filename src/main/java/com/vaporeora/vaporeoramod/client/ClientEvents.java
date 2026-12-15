package com.vaporeora.vaporeoramod.client;

import com.eerussianguy.firmalife.common.items.FLFoodTraits;
import com.eerussianguy.firmalife.common.items.FLItems;
import com.mojang.blaze3d.platform.InputConstants;
import com.vaporeora.vaporeoramod.network.OpenBackpackPacket;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModEntities;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModFoodTraits;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.client.screen.NutritionScreen;
import net.dries007.tfc.common.component.food.FoodCapability;
import net.dries007.tfc.common.items.TFCItems;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.WanderingTraderRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.neoforged.neoforge.client.model.DynamicFluidContainerModel;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashSet;
import java.util.Set;

@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class ClientEvents
{
    public static final KeyMapping OPEN_BACKPACK = new KeyMapping(
        "key.vaporeora.open_backpack",
        InputConstants.KEY_B,
        "key.categories.vaporeora"
    );

    private ClientEvents() {}

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event)
    {
        event.register(OPEN_BACKPACK);
    }

    @SubscribeEvent
    public static void clientTick(ClientTickEvent.Post event)
    {
        while (OPEN_BACKPACK.consumeClick())
        {
            PacketDistributor.sendToServer(new OpenBackpackPacket());
        }
    }

    /**
     * Firmalife only shows its dried textures when the food has
     * {@code firmalife:dried}. Re-register the same model property as a
     * superset so kiln-dried fruit (our {@code vaporeora:dried}) uses the same
     * texture set without changing the actual trait.
     */
    @SubscribeEvent
    public static void registerDriedModelProperty(FMLClientSetupEvent event)
    {
        event.enqueueWork(() ->
        {
            for (final Item item : itemsWithDriedModel())
            {
                ItemProperties.register(item,
                    ResourceLocation.fromNamespaceAndPath("firmalife", "dry"),
                    (stack, level, entity, seed) -> hasDriedLook(stack) ? 1f : 0f);
            }
        });
    }

    @SubscribeEvent
    public static void registerBucketTints(RegisterColorHandlersEvent.Item event)
    {
        final var colors = new DynamicFluidContainerModel.Colors();
        for (var entry : ModItems.ITEMS.getEntries())
        {
            if (entry.get() instanceof BucketItem bucket)
            {
                event.register(colors, bucket);
            }
        }
    }

    /**
     * Vegetables have no dedicated dried textures. Tint the normal texture
     * brown instead, so dried vegetables are still visually distinct.
     */
    @SubscribeEvent
    public static void registerDriedTints(RegisterColorHandlersEvent.Item event)
    {
        final Set<Item> withModel = itemsWithDriedModel();
        TFCItems.FOOD.forEach((food, item) ->
        {
            final Item value = item.get();
            if (!withModel.contains(value))
            {
                // Item tints are ARGB: the alpha byte must be 0xFF, otherwise
                // the icon renders fully transparent (blank).
                event.register((stack, tintIndex) ->
                    tintIndex == 0 && hasDriedLook(stack) ? 0xFFB08050 : -1, value);
            }
        });
    }

    private static Set<Item> itemsWithDriedModel()
    {
        final Set<Item> items = new HashSet<>();
        TFCItems.FOOD.forEach((food, item) ->
        {
            if (FLItems.TFC_FRUITS.contains(food))
            {
                items.add(item.get());
            }
        });
        FLItems.FRUITS.forEach((food, item) -> items.add(item.get()));
        return items;
    }

    private static boolean hasDriedLook(ItemStack stack)
    {
        return FoodCapability.hasTrait(stack, ModFoodTraits.DRIED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.DEHYDRATED_PICKLED)
            || FoodCapability.hasTrait(stack, ModFoodTraits.CANDIED)
            || FoodCapability.hasTrait(stack, FLFoodTraits.DRIED);
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event)
    {
        event.register(ModMenus.ROASTING_FURNACE.get(), RoastingFurnaceScreen::new);
        event.register(ModMenus.LEACHING_VAT.get(), LeachingVatScreen::new);
        event.register(ModMenus.METAL_CONDENSER.get(), MetalCondenserScreen::new);
        event.register(ModMenus.SMELTING_FURNACE.get(), SmeltingFurnaceScreen::new);
        event.register(ModMenus.CONVERTING_FURNACE.get(), ConvertingFurnaceScreen::new);
        event.register(ModMenus.BESSEMER_CONVERTER.get(), BessemerConverterScreen::new);
        event.register(ModMenus.SMOKING_OVEN.get(), SmokingOvenScreen::new);
        event.register(ModMenus.DRYING_KILN.get(), DryingKilnScreen::new);
        event.register(ModMenus.TEST_TRADE_POST.get(), TestTradePostScreen::new);
        event.register(ModMenus.TRADE_POST.get(), TradeScreen::new);
        event.register(ModMenus.CHARCOAL_KILN.get(), CharcoalKilnScreen::new);
        event.register(ModMenus.MECHANICAL_HAMMER.get(), MechanicalHammerScreen::new);
        event.register(ModMenus.COMPOST_TOWER.get(), CompostTowerScreen::new);
        event.register(ModMenus.ALGAE_POND.get(), AlgaePondScreen::new);
        event.register(ModMenus.FIREBOX.get(), FireboxScreen::new);
        event.register(ModMenus.HOT_BLAST_STOVE.get(), HotBlastStoveScreen::new);
        event.register(ModMenus.LARGE_CRUCIBLE.get(), LargeCrucibleScreen::new);
        event.register(ModMenus.RETORT.get(), RetortScreen::new);
        event.register(ModMenus.COLD_TANK.get(), ColdTankScreen::new);
        event.register(ModMenus.FERTIGATION_TANK.get(), FertigationTankScreen::new);
        event.register(ModMenus.BAG.get(), BagScreen::new);
        event.register(ModMenus.THERMOS.get(), ThermosScreen::new);
        event.register(ModMenus.BACKPACK.get(), BackpackScreen::new);
    }

    @SubscribeEvent
    public static void onScreenInit(ScreenEvent.Init.Post event)
    {
        if (event.getScreen() instanceof NutritionScreen nutrition)
        {
            // TFC's five inventory tabs sit at x = guiLeft + 176, y = 4/27/50/
            // 73/96. The next slot is y = 119; use the same 24x22 tab column.
            event.addListener(new PathologyTabButton(
                nutrition.getGuiLeft() + 174,
                nutrition.getGuiTop() + 119));
        }
    }

    @SubscribeEvent
    public static void registerGuiLayers(RegisterGuiLayersEvent event)
    {
        event.registerBelowAll(
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "breath_vignette"),
            BreathHudLayer::renderVignette);
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "breath_hud"),
            new BreathHudLayer());
        event.registerAboveAll(
            ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "air_bubble_hud"),
            new AirBubbleHudLayer());
    }

    @SubscribeEvent
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Pre event)
    {
        final Minecraft minecraft = Minecraft.getInstance();
        if (VanillaGuiLayers.AIR_LEVEL.equals(event.getName())
            && minecraft.player != null
            && ClientBreathStatus.maxOxygen() > 0)
        {
            // The custom row draws the same sprites but empties from the
            // right; hiding the vanilla layer avoids a double bubble row.
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void registerClientExtensions(RegisterClientExtensionsEvent event)
    {
        event.registerItem(new IClientItemExtensions()
        {
            private CarcassRenderer.Item renderer;

            @Override
            public net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer getCustomRenderer()
            {
                if (renderer == null) renderer = new CarcassRenderer.Item();
                return renderer;
            }
        }, com.vaporeora.vaporeoramod.registry.ModItems.CARCASS.get());
        final ResourceLocation still = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/tar_still");
        final ResourceLocation flow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/tar_flow");

        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return still;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return flow;
            }

            @Override
            public int getTintColor()
            {
                return 0xFF3B2A18;
            }
        }, ModFluids.TAR_TYPE.get());

        final ResourceLocation urineStill = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/urine_still");
        final ResourceLocation urineFlow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/urine_flow");
        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return urineStill;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return urineFlow;
            }

            @Override
            public int getTintColor()
            {
                return 0xFFD9C56A;
            }
        }, ModFluids.URINE_TYPE.get());

        final ResourceLocation bloodStill = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/blood_still");
        final ResourceLocation bloodFlow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/blood_flow");
        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return bloodStill;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return bloodFlow;
            }

            @Override
            public int getTintColor()
            {
                return 0xFF7A1515;
            }
        }, ModFluids.BLOOD_TYPE.get());

        final ResourceLocation refinedOilStill = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/refined_tallow_oil_still");
        final ResourceLocation refinedOilFlow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/refined_tallow_oil_flow");
        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return refinedOilStill;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return refinedOilFlow;
            }

            @Override
            public int getTintColor()
            {
                return 0xFFE0A33C;
            }
        }, ModFluids.REFINED_TALLOW_OIL_TYPE.get());

        final ResourceLocation liquorStill = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/niter_liquor_still");
        final ResourceLocation liquorFlow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/niter_liquor_flow");
        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return liquorStill;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return liquorFlow;
            }

            @Override
            public int getTintColor()
            {
                return 0xFFB9B2A0;
            }
        }, ModFluids.NITER_LIQUOR_TYPE.get());

        final ResourceLocation brineStill = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/potassium_brine_still");
        final ResourceLocation brineFlow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/potassium_brine_flow");
        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return brineStill;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return brineFlow;
            }

            @Override
            public int getTintColor()
            {
                return 0xFFE6DFD2;
            }
        }, ModFluids.POTASSIUM_BRINE_TYPE.get());

        // All liquid fertilizers share the grayscale texture and differ only
        // by tint, so the tank and drip particles show the right color.
        registerFertilizerTint(event, ModFluids.LIQUID_FERTILIZER_TYPE.get(), 0xFF6F9B3A);
        registerFertilizerTint(event, ModFluids.FISH_FERTILIZER_TYPE.get(), 0xFF8C5A2E);
        registerFertilizerTint(event, ModFluids.FEATHER_FERTILIZER_TYPE.get(), 0xFFC8B45A);
        registerFertilizerTint(event, ModFluids.MANURE_FERTILIZER_TYPE.get(), 0xFF6A4A28);
        registerFertilizerTint(event, ModFluids.MIXED_FERTILIZER_TYPE.get(), 0xFF4E8C7A);
        registerFertilizerTint(event, ModFluids.POTASSIUM_FERTILIZER_TYPE.get(), 0xFFB9A7D6);
        registerFertilizerTint(event, ModFluids.NITROGEN_SOLUTION_TYPE.get(), 0xFF6EAA78);
        registerFertilizerTint(event, ModFluids.PHOSPHORUS_SOLUTION_TYPE.get(), 0xFFBE7840);
        registerFertilizerTint(event, ModFluids.POTASSIUM_SOLUTION_TYPE.get(), 0xFFC8BEEB);
        registerFertilizerTint(event, ModFluids.IRON_ACETATE_SOLUTION_TYPE.get(), 0xFFAA6243);
        registerFertilizerTint(event, ModFluids.ALGAE_LIQUOR_TYPE.get(), 0xFF5C832D);
        registerFertilizerTint(event, ModFluids.COLD_WATER_TYPE.get(), 0xFF5FA8C8);
        registerFertilizerTint(event, ModFluids.ICE_WATER_TYPE.get(), 0xFFB8E8F0);
        registerFertilizerTint(event, ModFluids.MASTER_ALLOY_TYPE.get(), 0xFFB97958);
    }

    private static void registerFertilizerTint(RegisterClientExtensionsEvent event, FluidType type, int tint)
    {
        final ResourceLocation still = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/liquid_fertilizer_still");
        final ResourceLocation flow = ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/liquid_fertilizer_flow");
        event.registerFluidType(new IClientFluidTypeExtensions()
        {
            @Override
            public ResourceLocation getStillTexture()
            {
                return still;
            }

            @Override
            public ResourceLocation getFlowingTexture()
            {
                return flow;
            }

            @Override
            public int getTintColor()
            {
                return tint;
            }
        }, type);
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event)
    {
        event.registerEntityRenderer(ModEntities.MERCHANT.get(), WanderingTraderRenderer::new);
        event.registerEntityRenderer(ModEntities.CARAVAN_GUARD.get(), net.minecraft.client.renderer.entity.WolfRenderer::new);
        event.registerEntityRenderer(ModEntities.CARAVAN_MULE.get(), context ->
            new net.dries007.tfc.client.render.entity.TFCChestedHorseRenderer<>(context, 0.92F,
                net.dries007.tfc.client.RenderHelpers.layerId("mule"), "mule"));
        event.registerBlockEntityRenderer(ModBlockEntities.ALGAE_POND_CONTROLLER.get(), PondFishRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CARCASS.get(), CarcassRenderer.Ground::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BUTCHER_BLOCK.get(), CarcassRenderer.Table::new);
        event.registerBlockEntityRenderer(ModBlockEntities.HAMMER_ANVIL.get(), HammerAnvilRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.SAWMILL.get(), SawmillRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.MECHANICAL_HAMMER.get(), MechanicalHammerRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.FIREBOX.get(), FireboxRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.TINNING_POT.get(), TinningPotRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.BESSEMER_CONVERTER.get(), BessemerConverterRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.LARGE_CRUCIBLE.get(), LargeCrucibleRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.COMPOST_TOWER_POWER_PORT.get(), CompostShaftRenderer::new);
    }

    @SubscribeEvent
    public static void registerCarcassReloadListener(RegisterClientReloadListenersEvent event)
    {
        event.registerReloadListener(CarcassRenderer.POSES);
    }
}
