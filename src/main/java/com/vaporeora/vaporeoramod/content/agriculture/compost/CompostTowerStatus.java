package com.vaporeora.vaporeoramod.content.agriculture.compost;

/**
 * Short status shown by the compost tower GUI. Each value maps to a lang key
 * so the same state is readable in the world and in the interface.
 */
public enum CompostTowerStatus
{
    IDLE("message.vaporeora.compost_tower.idle"),
    NEED_MATERIALS("message.vaporeora.compost_tower.need_materials"),
    NEED_WATER("message.vaporeora.compost_tower.need_water"),
    NEED_FUEL("message.vaporeora.compost_tower.need_fuel"),
    HEATING("message.vaporeora.compost_tower.heating"),
    FERMENTING("message.vaporeora.compost_tower.fermenting"),
    NEED_TURN("message.vaporeora.compost_tower.need_turn"),
    TOO_COLD("message.vaporeora.compost_tower.too_cold"),
    SPOILED("message.vaporeora.compost_tower.spoiled"),
    OUTPUT_FULL("message.vaporeora.compost_tower.output_full");

    private final String translationKey;

    CompostTowerStatus(String translationKey)
    {
        this.translationKey = translationKey;
    }

    public String translationKey()
    {
        return translationKey;
    }
}
