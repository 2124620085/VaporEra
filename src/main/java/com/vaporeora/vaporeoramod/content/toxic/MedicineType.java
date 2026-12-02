package com.vaporeora.vaporeoramod.content.toxic;

import com.vaporeora.vaporeoramod.recipe.RoastingHazard;

/**
 * The three framework medicines. Recipes are intentionally not added yet; the
 * items are available from the creative tab for testing.
 */
public enum MedicineType
{
    IRON_HYDROXIDE(RoastingHazard.ARSENIC, true, true, 600, "iron_hydroxide"),
    COUGH_SYRUP(RoastingHazard.SULFUR_DIOXIDE, false, true, 1200, "cough_syrup"),
    ACTIVATED_CHARCOAL(null, false, false, 1800, "activated_charcoal");

    private final RoastingHazard target;
    private final boolean curesAcute;
    private final boolean usesCourse;
    private final int cooldownTicks;
    private final String name;

    MedicineType(RoastingHazard target, boolean curesAcute, boolean usesCourse, int cooldownTicks, String name)
    {
        this.target = target;
        this.curesAcute = curesAcute;
        this.usesCourse = usesCourse;
        this.cooldownTicks = cooldownTicks;
        this.name = name;
    }

    public RoastingHazard target()
    {
        return target;
    }

    public boolean curesAcute()
    {
        return curesAcute;
    }

    public boolean usesCourse()
    {
        return usesCourse;
    }

    public int cooldownTicks()
    {
        return cooldownTicks;
    }

    public String itemName()
    {
        return name;
    }

    public String usedKey()
    {
        return "message.vaporeora.medicine." + name + ".used";
    }

    public String tooltipKey()
    {
        return "tooltip.vaporeora.medicine." + name;
    }
}
