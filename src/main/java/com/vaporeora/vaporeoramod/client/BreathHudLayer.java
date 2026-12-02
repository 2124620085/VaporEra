package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.breath.BreathEnvironment;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;

/**
 * Minimal breath readout shown only when the player is in bad air or carrying
 * a respirator. The vignette is deliberately subtle; it should warn without
 * making the deep caves unreadable.
 */
public final class BreathHudLayer implements LayeredDraw.Layer
{
    private static final int X = 6;
    private static final int Y = 6;
    private static final int WIDTH = 90;

    private static int lastOxygen = Integer.MIN_VALUE;
    private static int lastMax = Integer.MIN_VALUE;
    private static int lastRespiratorAir = Integer.MIN_VALUE;
    private static int lastRespiratorMax = Integer.MIN_VALUE;
    private static int lastEnvironment = Integer.MIN_VALUE;
    private static boolean lastFreshAir;
    private static long lastChangeMillis;

    public static void reset()
    {
        lastOxygen = Integer.MIN_VALUE;
        lastMax = Integer.MIN_VALUE;
        lastRespiratorAir = Integer.MIN_VALUE;
        lastRespiratorMax = Integer.MIN_VALUE;
        lastEnvironment = Integer.MIN_VALUE;
        lastFreshAir = false;
        lastChangeMillis = 0L;
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta)
    {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui)
        {
            return;
        }

        final int max = ClientBreathStatus.maxOxygen();
        if (max <= 0)
        {
            reset();
            return;
        }

        final int oxygen = ClientBreathStatus.oxygen();
        final BreathEnvironment environment = ClientBreathStatus.environment();
        final int respiratorAir = ClientBreathStatus.respiratorAir();
        final int respiratorMax = ClientBreathStatus.respiratorMax();
        final boolean freshAir = ClientBreathStatus.freshAir();
        final long now = Util.getMillis();

        final boolean changed = oxygen != lastOxygen
            || max != lastMax
            || respiratorAir != lastRespiratorAir
            || respiratorMax != lastRespiratorMax
            || environment.ordinal() != lastEnvironment
            || freshAir != lastFreshAir;
        if (changed)
        {
            lastOxygen = oxygen;
            lastMax = max;
            lastRespiratorAir = respiratorAir;
            lastRespiratorMax = respiratorMax;
            lastEnvironment = environment.ordinal();
            lastFreshAir = freshAir;
            lastChangeMillis = now;
        }

        final boolean relevant = environment != BreathEnvironment.SAFE
            || oxygen < max
            || respiratorMax > 0;
        if (!relevant)
        {
            return;
        }

        final int hideSeconds = Config.OXYGEN_HUD_HIDE_AFTER_SECONDS.get();
        final long hideAfter = hideSeconds <= 0 ? Long.MAX_VALUE : hideSeconds * 1000L;
        // Keep a suffocating player's readout on screen even if the value is
        // pinned at zero; everything else fades after the configured idle time.
        final boolean visible = changed
            || oxygen <= 0
            || now - lastChangeMillis < hideAfter;
        if (!visible)
        {
            return;
        }

        final int percent = Math.round(100.0F * oxygen / max);
        final boolean underwater = minecraft.player.isEyeInFluid(FluidTags.WATER);
        final int color = (freshAir || underwater) ? 0x66CCFF : environment.color();

        graphics.drawString(minecraft.font,
            Component.translatable("hud.vaporeora.breath", percent),
            X, Y, 0xFF000000 | color, true);

        graphics.fill(X - 1, Y + 10, X + WIDTH + 1, Y + 18, 0xCC000000);
        graphics.fill(X, Y + 11, X + WIDTH, Y + 17, 0xFF1A1A1A);
        final int fill = Math.round(WIDTH * (oxygen / (float) max));
        if (fill > 0)
        {
            graphics.fill(X, Y + 11, X + fill, Y + 17, 0xFF000000 | color);
        }

        if (respiratorMax > 0)
        {
            final int barWidth = 60;
            graphics.fill(X - 1, Y + 20, X + barWidth + 1, Y + 25, 0xAA000000);
            graphics.fill(X, Y + 21, X + barWidth, Y + 24, 0xFF102030);
            final int airFill = Math.round(barWidth * (respiratorAir / (float) respiratorMax));
            if (airFill > 0)
            {
                graphics.fill(X, Y + 21, X + airFill, Y + 24, 0xFF4FC3F7);
            }
        }
    }

    public static void renderVignette(GuiGraphics graphics, DeltaTracker delta)
    {
        if (!Config.OXYGEN_VIGNETTE_ENABLED.get())
        {
            return;
        }

        final int max = ClientBreathStatus.maxOxygen();
        if (max <= 0)
        {
            return;
        }

        final float percent = ClientBreathStatus.oxygen() / (float) max;
        if (percent >= 0.30F)
        {
            return;
        }

        final float strength = 1.0F - percent / 0.30F;
        final int alpha = Math.min(120, Math.round(110.0F * strength));
        final int argb = alpha << 24;
        final int width = graphics.guiWidth();
        final int height = graphics.guiHeight();

        graphics.fillGradient(0, 0, width, Math.round(height * 0.22F), argb, 0);
        graphics.fillGradient(0, Math.round(height * 0.78F), width, height, 0, argb);
        graphics.fillGradient(0, 0, Math.round(width * 0.18F), height, argb, 0);
        graphics.fillGradient(Math.round(width * 0.82F), 0, width, height, 0, argb);
    }
}
