package com.vaporeora.vaporeoramod.client.gui;

import com.vaporeora.vaporeoramod.content.steelmaking.FragmentRegrowth;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Draws a small Fe-Fe3C diagram with a live carbon/temperature marker.
 *
 * <p>The static phase fields are computed once per screen size and stored as
 * one horizontal run per colour per pixel row. At render time that is only a
 * few hundred fills, so the chart costs about the same as the rest of the
 * machine GUI.</p>
 */
public final class PhaseDiagramRenderer
{
    private static final int BORDER = 0xFF5A5048;
    private static final int BACKGROUND = 0xFF14110F;
    private static final int GRID = 0x22FFFFFF;
    private static final int AXIS_TEXT = 0xFFB8A98A;
    private static final int REGION_TEXT = 0xDDE8D8A8;
    private static final int LIQUIDUS = 0xFFFFB060;
    private static final int SOLIDUS = 0xFFFFE0A0;
    private static final int A3_ACM = 0xFFA0C0FF;
    private static final int SPECIAL_LINE = 0xFFD080D0;
    private static final int SOLIDIFICATION = 0xFFFF5050;
    private static final int WROUGHT_BAND = 0x40A8E0A0;
    private static final int STEEL_BAND = 0x40E8C070;
    private static final int TRAIL = 0xFFE8B060;

    private final int width;
    private final int height;
    private final double carbonMax;
    private final double temperatureMin;
    private final double temperatureMax;
    private final double carbonGridStep;
    private final double temperatureGridStep;
    private final List<List<Span>> rows = new ArrayList<>();

    public PhaseDiagramRenderer(int width, int height, double carbonMax,
                                double temperatureMin, double temperatureMax,
                                double carbonGridStep, double temperatureGridStep)
    {
        this.width = width;
        this.height = height;
        this.carbonMax = carbonMax;
        this.temperatureMin = temperatureMin;
        this.temperatureMax = temperatureMax;
        this.carbonGridStep = carbonGridStep;
        this.temperatureGridStep = temperatureGridStep;
        buildRows();
    }

    private record Span(int start, int end, int color)
    {
    }

    /** A sampled point of the live bath trajectory. */
    public record Point(float carbon, int temperature)
    {
    }

    private void buildRows()
    {
        for (int py = 0; py < this.height; py++)
        {
            final double temperature = temperatureAt(py);
            PhaseRegion current = PhaseDiagram.regionAt(carbonAt(0), temperature);
            int start = 0;
            final List<Span> spans = new ArrayList<>();

            for (int px = 1; px < this.width; px++)
            {
                final PhaseRegion region = PhaseDiagram.regionAt(carbonAt(px), temperature);
                if (region != current)
                {
                    spans.add(new Span(start, px, current.color()));
                    start = px;
                    current = region;
                }
            }
            spans.add(new Span(start, this.width, current.color()));
            this.rows.add(spans);
        }
    }

    private double carbonAt(int px)
    {
        return (px + 0.5) / this.width * this.carbonMax;
    }

    private double temperatureAt(int py)
    {
        return this.temperatureMax - (py + 0.5) / this.height * (this.temperatureMax - this.temperatureMin);
    }

    private int mapX(double carbon, int x)
    {
        return x + (int) Math.round(carbon / this.carbonMax * this.width);
    }

    private int mapY(double temperature, int y)
    {
        return y + (int) Math.round((this.temperatureMax - temperature)
            / (this.temperatureMax - this.temperatureMin) * this.height);
    }

