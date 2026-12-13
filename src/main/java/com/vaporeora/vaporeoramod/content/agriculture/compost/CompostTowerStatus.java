package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.Locale;

public enum CompostTowerStatus
{
    NEEDS_BED,
    NEEDS_WATER,
    READY,
    FERMENTING,
    TEMPERATURE_PAUSED,
    OUTPUT_FULL,
    FAILED;

    public String translationKey()
    {
        return "gui.vaporeora.compost_tower.status." + name().toLowerCase(Locale.ROOT);
    }
}
