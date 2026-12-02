package com.vaporeora.vaporeoramod.content.minesupport;

/**
 * The three craftable mine support tiers.
 *
 * <p>The actual TFC support box is read from
 * {@code data/vaporeora/tfc/support/*_support_beam.json}. The range values here
 * mirror those files for reference only; editing the JSON is what changes the
 * real support range. The base capacity is used by the load formula.</p>
 */
public enum MineSupportTier
{
    // TFC's original wood beams. 20 makes a 3-block span safe and a 4-block
    // span clearly overloaded, so vanilla wood cannot replace the upgrade tiers.
    WOOD("wood", 4, 2, 2, 20.0),
    // 57 makes a 5-block span with an average roof roughly 100% loaded, so the
    // tier's practical max span lines up with its 5-block support range.
    COPPER("copper", 5, 3, 3, 57.0),
    STEEL("steel", 6, 4, 3, 80.0),
    REINFORCED_CONCRETE("reinforced_concrete", 7, 5, 4, 150.0);

    private final String id;
    private final int supportHorizontal;
    private final int supportUp;
    private final int supportDown;
    private final double baseCapacity;

    MineSupportTier(String id, int supportHorizontal, int supportUp, int supportDown, double baseCapacity)
    {
        this.id = id;
        this.supportHorizontal = supportHorizontal;
        this.supportUp = supportUp;
        this.supportDown = supportDown;
        this.baseCapacity = baseCapacity;
    }

    public String id()
    {
        return id;
    }

    public String translationKey()
    {
        return "tier.vaporeora." + id;
    }

    public int supportHorizontal()
    {
        return supportHorizontal;
    }

    public int supportUp()
    {
        return supportUp;
    }

    public int supportDown()
    {
        return supportDown;
    }

    public double baseCapacity()
    {
        return baseCapacity;
    }
}
