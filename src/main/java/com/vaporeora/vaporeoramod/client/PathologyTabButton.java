package com.vaporeora.vaporeoramod.client;

import net.dries007.tfc.client.ClientHelpers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * A sixth tab-shaped button placed below TFC's five inventory tabs. Uses TFC's
 * tab frame texture and a small red medical cross as its icon, so it occupies
 * the same 24x22 column and does not spill over JEI's panel.
 */
public class PathologyTabButton extends Button
{
    private static final int TAB_WIDTH = 24;
    private static final int TAB_HEIGHT = 22;
    private static final int CROSS = 0xFFB03030;

    public PathologyTabButton(int x, int y)
    {
        super(x, y, TAB_WIDTH, TAB_HEIGHT,
            Component.translatable("screen.vaporeora.pathology.button"),
            button ->
            {
                final Minecraft minecraft = Minecraft.getInstance();
                if (minecraft.player != null)
                {
                    minecraft.player.closeContainer();
                }
                minecraft.setScreen(new PathologyScreen());
            },
            DEFAULT_NARRATION);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        final int frameU = isHoveredOrFocused() ? 24 : 0;
        graphics.blit(ClientHelpers.GUI_ICONS, getX(), getY(), 0, (float) frameU, 16F,
            TAB_WIDTH, TAB_HEIGHT, 256, 256);

        final int iconX = getX() + 6;
        final int iconY = getY() + 5;
        graphics.fill(iconX + 4, iconY, iconX + 8, iconY + 12, CROSS);
        graphics.fill(iconX, iconY + 4, iconX + 12, iconY + 8, CROSS);

        if (isHovered())
        {
            graphics.renderTooltip(Minecraft.getInstance().font,
                Component.translatable("screen.vaporeora.pathology.button"), mouseX, mouseY);
        }
    }
}
