package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.vaporeora;

import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Registers the converter cage and vessel as standalone models. They are not
 * attached to a blockstate, so the block model pipeline never has to slice a
 * 48x48x48 machine into 16x16x16 pieces.
 */
@EventBusSubscriber(modid = vaporeora.MODID, bus = Bus.MOD, value = Dist.CLIENT)
public final class BessemerModelEvents
{
    private BessemerModelEvents()
    {
    }

    @SubscribeEvent
    public static void registerAdditionalModels(ModelEvent.RegisterAdditional event)
    {
        event.register(new ModelResourceLocation(
            ResourceLocation.fromNamespaceAndPath("vaporeora", "block/bessemer_frame"), "standalone"));
        event.register(new ModelResourceLocation(
            ResourceLocation.fromNamespaceAndPath("vaporeora", "block/bessemer_vessel"), "standalone"));
    }
}
