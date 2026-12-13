package com.vaporeora.vaporeoramod.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

/** Relative output under uninterrupted logistic growth. Mud rate equals population. */
public final class LogisticChartRenderer
{
    public static final int GREEN = 0xFF82D7AF;
    public static final int GOLD = 0xFFFFD26D;
    public static final int COPPER = 0xFFEB9866;
    private static final int WIDTH = 246;
    private static final int HEIGHT = 46;
    private static final int TEXT = 0xFFC2BAA8;
    private final int[] population = new int[WIDTH + 1];
    private final int[] mats = new int[WIDTH + 1];
    private final int days;
    private final int peak;

    public LogisticChartRenderer(double growth, double inoculum)
    {
        final double initial = Mth.clamp(inoculum, 0.001, 0.5);
        final double midpoint = Math.log((1 - initial) / initial);
        days = Math.max(4, 4 * (int) Math.ceil((midpoint + Math.log(99)) / (4 * growth)));
        peak = (int) Math.round(WIDTH * midpoint / (growth * days));
        for (int i = 0; i <= WIDTH; i++)
        {
            double value = 1 / (1 + Math.exp(midpoint - growth * days * i / WIDTH));
            population[i] = (int) Math.round(value * 100);
            mats[i] = (int) Math.round(400 * value * (1 - value));
        }
    }

    private int y(int value)
    {
        return HEIGHT - Math.round(value * HEIGHT / 100f);
    }

    public void render(GuiGraphics g, Font font, int current, double age, int hover)
    {
        for (int i = 0; i <= 4; i++)
        {
            int x = i * WIDTH / 4;
            g.fill(x, 0, x + 1, HEIGHT + 1, 0xFF35403C);
            g.fill(0, i * HEIGHT / 4, WIDTH, i * HEIGHT / 4 + 1, 0xFF35403C);
            String day = Integer.toString(i * days / 4);
            g.drawString(font, day, x - font.width(day) / 2, HEIGHT + 4, TEXT, false);
        }
        for (int percent = 0; percent <= 100; percent += 50)
        {
            String label = percent + "%";
            g.drawString(font, label, -font.width(label) - 3, y(percent) - 4, TEXT, false);
        }
        for (int i = 0; i <= WIDTH; i++)
        {
            int level = y(population[i]);
            if (level < HEIGHT) g.fill(i, level, i + 1, HEIGHT, 0x553DAF88);
            int previous = Math.max(0, i - 1);
            g.fill(i, level, i + 1, y(population[previous]) + 1, COPPER);
            int a = y(mats[i]);
            int b = y(mats[previous]);
            g.fill(i, Math.min(a, b), i + 1, Math.max(a, b) + 1, GOLD);
        }
        for (int j = 3; j < HEIGHT; j += 4) g.fill(peak, j, peak + 1, j + 2, 0x99FFD26D);
        dot(g, peak, 0, GOLD);
        if (current > 0)
        {
            int now = (int) Math.round(WIDTH * Math.min(1, age / days));
            g.fill(now, 0, now + 1, HEIGHT, 0x80FFFFFF);
            dot(g, now, y(current), 0xFFFFFFFF);
        }
        if (hover >= 0 && hover <= WIDTH)
        {
            g.fill(hover, 0, hover + 1, HEIGHT, 0x99FFFFFF);
            dot(g, hover, y(mats[hover]), GOLD);
            dot(g, hover, y(population[hover]), GREEN);
        }
    }

    private void dot(GuiGraphics g, int x, int y, int color)
    {
        g.fill(x - 2, y - 2, x + 3, y + 3, 0xFF101C1C);
        g.fill(x - 1, y - 1, x + 2, y + 2, color);
    }

    public Component readout(int x)
    {
        return Component.translatable("gui.vaporeora.algae_pond.chart.sample",
            String.format(Locale.ROOT, "%.1f", (double) x * days / WIDTH), population[x], mats[x]);
    }
}
