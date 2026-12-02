package com.vaporeora.vaporeoramod.client;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerMenu;
import com.vaporeora.vaporeoramod.content.hammer.MechanicalHammerStatus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Text-free machine panel: hammer/fuel/flux slots, a fuel burn strip, a
 * temperature gauge, a progress bar and a coloured status light.
 */
public class MechanicalHammerScreen extends AbstractContainerScreen<MechanicalHammerMenu>
{
    private static final int PROGRESS_X = 26;
    private static final int PROGRESS_Y = 46;
    private static final int PROGRESS_W = 70;
    private static final int PROGRESS_H = 7;

    private static final int TEMP_X = 132;
    private static final int TEMP_Y = 18;
    private static final int TEMP_W = 12;
    private static final int TEMP_H = 56;

    public MechanicalHammerScreen(MechanicalHammerMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
    }

    @Override
    public void startScreen()
    {
    }

    @Override
    public void onTickScreen(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
    }

    @Override
    protected void init()
    {
        super.init();

        final TextureBackground background = new TextureBackground(
            this.leftPos,
            this.topPos,
            this.imageWidth,
            this.imageHeight,
            new Texture(
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/mechanical_hammer.png"),
                0, 0, this.imageWidth, this.imageHeight
            )
        );
        setBackground(background);
        background.startRenderable();
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        final int x = this.leftPos;
        final int y = this.topPos;

        // Firebox indicator over the header flame icon.
        if (this.menu.isLit())
        {
            guiGraphics.fill(x + 66, y + 4, x + 70, y + 8, 0xFFFFC24A);
            guiGraphics.fill(x + 67, y + 5, x + 69, y + 7, 0xFFFF7A1A);
        }
        else
        {
            guiGraphics.fill(x + 66, y + 4, x + 70, y + 8, 0xFF3A3A3A);
        }

        // Fuel burn strip below the fuel slot.
        final int burn = Math.min(this.menu.getBurnTicks(), this.menu.getBurnDuration());
        final int burnWidth = burn * 18 / this.menu.getBurnDuration();
        if (burnWidth > 0)
        {
            guiGraphics.fill(x + 62, y + 42, x + 62 + burnWidth, y + 45, 0xFFE07A20);
            guiGraphics.fill(x + 62, y + 42, x + 62 + burnWidth, y + 43, 0xFFFFC060);
        }

        // Progress bar.
        final int progress = Math.min(this.menu.getProgress(), this.menu.getProgressMax());
        final int progressWidth = progress * PROGRESS_W / this.menu.getProgressMax();
        if (progressWidth > 0)
        {
            guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + progressWidth,
                y + PROGRESS_Y + PROGRESS_H, 0xFFB86A2A);
            guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + progressWidth,
                y + PROGRESS_Y + 1, 0xFFE8A050);
        }

        // Temperature gauge, blue (cold) to orange (hot).
        final float heat = Math.min(1f, this.menu.getTemperature() / 1500f);
        final int tempHeight = Math.round(heat * TEMP_H);
        if (tempHeight > 0)
        {
            final int color = lerpColor(0xFF4A90D9, 0xFFFF6A1A, heat);
            guiGraphics.fill(x + TEMP_X, y + TEMP_Y + TEMP_H - tempHeight,
                x + TEMP_X + TEMP_W, y + TEMP_Y + TEMP_H, color);
            guiGraphics.fill(x + TEMP_X, y + TEMP_Y + TEMP_H - tempHeight,
                x + TEMP_X + TEMP_W, y + TEMP_Y + TEMP_H - tempHeight + 1, 0xFFFFE0A0);
        }

        // Status light.
        final int statusColor = statusColor(this.menu.getStatus());
        guiGraphics.fill(x + 151, y + 45, x + 161, y + 55, 0xFF24211E);
        guiGraphics.fill(x + 152, y + 46, x + 160, y + 54, statusColor);
        guiGraphics.fill(x + 153, y + 47, x + 159, y + 48, brighten(statusColor));
        guiGraphics.fill(x + 153, y + 47, x + 154, y + 53, brighten(statusColor));
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        // Intentionally empty: the machine uses icons and colours only.
    }

    private static int statusColor(MechanicalHammerStatus status)
    {
        return switch (status)
        {
            case WELDING, FORGING -> 0xFF46C85A;
            case HEATING -> 0xFFE0A020;
            case NO_POWER, WRONG_ROTATION, NO_ANVIL, NO_RECIPE, ANVIL_TIER_TOO_LOW, TOO_COLD,
                 NO_FUEL, NO_FLUX, NO_HAMMER, UNLIT, OUTPUT_FULL, SELECT_RECIPE -> 0xFFD04030;
            default -> 0xFF6A6660;
        };
    }

    private static int brighten(int color)
    {
        final int r = Math.min(255, ((color >> 16) & 0xFF) + 60);
        final int g = Math.min(255, ((color >> 8) & 0xFF) + 60);
        final int b = Math.min(255, (color & 0xFF) + 60);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int lerpColor(int from, int to, float t)
    {
        final int a = 0xFF;
        final int fr = (from >> 16) & 0xFF;
        final int fg = (from >> 8) & 0xFF;
        final int fb = from & 0xFF;
        final int tr = (to >> 16) & 0xFF;
        final int tg = (to >> 8) & 0xFF;
        final int tb = to & 0xFF;
        final int r = Math.round(fr + (tr - fr) * t);
        final int g = Math.round(fg + (tg - fg) * t);
        final int b = Math.round(fb + (tb - fb) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
