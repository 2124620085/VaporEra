package com.vaporeora.vaporeoramod.client.gui;

/**
 * The regions drawn on the simplified metastable Fe-Fe3C diagram used by the
 * Bessemer converter GUI.
 *
 * <p>The colours are deliberately muted: the diagram is a background for the
 * live carbon/temperature point, not a rainbow heat map.</p>
 */
public enum PhaseRegion
{
    LIQUID("liquid", 0xFF6B2A12),
    LIQUID_AUSTENITE("liquid_austenite", 0xFF8A4A1E),
    LIQUID_CEMENTITE("liquid_cementite", 0xFF9A5A24),
    AUSTENITE("austenite", 0xFF4E4E62),
    FERRITE_AUSTENITE("ferrite_austenite", 0xFF3E5266),
    AUSTENITE_CEMENTITE("austenite_cementite", 0xFF5E4E66),
    FERRITE_CEMENTITE("ferrite_cementite", 0xFF32302D);

    private final String key;
    private final int color;

    PhaseRegion(String key, int color)
    {
        this.key = key;
        this.color = color;
    }

    public String nameKey()
    {
        return "gui.vaporeora.bessemer_converter.phase.region." + key;
    }

    public String shortKey()
    {
        return nameKey() + ".short";
    }

    public int color()
    {
        return color;
    }
}
