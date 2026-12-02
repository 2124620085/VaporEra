package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

/**
 * Short status messages shown by the firebox GUI and the controller status.
 */
public enum FireboxStatus
{
    NO_PORT,
    NO_CONTROLLER,
    INVALID_GREENHOUSE,
    ELECTRIC_GREENHOUSE,
    WRONG_MODE,
    NO_FUEL,
    NO_WATER,
    IDLE_TARGET,
    WAITING,
    CHARGING,
    HEATING,
    DEVICE_INSIDE,
    ANIMAL_NO_FUEL,
    ANIMAL_NO_WATER,
    ANIMAL_HEATING;

    public boolean animalMode()
    {
        return this == ANIMAL_NO_FUEL || this == ANIMAL_NO_WATER || this == ANIMAL_HEATING;
    }

    public String translationKey()
    {
        return "message.vaporeora.firebox." + name().toLowerCase(java.util.Locale.ROOT);
    }
}
