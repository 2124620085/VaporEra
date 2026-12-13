package com.vaporeora.vaporeoramod.content.agriculture.compost;

import java.util.Locale;

import com.vaporeora.vaporeoramod.Config;
import net.minecraft.network.chat.Component;

public enum CompostCrisis
{
    COLD_SNAP(-0.04, 0, 1),
    HEAT_WAVE(0.04, 0, 1),
    DROUGHT(0, -0.065, 1),
    COMPACTION(0, 0, 2);

    final double heat;
    final double moisture;
    final int compactionMultiplier;

    CompostCrisis(double heat, double moisture, int compactionMultiplier)
    {
        this.heat = heat;
        this.moisture = moisture;
        this.compactionMultiplier = compactionMultiplier;
    }

    int weight(double ambient)
    {
        return switch (this)
        {
            case COLD_SNAP -> ambient < 10 ? 4 : ambient >= 25 ? 1 : 2;
            case HEAT_WAVE -> ambient >= 25 ? 4 : ambient < 10 ? 1 : 2;
            case DROUGHT, COMPACTION -> 2;
        };
    }

    public Component label()
    {
        return Component.translatable(key());
    }

    public Component tip()
    {
        return Component.translatable(key() + ".tip");
    }

    private String key()
    {
        return "gui.vaporeora.compost_tower.crisis." + name().toLowerCase(Locale.ROOT);
    }

    int lower()
    {
        return switch (this)
        {
            case COLD_SNAP, HEAT_WAVE -> Config.COMPOST_TOWER_TEMPERATURE_BAND_MIN.get();
            case DROUGHT -> Config.COMPOST_TOWER_MOISTURE_BAND_MIN.get();
            case COMPACTION -> 0;
        };
    }

    int upper()
    {
        final int upper = switch (this)
        {
            case COLD_SNAP, HEAT_WAVE -> Config.COMPOST_TOWER_TEMPERATURE_BAND_MAX.get();
            case DROUGHT -> Config.COMPOST_TOWER_MOISTURE_BAND_MAX.get();
            case COMPACTION -> Config.COMPOST_TOWER_COMPACTION_BAND_MAX.get();
        };
        return Math.max(lower(), upper);
    }

    double affectedValue(double temperature, double moisture, double compaction)
    {
        return switch (this)
        {
            case COLD_SNAP, HEAT_WAVE -> temperature;
            case DROUGHT -> moisture;
            case COMPACTION -> compaction;
        };
    }
}
