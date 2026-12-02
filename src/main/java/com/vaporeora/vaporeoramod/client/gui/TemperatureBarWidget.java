package com.vaporeora.vaporeoramod.client.gui;

import java.util.List;
import java.util.function.IntSupplier;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * TFC-crucible-style vertical thermometer. It draws a dark tube, a darker fill
 * up to the current temperature, and a bright 5 px marker at the top of the
 * fill, matching the moving indicator used by the TFC crucible screen.
 *
 * <p>The scale is supplied by the machine, not by TFC's 0..max-visible heat
 * scale, so a compost tower's 20-60°C range is actually readable.</p>
 */
public final class TemperatureBarWidget
{
    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final IntSupplier temperature;
    private final IntSupplier maxTemperature;
    private final float blueFraction;
    private final float greenFraction;
    private final float orangeFraction;
    private final boolean drawFrame;

    public TemperatureBarWidget(int x, int y, int width, int height,
        IntSupplier temperature, int maxTemperature, boolean drawFrame)
    {
        this(x, y, width, height, temperature, () -> maxTemperature, drawFrame, 0.4f, 0.55f, 0.65f);
    }

    public TemperatureBarWidget(int x, int y, int width, int height,
        IntSupplier temperature, IntSupplier maxTemperature, boolean drawFrame,
        float blueFraction, float greenFraction, float orangeFraction)
    {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.temperature = temperature;
        this.maxTemperature = maxTemperature;
        this.blueFraction = blueFraction;
        this.greenFraction = greenFraction;
        this.orangeFraction = orangeFraction;
        this.drawFrame = drawFrame;
    }

    public void render(GuiGraphics graphics, int left, int top)
    {
        final int sx = left + x;
        final int sy = top + y;

        if (drawFrame)
        {
            graphics.fill(sx - 2, sy - 2, sx + width + 2, sy + height + 2, 0xFF2A2520);
            graphics.fill(sx - 1, sy - 1, sx + width + 1, sy + height + 1, 0xFF8A6A3A);
            graphics.fill(sx, sy, sx + width, sy + height, 0xFF1A1613);
        }

        final int max = Math.max(1, maxTemperature.getAsInt());
        final int temp = Math.max(0, Math.min(max, temperature.getAsInt()));
        final int fill = Math.round(height * temp / (float) max);
        if (fill <= 0)
        {
            return;
        }

        final int color = color(temp, max);
        final int topY = sy + height - fill;
        graphics.fill(sx, topY, sx + width, sy + height, darken(color));
        graphics.fill(sx, topY, sx + width, Math.min(sy + height, topY + 5), color);
        graphics.fill(sx, topY, sx + width, topY + 1, brighten(color));
    }

    public boolean renderTooltip(GuiGraphics graphics, Font font, int left, int top,
        int mouseX, int mouseY, List<Component> tooltip)
    {
        final int sx = left + x;
        final int sy = top + y;
        if (mouseX < sx - 2 || mouseX >= sx + width + 2 || mouseY < sy - 2 || mouseY >= sy + height + 2)
        {
            return false;
        }
        graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        return true;
    }

    private int color(int temp, int max)
    {
        if (temp < max * blueFraction)
        {
            return 0xFF4A9BE8;
        }
        if (temp < max * greenFraction)
        {
            return 0xFF6AC06A;
        }
        if (temp < max * orangeFraction)
        {
            return 0xFFE0A040;
        }
        return 0xFFE05030;
    }

    private static int brighten(int color)
    {
        final int a = (color >>> 24) & 0xFF;
        final int r = Math.min(255, ((color >> 16) & 0xFF) + 40);
        final int g = Math.min(255, ((color >> 8) & 0xFF) + 40);
        final int b = Math.min(255, (color & 0xFF) + 40);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int darken(int color)
    {
        final int a = (color >>> 24) & 0xFF;
        final int r = Math.max(0, ((color >> 16) & 0xFF) - 30);
        final int g = Math.max(0, ((color >> 8) & 0xFF) - 30);
        final int b = Math.max(0, (color & 0xFF) - 30);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
