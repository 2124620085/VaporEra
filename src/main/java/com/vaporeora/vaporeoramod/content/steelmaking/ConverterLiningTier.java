package com.vaporeora.vaporeoramod.content.steelmaking;

import net.minecraft.world.item.ItemStack;

/**
 * Refractory lining installed in the converter's dedicated lining slot.
 *
 * <p>Acid silica linings are cheap and hold heat slightly better, but cannot
 * remove phosphorus. Basic dolomite and magnesia-carbon linings enable
 * dephosphorization (and assist desulfurization) when paired with lime or
 * converter flux.</p>
 */
public enum ConverterLiningTier
{
    NONE(0, "none", 0, false, 1.0f, 1.0f),
    ACID(1, "acid", 20, false, 1.0f, 0.85f),
    BASIC(2, "basic", 12, true, 1.0f, 1.0f),
    MAGNESIA_CARBON(3, "magnesia_carbon", 30, true, 1.5f, 0.55f);

    private final int id;
    private final String key;
    private final int maxUses;
    private final boolean basic;
    private final float refiningSpeedMultiplier;
    private final float coolingMultiplier;

    ConverterLiningTier(int id, String key, int maxUses, boolean basic,
                        float refiningSpeedMultiplier, float coolingMultiplier)
    {
        this.id = id;
        this.key = key;
        this.maxUses = maxUses;
        this.basic = basic;
        this.refiningSpeedMultiplier = refiningSpeedMultiplier;
        this.coolingMultiplier = coolingMultiplier;
    }

    public int id()
    {
        return id;
    }

    public String translationSuffix()
    {
        return key;
    }

    public int maxUses()
    {
        return maxUses;
    }

    public boolean isBasic()
    {
        return basic;
    }

    public float refiningSpeedMultiplier()
    {
        return refiningSpeedMultiplier;
    }

    public float coolingMultiplier()
    {
        return coolingMultiplier;
    }

    public static ConverterLiningTier fromStack(ItemStack stack)
    {
        return stack.getItem() instanceof ConverterLiningItem item ? item.tier() : NONE;
    }

    public static ConverterLiningTier byId(int id)
    {
        for (ConverterLiningTier tier : values())
        {
            if (tier.id == id)
            {
                return tier;
            }
        }
        return NONE;
    }
}
