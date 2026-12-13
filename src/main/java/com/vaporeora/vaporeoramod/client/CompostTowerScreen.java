package com.vaporeora.vaporeoramod.client;

import java.util.ArrayList;
import java.util.List;

import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostCrisis;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerMenu;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

public final class CompostTowerScreen extends AbstractContainerScreen<CompostTowerMenu>
{
    private static final String LABEL = "gui.vaporeora.compost_tower.";
    private static final int TEXT = 0xFFEBDDC2;
    private static final int MUTED = 0xFFBDAB92;
    private static final int COPPER = 0xFFB67B50;
    private static final int GREEN = 0xFF8DB665;
    private static final int SLOT_EDGE = 0xFF675242;
    private static final int TEMP_X = 173;
    private static final int TEMP_Y = 34;
    private static final int TEMP_BOTTOM = 84;
    private static final int TURN_ANIMATION_TICKS = 22;
    private final FluidTankWidget water;
    private Button start;
    private Button firebox;
    private Button spray;
    private int lastTurn = -1;
    private int turnAnimation;

    public CompostTowerScreen(CompostTowerMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title);
        imageWidth = CompostTowerMenu.PANEL_WIDTH;
        imageHeight = CompostTowerMenu.PANEL_HEIGHT;
        titleLabelX = 14;
        titleLabelY = 8;
        inventoryLabelX = CompostTowerMenu.PLAYER_X;
        inventoryLabelY = CompostTowerMenu.PLAYER_LABEL_Y;
        water = new FluidTankWidget(220, 34, 8, 50, FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(Fluids.WATER, menu.waterAmount()), menu::waterCapacity, false);
    }

    @Override
    protected void init()
    {
        super.init();
        start = addControl(13, 45, "start", CompostTowerMenu.START);
        firebox = addControl(61, 52, "firebox", CompostTowerMenu.FIREBOX);
        spray = addControl(116, 43, "spray", CompostTowerMenu.SPRAY);
        updateButtons();
    }

    private Button addControl(int x, int width, String key, int id)
    {
        return addRenderableWidget(new BrassButton(leftPos + x, topPos + 104, width, label(key), button -> {
            if (minecraft.gameMode != null)
            {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            }
        }));
    }

    @Override
    protected void containerTick()
    {
        super.containerTick();
        if (turnAnimation > 0)
        {
            turnAnimation--;
        }
        final int sequence = menu.turnSequence();
        if (lastTurn >= 0 && sequence != lastTurn)
        {
            turnAnimation = TURN_ANIMATION_TICKS;
        }
        lastTurn = sequence;
    }

    private boolean running()
    {
        return switch (menu.status())
        {
            case FERMENTING, TEMPERATURE_PAUSED -> true;
            default -> false;
        };
    }

    private void updateButtons()
    {
        start.active = menu.canStart();
        firebox.active = running();
        spray.active = running();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        updateButtons();
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltips(graphics, mouseX, mouseY);
    }

    private void renderTooltips(GuiGraphics graphics, int mouseX, int mouseY)
    {
        final int x = mouseX - leftPos;
        final int y = mouseY - topPos;
        final CompostCrisis crisis = menu.visibleCrisis();
        if (inside(x, y, 168, 30, 184, 89))
        {
            final int trend = menu.temperatureTrend();
            final List<Component> lines = new ArrayList<>();
            lines.add(label("temperature_readout", menu.temperature()));
            lines.add(label("temperature_band", menu.temperatureMinimum(), menu.temperatureMaximum()));
            if (running()) lines.add(label("trend", trend > 0 ? "+" + trend : Integer.toString(trend)));
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
        else if (inside(x, y, 216, 30, 231, 89))
        {
            graphics.renderTooltip(font, label("water_readout", menu.waterAmount(), menu.waterCapacity()), mouseX, mouseY);
        }
        else if (inside(x, y, 206, 6, 230, 19))
        {
            graphics.renderComponentTooltip(font, menu.powerTooltip(), mouseX, mouseY);
        }
        else if (inside(x, y, 169, 90, 229, 116))
        {
            graphics.renderTooltip(font, y < 103 ? label("wetness_readout", menu.moisture())
                : label("firmness_readout", menu.compaction()), mouseX, mouseY);
        }
        else if (inside(x, y, 87, 51, 160, 62))
        {
            final List<Component> lines = new ArrayList<>();
            lines.add(label("output_preview"));
            for (ItemStack stack : menu.outputPreview())
            {
                lines.add(menu.currentOutput() > 0
                    ? label("output_product", stack.getHoverName(), stack.getCount())
                    : stack.getHoverName());
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
        else if (crisis != null && inside(x, y, 10, 122, 230, 144))
        {
            final List<Component> lines = new ArrayList<>();
            lines.add(crisis.tip());
            if (menu.warningSeconds() == 0 && !isThermal(crisis))
            {
                lines.add(label("crisis.band", menu.crisisLower(), menu.crisisUpper(), rangeLabel()));
            }
            graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
        }
        else
        {
            renderTooltip(graphics, mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
    {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        graphics.fill(2, 3, imageWidth + 2, imageHeight + 3, 0x80000000);
        graphics.fill(0, 0, imageWidth, imageHeight, 0xFF171510);
        graphics.fillGradient(2, 2, imageWidth - 2, imageHeight - 2, 0xFF433B32, 0xFF2B2824);
        graphics.renderOutline(2, 2, imageWidth - 4, imageHeight - 4, SLOT_EDGE);
        graphics.fill(8, 19, 232, 20, COPPER);
        recess(graphics, 9, 22, 163, 120);
        recess(graphics, 166, 22, 231, 120);
        recess(graphics, 34, 155, 206, 232);
        rivet(graphics, 5, 7);
        rivet(graphics, 233, 7);
        rivet(graphics, 5, 228);
        rivet(graphics, 233, 228);
        for (Slot slot : menu.slots)
        {
            recess(graphics, slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17);
            graphics.fillGradient(slot.x, slot.y, slot.x + 16, slot.y + 16, 0xFF20201D, 0xFF353027);
            graphics.fill(slot.x, slot.y + 15, slot.x + 16, slot.y + 16, 0xFF585045);
        }
        drawProgress(graphics);
        drawThermometer(graphics);
        recess(graphics, 218, 32, 230, 86);
        drawChamber(graphics, partialTick);
        meter(graphics, 203, 97, 24, menu.moisture(), 0xFF73AEC0);
        final int packed = menu.compaction();
        final int packedColor = packed >= 90 ? 0xFFE28B6A : packed >= 70 ? 0xFFE0BC6A : 0xFFB78957;
        meter(graphics, 203, 110, 24, packed, packedColor);
        drawAlertPanel(graphics);
        graphics.pose().popPose();
        water.render(graphics, leftPos, topPos);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        graphics.drawString(font, title, titleLabelX, titleLabelY, TEXT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, MUTED, false);
        graphics.drawString(font, label("bed"), 14, 23, TEXT, false);
        final Component ratio = label("ratio_compact", menu.greens(), menu.browns());
        graphics.drawString(font, ratio, 158 - font.width(ratio), 23, MUTED, false);
        graphics.drawString(font, label("raw"), 14, 53, TEXT, false);
        graphics.drawString(font, menu.currentOutput() > 0 ? label("output_running", menu.currentOutput()) : label("output"),
            88, 53, TEXT, false);
        graphics.drawString(font, Component.translatable(menu.status().translationKey()), 38, 86, TEXT, false);
        final String percent = menu.progressPercent() + "%";
        graphics.drawString(font, percent, 158 - font.width(percent), 86, MUTED, false);
        graphics.drawString(font, label("wetness"), 171, 92, MUTED, false);
        graphics.drawString(font, label("firmness"), 171, 105, MUTED, false);
        graphics.drawString(font, label("shaft_label"), 207, 8, MUTED, false);
        lamp(graphics, 225, 9, menu.powered(), GREEN);
        drawAlertText(graphics);
    }

    private void drawThermometer(GuiGraphics graphics)
    {
        recess(graphics, TEMP_X - 2, TEMP_Y - 2, TEMP_X + 9, TEMP_BOTTOM + 2);
        final int low = menu.temperatureMinimum();
        final int high = menu.temperatureMaximum();
        final int scaleMin = Math.min(-20, low - 10);
        final int scaleMax = Math.max(100, high + 10);
        final int safeTop = temperatureY(high, scaleMin, scaleMax);
        final int safeBottom = temperatureY(low, scaleMin, scaleMax);
        graphics.fill(TEMP_X + 7, safeTop, TEMP_X + 8, safeBottom + 1, 0xFF73945B);
        for (int y = TEMP_Y; y < TEMP_BOTTOM; y += 7)
        {
            graphics.fill(TEMP_X + 5, y, TEMP_X + 7, y + 1, 0xFF625849);
        }
        if (running() || menu.status() == CompostTowerStatus.OUTPUT_FULL)
        {
            final int temp = menu.temperature();
            final int y = temperatureY(temp, scaleMin, scaleMax);
            final int color = temp < low ? 0xFF7EC3E7 : temp > high ? 0xFFF2875B : 0xFFF3BF75;
            graphics.fill(TEMP_X + 2, y, TEMP_X + 4, TEMP_BOTTOM, 0xFF925942);
            graphics.fill(TEMP_X, y - 1, TEMP_X + 6, y + 2, color);
            graphics.fill(TEMP_X + 1, y - 1, TEMP_X + 5, y, 0xFFFFE2AF);
        }
    }

    private static int temperatureY(int temperature, int min, int max)
    {
        return TEMP_BOTTOM - 1 - (TEMP_BOTTOM - TEMP_Y - 1) * (Mth.clamp(temperature, min, max) - min) / (max - min);
    }

    private void drawChamber(GuiGraphics graphics, float partialTick)
    {
        recess(graphics, 185, 29, 216, 87);
        graphics.fillGradient(187, 31, 214, 85, 0xFF353B32, 0xFF171C17);
        graphics.fill(188, 32, 189, 66, 0xFF566153);
        graphics.fill(212, 34, 213, 76, 0xFF333D35);
        final boolean fermenting = menu.status() == CompostTowerStatus.FERMENTING;
        final boolean filled = running() || menu.status() == CompostTowerStatus.OUTPUT_FULL;
        final float tick = (minecraft.level == null ? 0 : minecraft.level.getGameTime() % 3600) + partialTick;
        final int lift = turnAnimation == 0 ? 0
            : Math.round(8 * Mth.sin((TURN_ANIMATION_TICKS - turnAnimation + partialTick) * Mth.PI / TURN_ANIMATION_TICKS));
        if (filled)
        {
            final int pile = 66 + Mth.clamp(menu.compaction(), 0, 100) / 14;
            graphics.fill(189, pile + 7, 212, 83, 0xFF4F3424);
            for (int i = 0; i < 7; i++)
            {
                final int x = 190 + i * 3;
                final int y = pile + Math.abs(i - 3) - ((i % 3) + 1) * lift / 3;
                graphics.fill(x, y, x + 3, pile + 8, i % 3 == 0 ? 0xFF927047 : 0xFF745038);
                graphics.fill(x, y, x + 2, y + 1, i % 2 == 0 ? 0xFF9A9860 : 0xFFB78B5F);
                if (lift > 0)
                {
                    graphics.fill(x + 1, y - 3, x + 2, y - 2, 0xFFC69961);
                }
            }
            if (fermenting)
            {
                for (int i = 0; i < 5; i++)
                {
                    final int rise = ((int) (tick * 0.55f) + 7 * i) % 27;
                    final int x = 192 + (i * 7 + rise / 5) % 17;
                    final int y = pile - 2 - rise;
                    final int color = (Math.min(155, (27 - rise) * 8) << 24) | 0xCCD4A0;
                    graphics.fill(x, y, x + 2, y + 2, color);
                }
            }
        }
        graphics.fill(189, 82, 212, 85, 0xFF312720);
        for (int x = 191; x <= 209; x += 3)
        {
            graphics.fill(x, 83, x + 1, 84, menu.fireboxEnabled() ? 0xFFFF9556 : SLOT_EDGE);
        }
        if (menu.sprayEnabled())
        {
            for (int i = 0; i < 4; i++)
            {
                final int y = 35 + ((int) tick * 2 + 7 * i) % 25;
                graphics.fill(191 + 5 * i, y, 192 + 5 * i, y + 3, 0xFF7CBBCD);
            }
        }
    }

    private void drawProgress(GuiGraphics graphics)
    {
        meter(graphics, 38, 100, 120, menu.progressPercent(), GREEN);
    }

    private void drawAlertPanel(GuiGraphics graphics)
    {
        if (menu.visibleCrisis() != null)
        {
            final int edge = menu.warningSeconds() > 0 ? 0xFFD8A458 : menu.crisisInRange() ? GREEN : 0xFFE28B6A;
            graphics.fillGradient(9, 122, 231, 144, 0xFF37281F, 0xFF261D19);
            graphics.renderOutline(9, 122, 222, 22, SLOT_EDGE);
            graphics.fill(9, 122, 11, 144, edge);
            if (menu.warningSeconds() == 0)
            {
                final int percent = menu.tolerancePercent();
                final int color = percent <= 25 ? 0xFFE28B6A : percent <= 50 ? 0xFFD8A458 : GREEN;
                meter(graphics, 139, 138, 86, percent, color);
            }
        }
        else
        {
            graphics.fill(9, 144, 231, 145, SLOT_EDGE);
        }
    }

    private void drawAlertText(GuiGraphics graphics)
    {
        final CompostCrisis crisis = menu.visibleCrisis();
        if (crisis == null)
        {
            graphics.drawString(font, label(menu.powered() ? "power_auto" : "turn"), 14, 129, MUTED, false);
            return;
        }
        final int warning = menu.warningSeconds();
        graphics.drawString(font, label(warning > 0 ? "crisis.warning" : "crisis.impact",
            crisis.label(), warning > 0 ? warning : menu.toleranceSeconds()), 15, 124, TEXT, false);
        final Component second = warning > 0 ? label("crisis.hover_tip") : rangeLabel();
        graphics.drawString(font, second, 15, 134, warning > 0 ? MUTED : menu.crisisInRange() ? GREEN : 0xFFE28B6A, false);
    }

    private Component rangeLabel()
    {
        return label(menu.crisisInRange() ? "crisis.safe" : "crisis.unsafe");
    }

    private static boolean isThermal(CompostCrisis crisis)
    {
        return crisis == CompostCrisis.COLD_SNAP || crisis == CompostCrisis.HEAT_WAVE;
    }

    private static void recess(GuiGraphics graphics, int x, int y, int right, int bottom)
    {
        graphics.fill(x, y, right, bottom, 0xFF211E1A);
        graphics.renderOutline(x, y, right - x, bottom - y, SLOT_EDGE);
        graphics.fill(x + 1, y + 1, right - 1, y + 2, 0xFF171612);
    }

    private static void meter(GuiGraphics graphics, int x, int y, int width, int value, int color)
    {
        graphics.fill(x, y - 3, x + width, y + 3, 0xFF131310);
        graphics.renderOutline(x, y - 3, width, 6, SLOT_EDGE);
        final int fill = (width - 2) * Mth.clamp(value, 0, 100) / 100;
        graphics.fill(x + 1, y - 2, x + 1 + fill, y + 2, color);
    }

    private static void rivet(GuiGraphics graphics, int x, int y)
    {
        graphics.fill(x, y, x + 2, y + 2, 0xFF89684D);
        graphics.fill(x, y, x + 1, y + 1, 0xFFD1A779);
    }

    private static void lamp(GuiGraphics graphics, int x, int y, boolean on, int color)
    {
        graphics.fill(x - 1, y - 1, x + 4, y + 4, 0xFF1B1814);
        graphics.fill(x, y, x + 3, y + 3, on ? color : 0xFF62564A);
    }

    private static boolean inside(int x, int y, int left, int top, int right, int bottom)
    {
        return x >= left && x < right && y >= top && y < bottom;
    }

    private static Component label(String key, Object... arguments)
    {
        return Component.translatable(LABEL + key, arguments);
    }

    private final class BrassButton extends Button
    {
        BrassButton(int x, int y, int width, Component label, OnPress action)
        {
            super(x, y, width, 15, label, action, DEFAULT_NARRATION);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
        {
            final int x = getX();
            final int y = getY();
            final boolean highlighted = active && isHoveredOrFocused();
            graphics.fillGradient(x, y, x + width, y + height, highlighted ? 0xFF745138 : 0xFF4A3B2D, 0xFF31271F);
            graphics.renderOutline(x, y, width, height, highlighted ? 0xFFD3A473 : SLOT_EDGE);
            final boolean hasLamp = this == firebox || this == spray;
            final int lampSpace = hasLamp ? 7 : 0;
            graphics.drawCenteredString(font, getMessage(), x + (width - lampSpace) / 2, y + 4, active ? TEXT : 0xFFA3937E);
            if (hasLamp)
            {
                final boolean lit = this == firebox ? menu.fireboxEnabled() : menu.sprayEnabled();
                lamp(graphics, x + width - 7, y + 6, lit, this == firebox ? 0xFFE79351 : 0xFF7EBCD0);
            }
        }
    }
}
