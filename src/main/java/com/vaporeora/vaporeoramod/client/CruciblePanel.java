package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.vaporeora.vaporeoramod.content.crucible.LargeCrucibleBlockEntity;
import net.dries007.tfc.common.component.heat.Heat;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

final class CruciblePanel
{
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath("vaporeora", "textures/gui/large_crucible.png");
    private static final ResourceLocation GAUGE = ResourceLocation.fromNamespaceAndPath("tfc", "textures/gui/crucible.png");

    private static final ResourceLocation IRON = ResourceLocation.fromNamespaceAndPath("tfc", "textures/block/metal/block/cast_iron.png");
    private static final ResourceLocation SMOOTH = ResourceLocation.fromNamespaceAndPath("tfc", "textures/block/metal/smooth/cast_iron.png");

    static void draw(GuiGraphics g, int x, int y, int temperature, int amount, boolean liquid)
    {
        // Standalone block textures repeat every 16 GUI pixels. Keep their origins aligned.
        g.blit(IRON, x, y, 0, 0, 310, 184, 16, 16);
        g.blit(SMOOTH, x + 27, y + 24, 11, 8, 162, 54, 16, 16);
        g.blit(SMOOTH, x + 27, y + 103, 11, 7, 162, 54, 16, 16);
        g.blit(SMOOTH, x + 27, y + 161, 11, 1, 162, 18, 16, 16);
        g.blit(SMOOTH, x + 195, y + 22, 3, 6, 106, 132, 16, 16);
        g.blit(SMOOTH, x + 197, y + 159, 5, 15, 18, 18, 16, 16);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(PANEL, x, y, 0, 0, 310, 184, 310, 184);
        RenderSystem.disableBlend();
        int marker = Math.clamp(Heat.scaleTemperatureForGui(temperature), 0, 51);
        g.fillGradient(x + 12, y + 78 - marker, x + 17, y + 79, 0xffffd277, 0xffad361b);
        g.blit(GAUGE, x + 7, y + 76 - marker, 176, 0, 15, 5);

        double time = Util.getMillis() / 1000.0;
        double heat = Math.clamp((temperature - 350) / 1350.0, 0, 1);
        double pulse = heat * (0.89 + 0.07 * Math.sin(4 * time) + 0.04 * Math.sin(11 * time));
        if (heat > 0)
        {
            for (int i = 17; i < 185; i += 9)
            {
                int alpha = (int)(pulse * (210 + 45 * Math.sin(i * 0.2 - time * 3)));
                g.fillGradient(x + i, y + 85, x + i + 6, y + 90, alpha << 24 | 0xff5010, alpha << 24 | 0xffda65);
            }
        }
        // Draw vertical strips bounded by the circular window. Keep the upper half for the readout.
        int cx = x + 248, cy = y + 56;
        double fraction = Math.clamp((double)amount / LargeCrucibleBlockEntity.VISUAL_CAPACITY, 0, 1);
        for (int i = -25; i <= 25; i++)
        {
            int radius = (int)Math.sqrt(625 - i * i);
            int left = cx + i;
            if (heat > 0) g.fillGradient(left, cy - radius, left + 1, cy + radius + 1, 0x00ef4112, (int)(pulse * 220) << 24 | 0xff5010);
            if (amount <= 0) continue;
            double wave = liquid ? Math.sin(i * .21 + time) + Math.sin(i * .41 - time * 2) : 0;
            int surface = (int)Math.round(21 - 20 * fraction + wave);
            if (surface > radius) continue;
            int top = liquid ? 0xffffdc68 : 0xff827369;
            int bottom = liquid ? 0xffce3811 : 0xff373c40;
            g.fillGradient(left, cy + surface, left + 1, cy + radius + 1, top, bottom);
            if (liquid) g.fill(left, cy + surface, left + 1, cy + surface + 1, 0xfffff9b0);
        }
        for (int i = 0; i < (int)(heat * 19); i++)
        {
            double phase = (time * (.3 + i % 4 * .07) + i * .618) % 1;
            int dx = i * 17 % 35 - 17 + (int)(Math.sin(time * 3 + i) * 2);
            int dy = 3 - (int)(phase * 27);
            if (dx * dx + dy * dy < 576)
                g.fill(cx + dx, cy + dy, cx + dx + 1, cy + dy + 2, (int)(255 * (1 - phase)) << 24 | 0xffd079);
        }
    }
}
