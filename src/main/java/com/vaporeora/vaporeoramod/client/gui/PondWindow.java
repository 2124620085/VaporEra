package com.vaporeora.vaporeoramod.client.gui;

import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondMenu;
import net.minecraft.client.gui.GuiGraphics;

/** Local 160 x 60 pixel cross-section of the pond. */
public final class PondWindow
{
    private PondWindow() {}

    public static void draw(GuiGraphics g, AlgaePondMenu menu, double time)
    {
        final boolean algae = menu.hasCulture() && !menu.isFish();
        final int density = menu.isBasic() ? menu.population() : menu.mat();
        g.fillGradient(0, 0, 160, 60, 0xFF19252B, 0xFF66503A);
        if (menu.showsQuality())
        {
            final int tint = menu.waterTint();
            final int water = tint == 0 ? 0xFF25677A : tint;
            g.fillGradient(0, 5, 160, 60, water, 0xFF0D222A);
            g.fill(0, 5, 160, 6, tint == 0 ? 0xFF81C7B9 : 0xAAFFF6DD);
            for (int i = 0; i < 12; i++)
            {
                int x = (int) ((i * 37 + time * 0.18) % 148);
                int y = 6 + i % 4 * 2;
                g.fill(x, y, x + 4 + i % 9, y + 1, tint == 0 ? 0x608EDBD0 : 0x65FFF6DD);
                int bubble = 51 - (int) ((time * 0.32 + i * 17) % 42);
                g.renderOutline(x + 4, bubble, 3, 3, 0x6190D7DC);
            }
            if (algae && !menu.needsAsh())
            {
                for (int i = 0; i < 4 + density / 5; i++)
                {
                    int x = 6 + i * 43 % 146 + (int) (3 * Math.sin(time * 0.04 + i));
                    int y = 5 + i % 3 + (int) Math.round(Math.sin(time * 0.08 + i));
                    g.fill(x - 3, y, x + 5, y + 2, 0xFF659940);
                    g.fill(x, y - 2, x + 4, y, 0xFFC5DE74);
                    g.fill(x - 2, y - 1, x, y, 0xFF9BCB59);
                    for (int j = 0; j < 3 + i % 5; j++)
                    {
                        int root = x + (int) (2 * Math.sin(time * 0.06 + j * 0.6 + i));
                        g.fill(root, y + 2 + j * 2, root + 2, y + 4 + j * 2, 0xFF79AC64);
                    }
                }
            }
            if (menu.isFish())
            {
                for (int i = 0; i < Math.min(8, menu.fishCount()); i++)
                {
                    final double angle = i * 2.4 + time * (0.011 + 0.002 * (i % 3));
                    int x = 80 + (int) (64 * Math.sin(angle));
                    int y = 30 + (int) (12 * Math.cos(angle + i * 0.8));
                    g.pose().pushPose();
                    g.pose().translate(x, y, 0);
                    float size = menu.nursery() ? 0.55f : 1f;
                    g.pose().scale(size, size, 1);
                    fish(g, time + i * 7, i % 2 == 0, Math.cos(angle) < 0 ? -1 : 1);
                    g.pose().popPose();
                }
            }
            g.fill(0, 6, 160, 59, (menu.turbidity() << 24) | 0x957544);
        }
        for (int i = 0; i < 32; i++)
        {
            int y = 55 - i * 7 % 4 - Math.min(4, menu.mudLayers());
            g.fill(i * 5, y, i * 5 + 5, 60, 0xFF49392F);
            g.fill(i * 5, y, i * 5 + 4, y + 2, i % 3 == 0 ? 0xFFAB8154 : 0xFF795C43);
        }
    }

    private static void fish(GuiGraphics g, double time, boolean gold, int facing)
    {
        int fin = gold ? 0xFFE48A48 : 0xFF469FA9;
        int tail = (int) Math.round(2 * Math.sin(time * 0.45));
        g.fill(-10 * facing, tail - 4, -8 * facing, tail + 4, fin);
        g.fill(-8 * facing, tail / 2 - 2, -5 * facing, tail / 2 + 2, fin);
        g.fill(-3 * facing, -5, 2 * facing, -3, fin);
        g.fill(-6 * facing, -2, 8 * facing, 2, fin);
        g.fill(-4 * facing, -3, 6 * facing, 3, gold ? 0xFFF7BD65 : 0xFF8AD4C8);
        g.fill(-3 * facing, 2, 5 * facing, 3, 0xFFFFEAC1);
        g.fill(-2 * facing, 0, 1 * facing, 2, fin);
        g.fill(4 * facing, -2, 6 * facing, 0, 0xFF16252B);
    }
}
