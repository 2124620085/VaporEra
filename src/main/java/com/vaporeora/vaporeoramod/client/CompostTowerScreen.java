package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.client.gui.TemperatureBarWidget;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerMenu;
import com.vaporeora.vaporeoramod.content.agriculture.compost.CompostTowerStatus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Compost tower panel: slot grid, batch progress, temperature and water
 * gauges, and a short status line. The status text is the main feedback; the
 * gauges are secondary.
 */
public class CompostTowerScreen extends AbstractContainerScreen<CompostTowerMenu>
{
    private static final int PROGRESS_X = 108;
    private static final int PROGRESS_Y = 21;
    private static final int PROGRESS_W = 20;
    private static final int PROGRESS_H = 5;

    // Vertical water tank on the right side of the item slots.
    private static final int WATER_X = 154;
    private static final int WATER_Y = 18;
    private static final int WATER_W = 12;
    private static final int WATER_H = 56;

    // TFC-crucible-style thermometer on the left side.
    private static final int TEMP_X = 9;
    private static final int TEMP_Y = 21;
    private static final int TEMP_W = 8;
    private static final int TEMP_H = 49;

    private final FluidTankWidget waterTank;
    private final TemperatureBarWidget temperatureBar;

    public CompostTowerScreen(CompostTowerMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 186;
        this.titleLabelY = 4;
        // The inventory label sits inside the player-inventory panel, two
        // pixels above the first slot row (the vanilla 72/84 relationship).
        this.inventoryLabelY = 92;
        this.waterTank = new FluidTankWidget(WATER_X, WATER_Y, WATER_W, WATER_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(Fluids.WATER, menu.getWaterAmount()),
            menu::getWaterCapacity,
            false);
        this.temperatureBar = new TemperatureBarWidget(TEMP_X, TEMP_Y, TEMP_W, TEMP_H,
            menu::getTemperature, 100, true);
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/compost_tower.png"),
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

        // Batch progress.
        final int progress = this.menu.getProgressPermille() * PROGRESS_W / 1000;
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + progress,
            y + PROGRESS_Y + PROGRESS_H, 0xFF8AB04A);
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + progress,
            y + PROGRESS_Y + 1, 0xFFC8E080);

        waterTank.render(guiGraphics, x, y);
        temperatureBar.render(guiGraphics, x, y);

        // Lit indicator in the header, right of the title.
        if (this.menu.isLit())
        {
            guiGraphics.fill(x + 160, y + 4, x + 164, y + 8, 0xFFFFC24A);
            guiGraphics.fill(x + 161, y + 5, x + 163, y + 7, 0xFFFF7A1A);
        }
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (waterTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        final int temperature = this.menu.getTemperature();
        final List<Component> temperatureTooltip = List.of(
            Component.translatable("gui.vaporeora.compost_tower.temperature", temperature),
            Component.translatable("gui.vaporeora.compost_tower.temperature.range"));
        if (temperatureBar.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos,
            mouseX, mouseY, temperatureTooltip))
        {
            return;
        }
        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
            0xFFB8A98A, false);

        final CompostTowerStatus status = this.menu.getStatus();
        // Status lines can be long in both languages; draw them at 75% so they
        // stay inside the 160 px machine area.
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(0.75f, 0.75f, 1f);
        guiGraphics.drawString(this.font, Component.translatable(status.translationKey()),
            Math.round(8 / 0.75f), Math.round(78 / 0.75f), statusColor(status), false);
        final int ratRisk = this.menu.getRatRiskPermille();
        if (ratRisk > 0)
        {
            // Draw the risk meter on its own line above the status so long
            // status strings in either language cannot overlap it.
            final Component risk = Component.translatable("gui.vaporeora.compost_tower.rat_risk",
                Math.round(ratRisk / 10f));
            guiGraphics.drawString(this.font, risk,
                Math.round(24 / 0.75f), Math.round(64 / 0.75f), ratRiskColor(ratRisk), false);
        }
        guiGraphics.pose().popPose();
    }

    private static int ratRiskColor(int permille)
    {
        if (permille >= 700)
        {
            return 0xFFD05040;
        }
        if (permille >= 400)
        {
            return 0xFFE0A040;
        }
        return 0xFFC8B060;
    }

    private static int statusColor(CompostTowerStatus status)
    {
        return switch (status)
        {
            case FERMENTING -> 0xFF8AD06A;
            case HEATING -> 0xFFE0B050;
            case IDLE -> 0xFFB8A98A;
            case NEED_TURN -> 0xFFE0C050;
            default -> 0xFFD06050;
        };
    }
}
