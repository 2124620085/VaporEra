package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

/**
 * Reserved hook for external temperature devices (fire box / cold water tank).
 *
 * <p>Version one only defines the contract. A future fire box will implement
 * this with {@link Type#HEATER} and a minimum temperature; a cold water tank
 * will implement it with {@link Type#COOLER} and a maximum temperature. The
 * controller will look for implementations next to its wall ports and widen
 * the allowed target range accordingly.</p>
 */
public interface GreenhouseTemperatureSource
{
    enum Type
    {
        HEATER,
        COOLER
    }

    Type type();

    boolean isActive();

    /**
     * For a heater: the minimum temperature this device tries to reach.
     * For a cooler: the maximum temperature this device tries to reach.
     */
    float targetTemperature();
}
