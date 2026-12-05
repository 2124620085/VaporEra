package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.trade.MerchantEntity;
import com.vaporeora.vaporeoramod.content.trade.CaravanGuard;
import com.vaporeora.vaporeoramod.content.trade.CaravanMule;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractChestedHorse;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities
{
    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(Registries.ENTITY_TYPE, vaporeora.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<MerchantEntity>> MERCHANT =
        ENTITIES.register("merchant", () -> EntityType.Builder.of(MerchantEntity::new, MobCategory.CREATURE)
            .sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build("vaporeora:merchant"));
    public static final DeferredHolder<EntityType<?>, EntityType<CaravanGuard>> CARAVAN_GUARD =
        ENTITIES.register("caravan_guard", () -> EntityType.Builder.of(CaravanGuard::new, MobCategory.CREATURE)
            .sized(0.6F, 0.85F).eyeHeight(0.68F).clientTrackingRange(10).build("vaporeora:caravan_guard"));
    public static final DeferredHolder<EntityType<?>, EntityType<CaravanMule>> CARAVAN_MULE =
        ENTITIES.register("caravan_mule", () -> EntityType.Builder.of(CaravanMule::new, MobCategory.CREATURE)
            .sized(1.3964844F, 1.6F).eyeHeight(1.52F).clientTrackingRange(10).build("vaporeora:caravan_mule"));

    public static void registerAttributes(EntityAttributeCreationEvent event)
    {
        event.put(MERCHANT.get(), WanderingTrader.createMobAttributes().build());
        event.put(CARAVAN_GUARD.get(), Wolf.createAttributes().build());
        event.put(CARAVAN_MULE.get(), AbstractChestedHorse.createBaseChestedHorseAttributes().build());
    }

    private ModEntities() {}
}
