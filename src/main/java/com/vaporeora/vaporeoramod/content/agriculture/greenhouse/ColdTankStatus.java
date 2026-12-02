package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

/**
 * Short status messages shown by the cold tank GUI and the controller status.
 */
public enum ColdTankStatus
{
    NO_PORT,
    NO_CONTROLLER,
    DEVICE_INSIDE,
    INVALID_GREENHOUSE,
    ELECTRIC_GREENHOUSE,
    WRONG_MODE,
    NO_FLUID,
    OUTPUT_FULL,
    IDLE_TARGET,
    WAITING,
    CHARGING,
    COOLING;

    public String translationKey()
    {
        return "message.vaporeora.cold_tank." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
