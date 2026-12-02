package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.content.food.canning.RetortBlockEntity;
import com.vaporeora.vaporeoramod.content.food.canning.RetortMenu;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Retort GUI: nine can slots, water gauge, coarse heat bar, progress and two
 * controls (pressure mode / start-extract). No precise temperature is shown.
 */
public class RetortScreen extends AbstractContainerScreen<RetortMenu>
{
    private static final int BUTTON_X = 116;
    private static final int PRESSURE_Y = 16;
    private static final int ACTION_Y = 38;
    private static final int BUTTON_W = 52;
    private static final int BUTTON_H = 18;

    public RetortScreen(RetortMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 190;
        this.titleLabelY = 4;
        this.inventoryLabelY = 98;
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/retort.png"),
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

        // Water gauge.
        guiGraphics.fill(x + 85, y + 16, x + 99, y + 72, 0xFF241F1B);
        final int water = this.menu.getWaterAmount();
        final int capacity = this.menu.getWaterCapacity();
        final int waterHeight = capacity <= 0 ? 0 : Math.min(52, water * 52 / capacity);
        if (waterHeight > 0)
        {
            guiGraphics.fill(x + 87, y + 69 - waterHeight, x + 97, y + 69, 0xFF2A6FA8);
            guiGraphics.fill(x + 87, y + 69 - waterHeight, x + 89, y + 69, 0xFF5AA0D8);
        }

        // Heat bar scaled linearly from 0–200°C, same height as the water
        // gauge. No numeric temperature is drawn.
        guiGraphics.fill(x + 101, y + 16, x + 109, y + 72, 0xFF241F1B);
        final int heat = this.menu.getTemperatureValue();
        final int heatHeight = Math.min(52, heat * 52 / 200);
        if (heatHeight > 0)
        {
            guiGraphics.fill(x + 102, y + 69 - heatHeight, x + 108, y + 69, heatColor(heat));
        }

        // Progress bar.
        guiGraphics.fill(x + 25, y + 74, x + 81, y + 79, 0xFF241F1B);
        final int progress = Math.min(54, this.menu.getProgress() * 54 / this.menu.getMaxProgress());
        if (progress > 0)
        {
            guiGraphics.fill(x + 26, y + 75, x + 26 + progress, y + 78, 0xFFB86A2A);
            guiGraphics.fill(x + 26, y + 75, x + 26 + progress, y + 76, 0xFFE8A050);
        }

        // Pressure bar (0–100%).
        guiGraphics.fill(x + 25, y + 81, x + 81, y + 86, 0xFF241F1B);
        final int pressure = this.menu.getPressure();
        final int pressureWidth = Math.min(54, pressure * 54 / 100);
        if (pressureWidth > 0)
        {
            guiGraphics.fill(x + 26, y + 82, x + 26 + pressureWidth, y + 85, pressureColor(pressure));
            guiGraphics.fill(x + 26, y + 82, x + 26 + pressureWidth, y + 83, 0x80FFFFFF);
        }
        // 80% relief / warning marker.
        final int markerX = x + 26 + 54 * 80 / 100;
        guiGraphics.fill(markerX, y + 81, markerX + 1, y + 86, 0x80FFFFFF);

        drawButton(guiGraphics, x + BUTTON_X, y + PRESSURE_Y,
            Component.translatable(this.menu.isPressure()
                ? "gui.vaporeora.retort.pressure"
                : "gui.vaporeora.retort.water"));
        drawButton(guiGraphics, x + BUTTON_X, y + ACTION_Y,
            Component.translatable(this.menu.isFinished()
                ? "gui.vaporeora.retort.extract"
                : this.menu.isRunning()
                    ? "gui.vaporeora.retort.running_button"
                    : "gui.vaporeora.retort.start"));
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        final int lx = mouseX - this.leftPos;
        final int ly = mouseY - this.topPos;

        // Water gauge + its "水" label.
        if (lx >= 84 && lx <= 100 && ly >= 15 && ly <= 82)
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.retort.water_tooltip",
                    this.menu.getWaterAmount(), this.menu.getWaterCapacity())),
                mouseX, mouseY);
            return;
        }

        // Heat bar + its "热" label. Do not cover the pressure button at x=116.
        if ((lx >= 100 && lx <= 111 && ly >= 15 && ly <= 73)
            || (lx >= 114 && lx <= 125 && ly >= 73 && ly <= 83))
        {
            guiGraphics.renderComponentTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.retort.heat_tooltip",
                    heatName(this.menu.getTemperatureValue())),
                Component.translatable("gui.vaporeora.retort.heat_tooltip.hint")),
                mouseX, mouseY);
            return;
        }

        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static Component heatName(int temperature)
    {
        if (temperature >= 180)
        {
            return Component.translatable("gui.vaporeora.retort.heat.scorching")
                .withStyle(ChatFormatting.RED);
        }
        if (temperature >= 100)
        {
            return Component.translatable("gui.vaporeora.retort.heat.hot")
                .withStyle(ChatFormatting.GOLD);
        }
        if (temperature >= 50)
        {
            return Component.translatable("gui.vaporeora.retort.heat.warm")
                .withStyle(ChatFormatting.YELLOW);
        }
        return Component.translatable("gui.vaporeora.retort.heat.cold")
            .withStyle(ChatFormatting.GRAY);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.retort.can_count", this.menu.getCanCount(), 9),
            60, 4, 0xFFE8A050, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB8A98A, false);

        guiGraphics.drawString(this.font,
            Component.translatable(this.menu.getStatus().translationKey()),
            8, 90, 0xFFB8A98A, false);

        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.retort.water_label"),
            89, 74, 0xFF8FB8D8, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.retort.heat_label"),
            116, 74, 0xFFE08030, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.retort.pressure_label"),
            18, 80, 0xFFE8A050, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.retort.valve_label"),
            154, 78, 0xFFB8A98A, false);

        // TFC's sealed large vessel draws the standard slot highlight over
        // its locked slots. Mirror that so running/finished cans visibly
        // grey out while they are still on display.
        if (this.menu.isRunning() || this.menu.isFinished())
        {
            for (int i = 0; i < RetortBlockEntity.CAN_SLOTS; i++)
            {
                final Slot slot = this.menu.slots.get(i);
                net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
                    .renderSlotHighlight(guiGraphics, slot.x, slot.y, 1);
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (button == 0)
        {
            if (inButton(mouseX, mouseY, PRESSURE_Y))
            {
                sendButton(0);
                return true;
            }
            if (inButton(mouseX, mouseY, ACTION_Y))
            {
                sendButton(this.menu.isFinished() ? 2 : 1);
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** Menu buttons must be sent through the game mode to reach the server. */
    private void sendButton(int id)
    {
        if (this.minecraft != null && this.minecraft.gameMode != null)
        {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    private boolean inButton(double mouseX, double mouseY, int buttonY)
    {
        return mouseX >= this.leftPos + BUTTON_X
            && mouseX < this.leftPos + BUTTON_X + BUTTON_W
            && mouseY >= this.topPos + buttonY
            && mouseY < this.topPos + buttonY + BUTTON_H;
    }

    private void drawButton(GuiGraphics guiGraphics, int x, int y, Component label)
    {
        guiGraphics.fill(x, y, x + BUTTON_W, y + BUTTON_H, 0xFF3A332C);
        guiGraphics.fill(x, y, x + BUTTON_W, y + 1, 0xFFC08040);
        guiGraphics.fill(x, y, x + 1, y + BUTTON_H, 0xFFC08040);
        guiGraphics.fill(x + BUTTON_W - 1, y, x + BUTTON_W, y + BUTTON_H, 0xFF5A4020);
        guiGraphics.fill(x, y + BUTTON_H - 1, x + BUTTON_W, y + BUTTON_H, 0xFF5A4020);
        guiGraphics.drawString(this.font, label,
            x + (BUTTON_W - this.font.width(label)) / 2,
            y + (BUTTON_H - 8) / 2,
            0xFFE8D8A8, false);
    }

    private static int pressureColor(int pressure)
    {
        if (pressure < 60)
        {
            return 0xFF4A9A4A;
        }
        if (pressure < 85)
        {
            return 0xFFC8A030;
        }
        if (pressure < 95)
        {
            return 0xFFE07020;
        }
        return 0xFFD03030;
    }

    private static int heatColor(int temperature)
    {
        // 0–200°C process gauge: cold grey -> copper -> orange -> red.
        if (temperature < 50)
        {
            return 0xFF6A6A6A;
        }
        if (temperature < 100)
        {
            return 0xFF9A7A5A;
        }
        if (temperature < 121)
        {
            return 0xFFB06030;
        }
        if (temperature < 150)
        {
            return 0xFFFF8020;
        }
        if (temperature < 180)
        {
            return 0xFFFF5020;
        }
        return 0xFFFF3030;
    }
}
