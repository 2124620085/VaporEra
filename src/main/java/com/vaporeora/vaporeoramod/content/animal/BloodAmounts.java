package com.vaporeora.vaporeoramod.content.animal;

import net.dries007.tfc.common.entities.TFCEntities;
import net.dries007.tfc.common.entities.livestock.TFCAnimalProperties;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

import java.util.HashMap;
import java.util.Map;

/**
 * Blood yield per carcass species. The base value is for an average-sized
 * animal; livestock genetic size scales it by roughly +/-20%. Every animal is
 * capped at {@link #MAX_BLOOD} so a single carcass cannot fill more than one
 * and a half buckets.
 */
public final class BloodAmounts
{
    public static final int MAX_BLOOD = 1500;

    private static final Map<EntityType<?>, Integer> BASE = new HashMap<>();

    static
    {
        // Large livestock
        base(TFCEntities.COW, 1400);
        base(TFCEntities.YAK, 1500);
        base(TFCEntities.MUSK_OX, 1300);
        base(TFCEntities.HORSE, 1500);
        base(TFCEntities.DONKEY, 1200);
        base(TFCEntities.MULE, 1200);
        base(TFCEntities.DROMEDARY_CAMEL, 1500);
        base(TFCEntities.BACTRIAN_CAMEL, 1500);

        // Medium livestock
        base(TFCEntities.PIG, 1000);
        base(TFCEntities.SHEEP, 900);
        base(TFCEntities.GOAT, 800);
        base(TFCEntities.ALPACA, 900);

        // Birds
        base(TFCEntities.CHICKEN, 250);
        base(TFCEntities.DUCK, 250);
        base(TFCEntities.QUAIL, 200);

        // Wild mammals
        base(TFCEntities.BISON, 1500);
        base(TFCEntities.MOOSE, 1400);
        base(TFCEntities.WILDEBEEST, 1200);
        base(TFCEntities.BONGO, 1000);
        base(TFCEntities.GAZELLE, 650);
        base(TFCEntities.DEER, 850);
        base(TFCEntities.CARIBOU, 1100);
        base(TFCEntities.BOAR, 900);
        base(TFCEntities.RABBIT, 100);

        // Wild birds
        base(TFCEntities.GROUSE, 200);
        base(TFCEntities.PHEASANT, 225);
        base(TFCEntities.TURKEY, 350);
        base(TFCEntities.PEAFOWL, 300);
    }

    public static int of(LivingEntity entity)
    {
        final Integer base = BASE.get(entity.getType());
        if (base == null)
        {
            return 0;
        }

        float factor = 1.0f;
        if (entity instanceof TFCAnimalProperties properties)
        {
            final float size = Mth.clamp((properties.getGeneticSize() - 1) / 31.0f, 0.0f, 1.0f);
            factor = 0.8f + 0.4f * size;
        }
        return Math.min(MAX_BLOOD, Math.round(base * factor));
    }

    private static void base(TFCEntities.Id<?> id, int amount)
    {
        BASE.put(id.get(), amount);
    }

    private BloodAmounts() {}
}
