package com.vaporeora.vaporeoramod.client;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.content.hotblast.HotBlastStoveMenu;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Hot blast stove GUI. The valve is the only control; there is deliberately no
 * precise temperature readout. The metal in the melting trough is the
 * thermometer, using TFC's normal colour / state tooltip.
 */
public class HotBlastStoveScreen extends AbstractContainerScreen<HotBlastStoveMenu>
{
    private static final int KNOB_CX = 138;
    private static final int KNOB_CY = 29;
    private static final int KNOB_RADIUS = 11;

    public HotBlastStoveScreen(HotBlastStoveMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 4;
        this.inventoryLabelY = 72;
    }

    @Override
    public void startScreen()
    {
        // Background and components are set up in init().
    }

    @Override
    public void onTickScreen(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        // No per-frame component logic.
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/hot_blast_stove.png"),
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

        // Fuel burn bar under the fuel slot.
        guiGraphics.fill(x + 25, y + 40, x + 45, y + 44, 0xFF241F1B);
        final int burn = Math.min(20, this.menu.getBurnPermille() * 20 / 1000);
        if (burn > 0)
        {
            guiGraphics.fill(x + 26, y + 41, x + 26 + burn, y + 43, 0xFFB86A2A);
            guiGraphics.fill(x + 26, y + 41, x + 26 + burn, y + 42, 0xFFE8A050);
        }

        // Melting progress bar under the trough slot.
        guiGraphics.fill(x + 61, y + 40, x + 81, y + 44, 0xFF241F1B);
        final int melt = Math.min(20, this.menu.getMeltProgress() * 20 / this.menu.getMeltTime());
        if (melt > 0)
        {
            guiGraphics.fill(x + 62, y + 41, x + 62 + melt, y + 43, 0xFFB84A18);
            guiGraphics.fill(x + 62, y + 41, x + 62 + melt, y + 42, 0xFFE08030);
        }

        // Coarse heat border around the melting slot. No number, only the
        // same colour bands TFC uses for item heat.
        final int heat = this.menu.getMeltHeatOrdinal();
        if (heat >= 0)
        {
            drawBorder(guiGraphics, x + 60, y + 18, 20, 20, heatColor(heat));
        }

        // Valve knob.
        drawKnob(guiGraphics, x + KNOB_CX, y + KNOB_CY, this.menu.getValve(), this.menu.getValveMax());
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB8A98A, false);

        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.hot_blast_stove.fuel"),
            18, 46, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.hot_blast_stove.melting"),
            54, 46, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.hot_blast_stove.valve", this.menu.getValve(), this.menu.getValveMax()),
            120, 46, 0xFFE8A050, false);

        final Component status = Component.translatable(this.menu.isLit()
            ? (this.menu.getValve() > 0
                ? "gui.vaporeora.hot_blast_stove.status.lit"
                : "gui.vaporeora.hot_blast_stove.status.valve_closed")
            : "gui.vaporeora.hot_blast_stove.status.cold");
        guiGraphics.drawString(this.font, status, 8, 58, 0xFFB8A98A, false);

        if (this.menu.getAirTicks() > 0)
        {
            guiGraphics.drawString(this.font,
                Component.translatable("gui.vaporeora.hot_blast_stove.blast"),
                60, 58, 0xFFE08030, false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (isInKnob(mouseX, mouseY))
        {
            if (button == 0)
            {
                sendButton(mouseX < this.leftPos + KNOB_CX ? 0 : 1);
                return true;
            }
            if (button == 1)
            {
                sendButton(1);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        if (isInKnob(mouseX, mouseY))
        {
            if (scrollY != 0)
            {
                sendButton(scrollY > 0 ? 1 : 0);
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /**
     * Menu button clicks must go through the game mode, which sends
     * ServerboundContainerButtonClickPacket. Calling menu.clickMenuButton
     * directly only changes the client-side block entity and never reaches
     * the server.
     */
    private void sendButton(int id)
    {
        if (this.minecraft != null && this.minecraft.gameMode != null)
        {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    private boolean isInKnob(double mouseX, double mouseY)
    {
        // Include the "Valve x/20" label below the knob so the text is
        // clickable too, not just the round knob itself.
        return mouseX >= this.leftPos + 124
            && mouseX <= this.leftPos + 152
            && mouseY >= this.topPos + 16
            && mouseY <= this.topPos + 54;
    }

    private static void drawKnob(GuiGraphics guiGraphics, int cx, int cy, int valve, int max)
    {
        // Outer metal plate.
        for (int dy = -KNOB_RADIUS; dy <= KNOB_RADIUS; dy++)
        {
            final int half = (int) Math.sqrt(KNOB_RADIUS * KNOB_RADIUS - dy * dy);
            guiGraphics.fill(cx - half, cy + dy, cx + half, cy + dy + 1, 0xFF2E2822);
        }
        // Inner grip.
        for (int dy = -8; dy <= 8; dy++)
        {
            final int half = (int) Math.sqrt(64 - dy * dy);
            guiGraphics.fill(cx - half, cy + dy, cx + half, cy + dy + 1, 0xFF5A5044);
        }

        final double angle = Math.toRadians(135.0 + 270.0 * valve / Math.max(1, max));
        final int nx = cx + (int) Math.round(Math.cos(angle) * 7);
        final int ny = cy + (int) Math.round(Math.sin(angle) * 7);
        drawLine(guiGraphics, cx, cy, nx, ny, 0xFFE8A050);
        guiGraphics.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFE8A050);
    }

    private static void drawLine(GuiGraphics guiGraphics, int x0, int y0, int x1, int y1, int color)
    {
        int dx = Math.abs(x1 - x0);
        final int sx = x0 < x1 ? 1 : -1;
        int dy = -Math.abs(y1 - y0);
        final int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true)
        {
            guiGraphics.fill(x0, y0, x0 + 1, y0 + 1, color);
            if (x0 == x1 && y0 == y1)
            {
                break;
            }
            final int e2 = 2 * err;
            if (e2 >= dy)
            {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx)
            {
                err += dx;
                y0 += sy;
            }
        }
    }

    private static void drawBorder(GuiGraphics guiGraphics, int x, int y, int w, int h, int color)
    {
        guiGraphics.fill(x, y, x + w, y + 1, color);
        guiGraphics.fill(x, y + h - 1, x + w, y + h, color);
        guiGraphics.fill(x, y, x + 1, y + h, color);
        guiGraphics.fill(x + w - 1, y, x + w, y + h, color);
    }

    private static int heatColor(int ordinal)
    {
        return switch (ordinal)
        {
            case 3 -> 0xFF8B1A1A;  // faint red
            case 4 -> 0xFFB22222;  // dark red
            case 5 -> 0xFFFF3030;  // bright red
            case 6 -> 0xFFFFA500;  // orange
            case 7 -> 0xFFFFFF00;  // yellow
            case 8 -> 0xFFFFFFC0;  // yellow white
            case 9, 10 -> 0xFFFFFFFF; // white
            default -> 0xFFB0B0B0; // warming / hot / very hot
        };
    }
}