    public void render(GuiGraphics guiGraphics, Font font, int x, int y,
                       float carbon, int temperature, boolean hasBatch,
                       Collection<Point> trail, double solidification,
                       double wroughtMin, double wroughtMax,
                       double steelMin, double steelMax, boolean regrowth)
    {
        guiGraphics.fill(x - 1, y - 1, x + this.width + 1, y + this.height + 1, BORDER);
        guiGraphics.fill(x, y, x + this.width, y + this.height, BACKGROUND);

        for (int py = 0; py < this.height; py++)
        {
            for (Span span : this.rows.get(py))
            {
                guiGraphics.fill(x + span.start(), y + py, x + span.end(), y + py + 1, span.color());
            }
        }

        drawGrid(guiGraphics, x, y);
        drawBand(guiGraphics, x, y, wroughtMin, wroughtMax, WROUGHT_BAND);
        drawBand(guiGraphics, x, y, steelMin, steelMax, STEEL_BAND);

        if (regrowth)
        {
            int left = mapX(FragmentRegrowth.MIN_CARBON, x);
            int right = mapX(FragmentRegrowth.MAX_CARBON, x);
            for (int column = left; column <= right; column++)
            {
                double carbonAtColumn = Mth.lerp((column - left) / (double) Math.max(1, right - left),
                    FragmentRegrowth.MIN_CARBON, FragmentRegrowth.MAX_CARBON);
                int top = mapY(FragmentRegrowth.maximumTemperature(carbonAtColumn), y);
                int bottom = mapY(FragmentRegrowth.minimumTemperature(carbonAtColumn), y);
                guiGraphics.fill(column, top, column + 1, bottom + 1, 0xB053D4A1);
            }
        }

        drawCurve(guiGraphics, x, y, 0.0, this.carbonMax,
            PhaseDiagram::liquidusTemperature, LIQUIDUS);
        drawCurve(guiGraphics, x, y, 0.0, Math.min(this.carbonMax, PhaseDiagram.MAX_AUSTENITE_CARBON),
            PhaseDiagram::solidusTemperature, SOLIDUS);
        drawCurve(guiGraphics, x, y, 0.0, Math.min(this.carbonMax, PhaseDiagram.EUTECTOID_CARBON),
            PhaseDiagram::a3Temperature, A3_ACM);
        drawCurve(guiGraphics, x, y, PhaseDiagram.EUTECTOID_CARBON,
            Math.min(this.carbonMax, PhaseDiagram.MAX_AUSTENITE_CARBON),
            PhaseDiagram::acmTemperature, A3_ACM);

        drawDashedHorizontal(guiGraphics, x, y, PhaseDiagram.EUTECTIC_TEMPERATURE, SPECIAL_LINE);
        drawDashedHorizontal(guiGraphics, x, y, PhaseDiagram.EUTECTOID_TEMPERATURE, SPECIAL_LINE);
        drawDashedHorizontal(guiGraphics, x, y, solidification, SOLIDIFICATION);

        if (hasBatch)
        {
            drawTrail(guiGraphics, x, y, trail);
            drawPoint(guiGraphics, x, y, carbon, temperature, solidification,
                wroughtMin, wroughtMax, steelMin, steelMax);
        }

        drawLabels(guiGraphics, font, x, y);
        drawAxes(guiGraphics, font, x, y);
    }

    private void drawGrid(GuiGraphics guiGraphics, int x, int y)
    {
        for (double carbon = 0.0; carbon <= this.carbonMax + 1.0E-6; carbon += this.carbonGridStep)
        {
            final int px = Mth.clamp(mapX(carbon, x), x, x + this.width - 1);
            guiGraphics.fill(px, y, px + 1, y + this.height, GRID);
        }
        for (double temperature = this.temperatureMin;
             temperature <= this.temperatureMax + 1.0E-6;
             temperature += this.temperatureGridStep)
        {
            final int py = Mth.clamp(mapY(temperature, y), y, y + this.height - 1);
            guiGraphics.fill(x, py, x + this.width, py + 1, GRID);
        }
    }

    private void drawBand(GuiGraphics guiGraphics, int x, int y,
                          double min, double max, int color)
    {
        if (max <= min)
        {
            return;
        }
        int x1 = Mth.clamp(mapX(min, x), x, x + this.width - 1);
        int x2 = Mth.clamp(mapX(max, x), x + 1, x + this.width);
        if (x2 <= x1)
        {
            x2 = Math.min(x + this.width, x1 + 1);
        }
        guiGraphics.fill(x1, y, x2, y + this.height, color);
    }

    private void drawCurve(GuiGraphics guiGraphics, int x, int y,
                           double fromCarbon, double toCarbon,
                           java.util.function.DoubleUnaryOperator temperatureOfCarbon,
                           int color)
    {
        if (toCarbon <= fromCarbon)
        {
            return;
        }

        final int steps = Math.max(8, (int) Math.round((toCarbon - fromCarbon)
            / this.carbonMax * this.width * 2.0));
        int previousX = Integer.MIN_VALUE;
        int previousY = Integer.MIN_VALUE;

        for (int i = 0; i <= steps; i++)
        {
            final double carbon = fromCarbon + (toCarbon - fromCarbon) * i / steps;
            final double temperature = temperatureOfCarbon.applyAsDouble(carbon);
            final int px = Mth.clamp(mapX(carbon, x), x, x + this.width - 1);
            final int py = Mth.clamp(mapY(temperature, y), y, y + this.height - 1);

            if (previousX != Integer.MIN_VALUE)
            {
                drawLine(guiGraphics, previousX, previousY, px, py, color);
            }
            previousX = px;
            previousY = py;
        }
    }

    private void drawLine(GuiGraphics guiGraphics, int x1, int y1, int x2, int y2, int color)
    {
        final int dx = Math.abs(x2 - x1);
        final int dy = Math.abs(y2 - y1);
        final int steps = Math.max(dx, dy);
        if (steps == 0)
        {
            guiGraphics.fill(x1, y1, x1 + 1, y1 + 1, color);
            return;
        }
        for (int i = 0; i <= steps; i++)
        {
            final int px = x1 + Math.round((x2 - x1) * i / (float) steps);
            final int py = y1 + Math.round((y2 - y1) * i / (float) steps);
            guiGraphics.fill(px, py, px + 1, py + 1, color);
        }
    }

