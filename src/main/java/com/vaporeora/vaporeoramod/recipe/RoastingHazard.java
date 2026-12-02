package com.vaporeora.vaporeoramod.recipe;

import com.mojang.serialization.Codec;
import net.minecraft.util.StringRepresentable;

/**
 * Toxic fume produced by a roasting recipe.
 * <p>
 * The type decides the symptom pattern, how fast exposure accumulates and how
 * much protection a cloth mask gives. Carbon monoxide is reserved for the
 * charcoal kiln and closed fireboxes; it has no roasting recipe yet.
 */
public enum RoastingHazard implements StringRepresentable
{
    NONE("none"),
    SULFUR_DIOXIDE("sulfur_dioxide"),
    ARSENIC("arsenic"),
    ZINC_FUME("zinc_fume"),
    CARBON_MONOXIDE("carbon_monoxide");

    public static final Codec<RoastingHazard> CODEC = StringRepresentable.fromEnum(RoastingHazard::values);

    private final String name;

    RoastingHazard(String name)
    {
        this.name = name;
    }

    @Override
    public String getSerializedName()
    {
        return name;
    }

    /**
     * Zinc fume fever has a long latent period; arsenic symptoms take a little
     * longer to build up than simple SO2 irritation.
     */
    public double exposureDelayMultiplier()
    {
        return switch (this)
        {
            case ZINC_FUME -> 2.0;
            case ARSENIC -> 1.5;
            default -> 1.0;
        };
    }

    /**
     * How long the symptom effect lasts, relative to the base config duration.
     */
    public double symptomDurationMultiplier()
    {
        return switch (this)
        {
            case ZINC_FUME -> 6.0;
            case ARSENIC, CARBON_MONOXIDE -> 2.0;
            default -> 1.0;
        };
    }

    /**
     * Relative protection a clean cloth mask gives against this fume.
     * The configured mask protection is multiplied by this factor: a cloth
     * mask stops most dust and SO2, only part of arsenic vapour, and no CO.
     */
    public double maskProtectionFactor()
    {
        return switch (this)
        {
            case SULFUR_DIOXIDE, ZINC_FUME -> 1.0;
            case ARSENIC -> 0.67;
            default -> 0.0;
        };
    }

    /**
     * Zinc fume fever is self-limiting and does not develop into a chronic
     * condition. Carbon monoxide is reserved for future ventilation content.
     */
    public boolean causesChronic()
    {
        return this == SULFUR_DIOXIDE || this == ARSENIC;
    }

    public String translationKey()
    {
        return "gui.vaporeora.hazard." + name;
    }

    public String symptomMessageKey()
    {
        return "message.vaporeora.toxin." + name;
    }

    public static RoastingHazard fromName(String name)
    {
        for (RoastingHazard hazard : values())
        {
            if (hazard.name.equals(name))
            {
                return hazard;
            }
        }
        return NONE;
    }
}
