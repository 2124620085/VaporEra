package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxMenu;
import com.vaporeora.vaporeoramod.content.agriculture.greenhouse.FireboxStatus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Firebox panel: fuel slot, water tank, heat buffer bar, target temperature
 * buttons and a burn bar.
 */
public class FireboxScreen extends AbstractContainerScreen<FireboxMenu>
{
    private static final int WATER_X = 98;
    private static final int WATER_Y = 18;
    private static final int WATER_W = 12;
    private static final int WATER_H = 56;

    private static final int HEAT_X = 116;
    private static final int HEAT_Y = 18;
    private static final int HEAT_W = 20;
    private static final int HEAT_H = 56;

    private static final int BUTTON_X = 8;
    private static final int BUTTON_Y = 62;
    private static final int BUTTON_W = 18;
    private static final int BUTTON_H = 18;
    private static final int BUTTON_GAP = 20;

    private static final int BURN_X = 8;
    private static final int BURN_Y = 90;
    private static final int BURN_W = 80;
    private static final int BURN_H = 5;

    private final FluidTankWidget waterTank;

    public FireboxScreen(FireboxMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 192;
        this.titleLabelY = 6;
        this.inventoryLabelY = 100;
        this.waterTank = new FluidTankWidget(WATER_X, WATER_Y, WATER_W, WATER_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(Fluids.WATER, menu.getWaterAmount()),
            menu::getWaterCapacity,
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/firebox.png"),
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

        waterTank.render(guiGraphics, x, y);

        // Heat buffer bar, filled from the bottom.
        final int heat = this.menu.getHeatPermille() * HEAT_H / 1000;
        guiGraphics.fill(x + HEAT_X, y + HEAT_Y + HEAT_H - heat,
            x + HEAT_X + HEAT_W, y + HEAT_Y + HEAT_H, 0xFFFF8A2A);
        guiGraphics.fill(x + HEAT_X, y + HEAT_Y + HEAT_H - heat,
            x + HEAT_X + HEAT_W, y + HEAT_Y + HEAT_H - heat + 1, 0xFFFFC24A);

        // Burn bar.
        final int burn = this.menu.getBurnPermille() * BURN_W / 1000;
        guiGraphics.fill(x + BURN_X, y + BURN_Y, x + BURN_X + burn, y + BURN_Y + BURN_H, 0xFFFFC24A);
        guiGraphics.fill(x + BURN_X, y + BURN_Y, x + BURN_X + burn, y + BURN_Y + 1, 0xFFFFF0A0);

        // Target temperature buttons.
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
        final int hx = this.leftPos + HEAT_X;
        final int hy = this.topPos + HEAT_Y;
        if (mouseX >= hx && mouseX < hx + HEAT_W && mouseY >= hy && mouseY < hy + HEAT_H)
        {
            guiGraphics.renderTooltip(this.font, List.of(
                Component.translatable("gui.vaporeora.firebox.heat", this.menu.getHeatPermille() / 10),
                Component.translatable("gui.vaporeora.firebox.heat.hint")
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

        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.firebox.target", this.menu.getTargetTemperature()),
            8, 42, 0xFFE8D8A8, false);
        final FireboxStatus status = this.menu.getStatus();
        guiGraphics.drawString(this.font, status.animalMode() ? Component.translatable("gui.vaporeora.firebox.animal_mode")
            : Component.translatable("gui.vaporeora.firebox.current", String.format("%.1f", this.menu.getCurrentGreenhouseTemperature())),
            8, 52, 0xFFB8A98A, false);

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(0.75f, 0.75f, 1f);
        guiGraphics.drawString(this.font, Component.translatable(status.translationKey()),
            Math.round(8 / 0.75f), Math.round(82 / 0.75f), statusColor(status), false);
        guiGraphics.pose().popPose();
    }

    private static int statusColor(FireboxStatus status)
    {
        return switch (status)
        {
            case HEATING, ANIMAL_HEATING -> 0xFFE0A050;
            case CHARGING -> 0xFFE0C050;
            case IDLE_TARGET -> 0xFF8AD06A;
            case NO_FUEL, NO_WATER, NO_PORT, NO_CONTROLLER, INVALID_GREENHOUSE, ELECTRIC_GREENHOUSE, WRONG_MODE,
                DEVICE_INSIDE, ANIMAL_NO_FUEL, ANIMAL_NO_WATER -> 0xFFE06A50;
            case WAITING -> 0xFFB8A98A;
        };
    }
}
