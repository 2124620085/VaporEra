package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

/**
 * Mutable climate state for one greenhouse.
 *
 * <p>The controller computes a target temperature from the world temperature
 * (and, in a future version, from external heaters/coolers) and slowly moves
 * the current temperature toward it. The climate mixin reads the current
 * temperature for every position inside the greenhouse.</p>
 */
public final class GreenhouseClimate
{
    public enum Mode
    {
        HEAT,
        COOL
    }

    private Mode mode = Mode.HEAT;
    private float currentTemperature;
    private float targetTemperature;
    private boolean initialized;

    public void initialize(float temperature)
    {
        if (!initialized)
        {
            currentTemperature = temperature;
            targetTemperature = temperature;
            initialized = true;
        }
    }

    public void setTarget(float targetTemperature, Mode mode)
    {
        this.targetTemperature = targetTemperature;
        this.mode = mode;
    }

    public void tick(float maxStep)
    {
        if (!initialized || maxStep <= 0f)
        {
            return;
        }
        if (currentTemperature < targetTemperature)
        {
            currentTemperature = Math.min(targetTemperature, currentTemperature + maxStep);
        }
        else if (currentTemperature > targetTemperature)
        {
            currentTemperature = Math.max(targetTemperature, currentTemperature - maxStep);
        }
    }

    public Mode getMode()
    {
        return mode;
    }

    public void setMode(Mode mode)
    {
        this.mode = mode;
    }

    public float getCurrentTemperature()
    {
        return currentTemperature;
    }

    public void setCurrentTemperature(float currentTemperature)
    {
        this.currentTemperature = currentTemperature;
        this.initialized = true;
    }

    public float getTargetTemperature()
    {
        return targetTemperature;
    }

    public void setTargetTemperature(float targetTemperature)
    {
        this.targetTemperature = targetTemperature;
    }

    public boolean isInitialized()
    {
        return initialized;
    }
}
