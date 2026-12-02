package com.vaporeora.vaporeoramod.content.hammer;

/**
 * Machine state shown by the GUI indicator light and, later, by the toolkit
 * item when the player right-clicks the machine.
 */
public enum MechanicalHammerStatus
{
    IDLE,
    NO_POWER,
    WRONG_ROTATION,
    NO_ANVIL,
    NO_WORKPIECE,
    NO_RECIPE,
    SELECT_RECIPE,
    ANVIL_TIER_TOO_LOW,
    HEATING,
    TOO_COLD,
    NO_FUEL,
    NO_FLUX,
    NO_HAMMER,
    UNLIT,
    OUTPUT_FULL,
    WELDING,
    FORGING
}
