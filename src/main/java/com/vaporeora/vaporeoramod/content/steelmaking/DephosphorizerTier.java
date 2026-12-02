package com.vaporeora.vaporeoramod.content.steelmaking;

import net.minecraft.world.item.ItemStack;

/**
 * Refining-additive tiers for phosphorus control (plus the creative universal
 * test additive).
 *
 * <p>Survival progression uses lime / industrial dephosphorizer (which require a
 * basic lining and the low-carbon period C <= 0.50%). The creative tier ignores
 * lining and carbon restrictions and also clears S/Si/Mn.</p>
 */
public enum DephosphorizerTier
{
    NONE(0f, 0f, 0f, 0f, false, false, false),
    LIME(0.70f, 0.0008f, 1500f, 0.50f, true, true, false),
    CONVERTER_FLUX(0.85f, 0.0011f, 1450f, 0.50f, true, true, false),
    INDUSTRIAL(0.95f, 0.0014f, 1400f, 0.65f, true, true, false),
    CREATIVE(1f, 0.0015f, 1300f, 99f, false, false, true);

    private final float maxRemoval;
    private final float removalPerTick;
    private final float minTemperature;
    private final float maxCarbon;
    private final boolean consumed;
    private final boolean requiresBasicLining;
    private final boolean removesAllImpurities;

    DephosphorizerTier(float maxRemoval, float removalPerTick, float minTemperature,
                       float maxCarbon, boolean consumed, boolean requiresBasicLining,
                       boolean removesAllImpurities)
    {
        this.maxRemoval = maxRemoval;
        this.removalPerTick = removalPerTick;
        this.minTemperature = minTemperature;
        this.maxCarbon = maxCarbon;
        this.consumed = consumed;
        this.requiresBasicLining = requiresBasicLining;
        this.removesAllImpurities = removesAllImpurities;
    }

    public float maxRemoval()
    {
        return maxRemoval;
    }

    public float removalPerTick()
    {
        return removalPerTick;
    }

    public float minTemperature()
    {
        return minTemperature;
    }

    public float maxCarbon()
    {
        return maxCarbon;
    }

    public boolean consumed()
    {
        return consumed;
    }

    public boolean requiresBasicLining()
    {
        return requiresBasicLining;
    }

    public boolean removesAllImpurities()
    {
        return removesAllImpurities;
    }

    public int removalPercent()
    {
        return Math.round(maxRemoval * 100f);
    }

    public static DephosphorizerTier fromStack(ItemStack stack)
    {
        if (stack.getItem() instanceof DephosphorizerItem item)
        {
            return item.tier();
        }
        if (stack.is(com.vaporeora.vaporeoramod.registry.ModTags.Items.SMELTER_FLUX))
        {
            return LIME;
        }
        return NONE;
    }
}
