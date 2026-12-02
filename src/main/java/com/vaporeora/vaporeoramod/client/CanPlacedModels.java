package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.registry.ModItems;
import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.client.render.blockentity.PlacedItemBlockEntityRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Registers 3D models for our cans in TFC's placed-item renderer. Firmalife's
 * jarbnet looks items up in this map; an item without an entry is not drawn on
 * the shelf at all, so this is required for jarbnet compatibility, not just
 * decoration.
 *
 * <p>The models use the same footprint as TFC's jar (x/z 1..6, y 0..6), so they
 * sit in the six jarbnet slots exactly like firmalife fruit preserves. They are
 * also used whenever a can is thrown on the ground as a placed item.</p>
 */
@EventBusSubscriber(modid = vaporeora.MODID, value = Dist.CLIENT)
public final class CanPlacedModels
{
    private CanPlacedModels() {}

    @SubscribeEvent
    public static void register(FMLClientSetupEvent event)
    {
        event.enqueueWork(() ->
        {
            put(ModItems.EMPTY_CAN.get(), "empty");
            put(ModItems.DAIRY_CAN.get(), "dairy");
            put(ModItems.MEAT_CAN.get(), "meat");
            put(ModItems.VEGETABLE_CAN.get(), "vegetable");
            put(ModItems.BREAD_CAN.get(), "bread");
            put(ModItems.FRUIT_CAN.get(), "fruit");
        });
    }

    private static void put(Item item, String name)
    {
        PlacedItemBlockEntityRenderer.MODELS.put(item, new PlacedItemBlockEntityRenderer.Provider(
            ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "block/can/" + name)),
            RenderType.solid()
        ));
    }
}
