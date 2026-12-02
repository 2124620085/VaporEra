package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ColdTankMenu;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.ColdTankStatus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Cold tank panel: cold/ice water input, recovered normal water output, target
 * temperature buttons and status.
 */
public class ColdTankScreen extends AbstractContainerScreen<ColdTankMenu>
{
    private static final int INPUT_X = 98;
    private static final int INPUT_Y = 18;
    private static final int TANK_W = 12;
    private static final int TANK_H = 56;

    private static final int OUTPUT_X = 116;
    private static final int OUTPUT_Y = 18;

    private static final int BUFFER_X = 134;
    private static final int BUFFER_Y = 18;
    private static final int BUFFER_W = 20;
    private static final int BUFFER_H = 56;

    private static final int BUTTON_X = 8;
    private static final int BUTTON_Y = 62;
    private static final int BUTTON_W = 18;
    private static final int BUTTON_H = 18;
    private static final int BUTTON_GAP = 20;

    private final FluidTankWidget inputTank;
    private final FluidTankWidget outputTank;

    public ColdTankScreen(ColdTankMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 192;
        this.titleLabelY = 6;
        this.inventoryLabelY = 100;
        this.inputTank = new FluidTankWidget(INPUT_X, INPUT_Y, TANK_W, TANK_H,
            FluidTankWidget.Orientation.VERTICAL,
            menu::getInputFluid,
            menu::getInputCapacity,
            false);
        this.outputTank = new FluidTankWidget(OUTPUT_X, OUTPUT_Y, TANK_W, TANK_H,
            FluidTankWidget.Orientation.VERTICAL,
            menu::getOutputFluid,
            menu::getOutputCapacity,
            false);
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/cold_tank.png"),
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
        inputTank.render(guiGraphics, x, y);
        outputTank.render(guiGraphics, x, y);

        if (!this.menu.getStatus().animalMode())
        {
            final int buffer = this.menu.getColdBufferPermille() * BUFFER_H / 1000;
            guiGraphics.fill(x + BUFFER_X, y + BUFFER_Y + BUFFER_H - buffer,
                x + BUFFER_X + BUFFER_W, y + BUFFER_Y + BUFFER_H, 0xFF5FA8C8);
            guiGraphics.fill(x + BUFFER_X, y + BUFFER_Y + BUFFER_H - buffer,
                x + BUFFER_X + BUFFER_W, y + BUFFER_Y + BUFFER_H - buffer + 1, 0xFFB8E8F0);
        }

        final String[] labels = {"-10", "-1", "+1", "+10"};
        for (int i = 0; i < labels.length; i++)
        {
            final int bx = x + BUTTON_X + i * BUTTON_GAP;
            final int by = y + BUTTON_Y;
            final boolean hover = mouseX >= bx && mouseX < bx + BUTTON_W && mouseY >= by && mouseY < by + BUTTON_H;
            guiGraphics.fill(bx, by, bx + BUTTON_W, by + BUTTON_H, hover ? 0xFF6A6A6A : 0xFF4A4A4A);
            guiGraphics.fill(bx, by, bx + BUTTON_W, by + 1, 0xFF8A8A8A);
            guiGraphics.drawCenteredString(this.font, Component.literal(labels[i]),
                bx + BUTTON_W / 2, by + 5, 0xFFE8D8A8);
        }

        if (this.menu.isActive())
        {
            guiGraphics.fill(x + 160, y + 4, x + 164, y + 8, 0xFF8FD7F0);
            guiGraphics.fill(x + 161, y + 5, x + 163, y + 7, 0xFFD8F6FF);
        }
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (inputTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        if (outputTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        final int bx = this.leftPos + BUFFER_X;
        final int by = this.topPos + BUFFER_Y;
        if (!this.menu.getStatus().animalMode()
            && mouseX >= bx && mouseX < bx + BUFFER_W && mouseY >= by && mouseY < by + BUFFER_H)
        {
            guiGraphics.renderTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.cold_tank.buffer", this.menu.getColdBufferPermille() / 10),
                Component.translatable("gui.vaporeora.cold_tank.buffer.hint")
            ), java.util.Optional.empty(), mouseX, mouseY);
            return;
        }
        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (button == 0)
        {
            for (int i = 0; i < 4; i++)
            {
                final int bx = this.leftPos + BUTTON_X + i * BUTTON_GAP;
                final int by = this.topPos + BUTTON_Y;
                if (mouseX >= bx && mouseX < bx + BUTTON_W && mouseY >= by && mouseY < by + BUTTON_H)
                {
                    if (this.minecraft != null && this.minecraft.gameMode != null)
                    {
                        this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, i);
                    }
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
            0xFFB8A98A, false);

        final ColdTankStatus status = this.menu.getStatus();
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.cold_tank.target", this.menu.getTargetTemperature()),
            8, 42, 0xFFE8D8A8, false);
        if (status.animalMode())
        {
            guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.cold_tank.animal_mode"),
                8, 52, 0xFFB8A98A, false);
        }
        else
        {
            guiGraphics.drawString(this.font,
                Component.translatable("gui.vaporeora.cold_tank.current",
                    String.format("%.1f", this.menu.getCurrentGreenhouseTemperature())),
                8, 52, 0xFFB8A98A, false);
        }
        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(0.75f, 0.75f, 1f);
        guiGraphics.drawString(this.font, Component.translatable(status.translationKey()),
            Math.round(8 / 0.75f), Math.round(82 / 0.75f), statusColor(status), false);
        guiGraphics.pose().popPose();
    }

    private static int statusColor(ColdTankStatus status)
    {
        return switch (status)
        {
            case COOLING, ANIMAL_COOLING -> 0xFF8FD7F0;
            case CHARGING -> 0xFF6FA8C8;
            case IDLE_TARGET -> 0xFF8AD06A;
            case WAITING, ANIMAL_IDLE -> 0xFFB8A98A;
            case NO_FLUID, OUTPUT_FULL, NO_PORT, NO_CONTROLLER, DEVICE_INSIDE, INVALID_GREENHOUSE,
                ELECTRIC_GREENHOUSE, WRONG_MODE, ANIMAL_NEEDS_ICE, ANIMAL_OUTPUT_FULL -> 0xFFE06A50;
        };
    }
}