    private void drawDashedHorizontal(GuiGraphics guiGraphics, int x, int y,
                                      double temperature, int color)
    {
        if (temperature < this.temperatureMin || temperature > this.temperatureMax)
        {
            return;
        }
        final int py = Mth.clamp(mapY(temperature, y), y, y + this.height - 1);
        for (int px = 0; px < this.width; px += 4)
        {
            guiGraphics.fill(x + px, py, x + Math.min(this.width, px + 2), py + 1, color);
        }
    }

    private void drawTrail(GuiGraphics guiGraphics, int x, int y, Collection<Point> trail)
    {
        final int size = trail.size();
        if (size == 0)
        {
            return;
        }

        int i = 0;
        for (Point point : trail)
        {
            final int px = mapX(point.carbon(), x);
            final int py = mapY(point.temperature(), y);
            if (px >= x && px < x + this.width && py >= y && py < y + this.height)
            {
                final int alpha = 0x25 + (int) ((i / (float) Math.max(1, size - 1)) * 0x70);
                guiGraphics.fill(px, py, px + 1, py + 1, (alpha << 24) | (TRAIL & 0x00FFFFFF));
            }
            i++;
        }
    }

    private void drawPoint(GuiGraphics guiGraphics, int x, int y,
                           float carbon, int temperature, double solidification,
                           double wroughtMin, double wroughtMax,
                           double steelMin, double steelMax)
    {
        final int px = Mth.clamp(mapX(carbon, x), x, x + this.width - 1);
        final int py = Mth.clamp(mapY(temperature, y), y, y + this.height - 1);

        final boolean inBand = (carbon >= wroughtMin && carbon <= wroughtMax)
            || (carbon >= steelMin && carbon <= steelMax);
        final int color = temperature < solidification
            ? 0xFFFF5050
            : inBand ? 0xFF90E080 : 0xFFFFE8A0;

        guiGraphics.fill(px - 2, py - 2, px + 3, py + 3, 0xFF000000);
        guiGraphics.fill(px - 1, py - 1, px + 2, py + 2, color);
    }

    private void drawLabels(GuiGraphics guiGraphics, Font font, int x, int y)
    {
        drawLabel(guiGraphics, font, "gui.vaporeora.bessemer_converter.phase.region.liquid.short",
            2.2, 1660, x, y, REGION_TEXT, false);
        drawLabel(guiGraphics, font, "gui.vaporeora.bessemer_converter.phase.region.liquid_austenite.short",
            0.75, 1435, x, y, REGION_TEXT, false);
        drawLabel(guiGraphics, font, "gui.vaporeora.bessemer_converter.phase.region.austenite.short",
            1.0, 1160, x, y, REGION_TEXT, false);
        drawLabel(guiGraphics, font, "gui.vaporeora.bessemer_converter.phase.region.austenite_cementite.short",
            1.8, 780, x, y, REGION_TEXT, false);
        drawLabel(guiGraphics, font, "gui.vaporeora.bessemer_converter.phase.region.liquid_cementite.short",
            4.95, 1200, x, y, REGION_TEXT, true);
    }

    private void drawLabel(GuiGraphics guiGraphics, Font font, String key,
                           double carbon, double temperature, int x, int y,
                           int color, boolean alignRight)
    {
        final Component text = Component.translatable(key);
        final int textWidth = font.width(text);
        int px = mapX(carbon, x);
        if (alignRight)
        {
            px -= textWidth;
        }
        px = Mth.clamp(px, x + 1, Math.max(x + 1, x + this.width - 1 - textWidth));
        final int py = Mth.clamp(mapY(temperature, y) - 4, y + 1,
            Math.max(y + 1, y + this.height - font.lineHeight - 1));

        guiGraphics.drawString(font, text, px, py, color, false);
    }

    private void drawAxes(GuiGraphics guiGraphics, Font font, int x, int y)
    {
        final int[] carbonValues = {0, 1, 2, 3, 4, 5};
        for (int value : carbonValues)
        {
            final String label = Integer.toString(value);
            final int textWidth = font.width(label);
            final int px = Mth.clamp(mapX(value, x) - textWidth / 2,
                x, Math.max(x, x + this.width - textWidth));
            guiGraphics.drawString(font, label, px, y + this.height + 1, AXIS_TEXT, false);
        }

        final int[] temperatureValues = {600, 900, 1200, 1500, 1700};
        for (int value : temperatureValues)
        {
            final String label = Integer.toString(value);
            final int py = mapY(value, y) - font.lineHeight / 2;
            guiGraphics.drawString(font, label, x - 2 - font.width(label),
                Mth.clamp(py, y, y + this.height - font.lineHeight), AXIS_TEXT, false);
        }
    }
}
