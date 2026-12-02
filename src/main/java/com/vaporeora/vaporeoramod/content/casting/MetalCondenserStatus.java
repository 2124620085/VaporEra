package com.vaporeora.vaporeoramod.content.casting;

/**
 * Short status shown by the metal condenser GUI and the action bar.
 */
public enum MetalCondenserStatus
{
    IDLE("message.vaporeora.metal_condenser.idle"),
    POURING("message.vaporeora.metal_condenser.pouring"),
    COOLING("message.vaporeora.metal_condenser.cooling"),
    NO_CRUCIBLE("message.vaporeora.metal_condenser.no_crucible"),
    CRUCIBLE_NOT_MOLTEN("message.vaporeora.metal_condenser.crucible_not_molten"),
    NO_MOLD("message.vaporeora.metal_condenser.no_mold"),
    OUTPUT_FULL("message.vaporeora.metal_condenser.output_full"),
    NO_FLUID("message.vaporeora.metal_condenser.no_fluid"),
    MOLD_INCOMPLETE("message.vaporeora.metal_condenser.mold_incomplete"),
    SUBSTRATE_HOT("message.vaporeora.metal_condenser.substrate_hot"),
    SUBSTRATE_MELTED("message.vaporeora.metal_condenser.substrate_melted"),
    NO_COOLANT("message.vaporeora.metal_condenser.no_coolant"),
    COOLANT_OUTPUT_FULL("message.vaporeora.metal_condenser.coolant_output_full");

    private final String translationKey;

    MetalCondenserStatus(String translationKey)
    {
        this.translationKey = translationKey;
    }

    public String translationKey()
    {
        return translationKey;
    }
}
