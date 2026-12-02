package com.vaporeora.vaporeoramod.registry;

import com.vaporeora.vaporeoramod.content.agriculture.pest.RatPoisonEffect;
import com.vaporeora.vaporeoramod.content.toxic.ArsenicPoisoningEffect;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMobEffects
{
    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
        DeferredRegister.create(Registries.MOB_EFFECT, vaporeora.MODID);

    public static final DeferredHolder<MobEffect, ArsenicPoisoningEffect> ARSENIC_POISONING =
        MOB_EFFECTS.register("arsenic_poisoning", ArsenicPoisoningEffect::new);

    public static final DeferredHolder<MobEffect, RatPoisonEffect> RAT_POISON =
        MOB_EFFECTS.register("rat_poison", RatPoisonEffect::new);

    private ModMobEffects()
    {
    }
}
