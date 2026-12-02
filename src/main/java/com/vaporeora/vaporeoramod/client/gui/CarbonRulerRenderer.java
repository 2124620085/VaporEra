package com.vaporeora.vaporeoramod.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

public final class CarbonRulerRenderer
{
    private static final double MAX_CARBON = 1.5;
    private static final String[] TICKS = {"0", "0.5", "1", "1.5"};
    private static final int BORDER = 0xFF5A5048;
    private static final int AXIS_TEXT = 0xFFB8A98A;
    private static final int WROUGHT = 0xFFB8E8A0;
    private static final int STEEL = 0xFFF0D080;

    private CarbonRulerRenderer()
    {
    }

    public static void render(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                              double carbon, boolean hasBatch, double wroughtMin, double wroughtMax,
                              double steelMin, double steelMax)
    {
        final int right = x + width;
        final int bottom = y + height;
        final int bandTop = bottom - 7;
        graphics.fill(x - 1, y - 1, right + 1, bottom + 1, BORDER);
        graphics.fill(x, y, right, bottom, 0xFF14110F);
        graphics.fill(x, bandTop, right, bottom, 0xFF30281F);

        for (int tick = 0; tick < TICKS.length; tick++)
        {
            final int tickX = mapCarbon(tick * 0.5, x, width);
            final int textWidth = font.width(TICKS[tick]);
            graphics.fill(tickX, bottom - 3, tickX + 1, bottom, AXIS_TEXT);
            graphics.drawString(font, TICKS[tick],
                Mth.clamp(tickX - textWidth / 2, x, right - textWidth), bottom + 1, AXIS_TEXT, false);
        }

        drawBand(graphics, x, width, bandTop, bottom, wroughtMin, wroughtMax, WROUGHT);
        drawBand(graphics, x, width, bandTop, bottom, steelMin, steelMax, STEEL);

        if (!hasBatch)
        {
            return;
        }
        if (carbon < 0 || carbon > MAX_CARBON)
        {
            final Component caption = Component.translatable("gui.vaporeora.bessemer_converter.phase.ruler.outside");
            final Component label = carbon < 0
                ? Component.literal("← ").append(caption)
                : Component.empty().append(caption).append(" →");
            graphics.drawString(font, label, x + (width - font.width(label)) / 2, y + 1, AXIS_TEXT, false);
            return;
        }

        final int marker = mapCarbon(carbon, x, width);
        final int color = carbon >= wroughtMin && carbon <= wroughtMax ? WROUGHT
            : carbon >= steelMin && carbon <= steelMax ? STEEL : 0xFFFFF4DC;
        graphics.fill(marker, bandTop - 1, marker + 1, bottom, color);
        for (int radius = 3; radius >= 0; radius--)
        {
            final int row = bandTop - 2 - radius;
            graphics.fill(Math.max(x, marker - radius), row, Math.min(right, marker + radius + 1), row + 1, color);
        }
    }

    private static void drawBand(GuiGraphics graphics, int x, int width, int top, int bottom,
                                 double min, double max, int color)
    {
        if (min > MAX_CARBON || max < 0 || min > max)
        {
            return;
        }
        final int left = mapCarbon(Math.max(0, min), x, width);
        final int right = mapCarbon(Math.min(MAX_CARBON, max), x, width) + 1;
        graphics.fill(left, top, right, bottom, (color & 0x00FFFFFF) | 0x40000000);
        graphics.renderOutline(left, top, right - left, bottom - top, color);
    }

    private static int mapCarbon(double carbon, int x, int width)
    {
        return x + (int) Math.round(carbon / MAX_CARBON * (width - 1));
    }
}
