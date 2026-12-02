package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

/**
 * Data-driven damage types. The JSON lives in data/vaporeora/damage_type/ and
 * the death message key is death.attack.<message_id>.
 */
public final class ModDamageTypes
{
    public static final ResourceKey<DamageType> ARSENIC_POISONING = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "arsenic_poisoning")
    );

    public static final ResourceKey<DamageType> HYPOXIA = ResourceKey.create(
        Registries.DAMAGE_TYPE,
        ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "hypoxia")
    );

    private ModDamageTypes()
    {
    }
}
