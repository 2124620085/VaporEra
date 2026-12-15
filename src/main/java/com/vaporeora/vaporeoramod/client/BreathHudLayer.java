package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.content.breath.BreathEnvironment;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;

/**
 * Minimal breath readout shown only when the player is in bad air or carrying
 * a respirator.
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
        intensity = 0;
        phase = 0;
        lastFrame = 0;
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

    private static long lastFrame;
    private static float intensity;
    private static double phase;
    private static final int SEGMENTS = 80;
    private static final float[] COS = new float[SEGMENTS];
    private static final float[] SIN = new float[SEGMENTS];
    static
    {
        for (int i = 0; i < SEGMENTS; i++)
        {
            double angle = 2 * Math.PI * i / SEGMENTS;
            COS[i] = (float) Math.cos(angle);
            SIN[i] = (float) Math.sin(angle);
        }
    }

    public static void renderVignette(GuiGraphics graphics, DeltaTracker delta)
    {
        final Minecraft mc = Minecraft.getInstance();
        if (!Config.OXYGEN_VIGNETTE_ENABLED.get() || ClientBreathStatus.maxOxygen() <= 0
            || mc.player == null || !mc.player.isAlive())
        {
            intensity = 0;
            lastFrame = 0;
            return;
        }
        final long now = Util.getMillis();
        final double elapsed = mc.isPaused() ? 0 : Math.min(100, now - lastFrame) / 1000.0;
        lastFrame = now;
        final float target = Math.max(0, 1 - ClientBreathStatus.percent() / 0.4F);
        intensity += (target - intensity) * (float) (1 - Math.exp(-elapsed * 5));
        if (intensity < 0.002F) return;

        final float critical = Math.max(0, 2 * intensity - 1);
        phase += elapsed * (2.2 + 2.4 * critical);
        final float pulse = critical * (float) Math.sin(phase);
        final float inner = 0.84F - 0.69F * intensity + 0.025F * pulse;
        final float opacity = 0.97F * intensity;
        final float x = graphics.guiWidth() * 0.5F;
        final float y = graphics.guiHeight() * 0.5F;
        final var pose = graphics.pose().last().pose();
        final VertexConsumer vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        // Interpolate alpha across concentric ellipses. The last ring covers all four corners.
        float radius = inner;
        int alpha = 0;
        for (int ring = 1; ring <= 13; ring++)
        {
            float t = Math.min(1, ring / 12F);
            float outer = ring == 13 ? 1.45F : inner + 0.56F * t;
            int next = Math.round(255 * opacity * t * t * (3 - 2 * t));
            for (int i = 0; i < SEGMENTS; i++)
            {
                int j = (i + 1) % SEGMENTS;
                vertices.addVertex(pose, x + x * radius * COS[i], y + y * radius * SIN[i], 0).setColor(0, 0, 0, alpha);
                vertices.addVertex(pose, x + x * radius * COS[j], y + y * radius * SIN[j], 0).setColor(0, 0, 0, alpha);
                vertices.addVertex(pose, x + x * outer * COS[j], y + y * outer * SIN[j], 0).setColor(0, 0, 0, next);
                vertices.addVertex(pose, x + x * outer * COS[i], y + y * outer * SIN[i], 0).setColor(0, 0, 0, next);
            }
            radius = outer;
            alpha = next;
        }
        graphics.flush();
    }
}
