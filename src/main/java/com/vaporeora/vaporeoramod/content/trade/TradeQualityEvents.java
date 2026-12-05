package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.vaporeora;
import net.dries007.tfc.util.events.AnimalProductEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = vaporeora.MODID)
public final class TradeQualityEvents
{
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onAnimalProduct(AnimalProductEvent event)
    {
        if (event.getLevel().isClientSide || !(event.getEntity() instanceof LivingEntity animal))
        {
            return;
        }

        final ItemStack product = event.getProduct();
        if (!product.isEmpty())
        {
            TradeQualityHelper.apply(product, TradeQualityHelper.evaluate(animal));
        }
    }
}
