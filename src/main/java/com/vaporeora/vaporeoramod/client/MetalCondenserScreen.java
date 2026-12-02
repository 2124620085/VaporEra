package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.client.gui.TemperatureBarWidget;
import com.vaporeora.vaporeoramod.content.casting.MetalCondenserMenu;
import com.vaporeora.vaporeoramod.content.casting.MetalCondenserStatus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Metal condenser panel: nine molds, nine output buffers, substrate slot,
 * status line and a start/stop button.
 */
public class MetalCondenserScreen extends AbstractContainerScreen<MetalCondenserMenu>
{
    private static final int BUTTON_X = 96;
    private static final int BUTTON_Y = 140;
    private static final int BUTTON_W = 64;
    private static final int BUTTON_H = 14;

    private static final int STATUS_X = 60;
    private static final int STATUS_Y = 6;

    private static final int TEMP_X = 118;
    private static final int TEMP_Y = 38;
    private static final int TEMP_W = 8;
    private static final int TEMP_H = 38;

    private static final int COOLANT_X = 95;
    private static final int COOLANT_OUT_X = 115;
    private static final int COOLANT_Y = 81;
    private static final int COOLANT_W = 12;
    private static final int COOLANT_H = 44;

    private final TemperatureBarWidget substrateBar;
    private final FluidTankWidget coolantInput;
    private final FluidTankWidget coolantOutput;

    public MetalCondenserScreen(MetalCondenserMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 244;
        this.titleLabelY = 6;
        this.inventoryLabelY = 157;
        this.substrateBar = new TemperatureBarWidget(TEMP_X, TEMP_Y, TEMP_W, TEMP_H,
            menu::getSubstrateTemperature, menu::getSubstrateMaxTemperature, true,
            0.2f, 0.5f, 0.8f);
        this.coolantInput = new FluidTankWidget(COOLANT_X, COOLANT_Y, COOLANT_W, COOLANT_H,
            FluidTankWidget.Orientation.VERTICAL,
            menu::getCoolantInputFluid, menu::getCoolantInputCapacity, false);
        this.coolantOutput = new FluidTankWidget(COOLANT_OUT_X, COOLANT_Y, COOLANT_W, COOLANT_H,
            FluidTankWidget.Orientation.VERTICAL,
            menu::getCoolantOutputFluid, menu::getCoolantOutputCapacity, false);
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/metal_condenser.png"),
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

        substrateBar.render(guiGraphics, x, y);
        coolantInput.render(guiGraphics, x, y);
        coolantOutput.render(guiGraphics, x, y);

        // Start/stop button.
        final int bx = x + BUTTON_X;
        final int by = y + BUTTON_Y;
        final boolean hover = mouseX >= bx && mouseX < bx + BUTTON_W
            && mouseY >= by && mouseY < by + BUTTON_H;
        guiGraphics.fill(bx, by, bx + BUTTON_W, by + BUTTON_H, hover ? 0xFF6A5A3A : 0xFF4A3A28);
        guiGraphics.fill(bx, by, bx + BUTTON_W, by + 1, 0xFFC49A5A);
        guiGraphics.drawCenteredString(this.font,
            Component.translatable(menu.isPouring()
                ? "gui.vaporeora.metal_condenser.stop"
                : "gui.vaporeora.metal_condenser.start"),
            bx + BUTTON_W / 2, by + 3, 0xFFE8D8A8);

        // Status light next to the title.
        final int color = statusColor(menu.getStatus());
        guiGraphics.fill(x + 162, y + 5, x + 168, y + 11, 0xFF2A2520);
        guiGraphics.fill(x + 163, y + 6, x + 167, y + 10, color);
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (coolantInput.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        if (coolantOutput.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        if (substrateBar.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos,
            mouseX, mouseY, List.of(
                Component.translatable("gui.vaporeora.metal_condenser.substrate.temperature",
                    menu.getSubstrateTemperature(), menu.getSubstrateMaxTemperature()),
                Component.translatable("gui.vaporeora.metal_condenser.substrate.multiplier",
                    menu.getSubstrateMultiplierPercent() / 100)
            )))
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

        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.metal_condenser.outputs"),
            20, 72, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.metal_condenser.substrate"),
            96, 26, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.metal_condenser.temperature"),
            TEMP_X, 26, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.metal_condenser.coolant"),
            COOLANT_X, 128, 0xFFB8A98A, false);

        final MetalCondenserStatus status = menu.getStatus();
        guiGraphics.drawString(this.font, Component.translatable(status.translationKey()),
            STATUS_X, STATUS_Y, statusColor(status), false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (button == 0)
        {
            final int bx = this.leftPos + BUTTON_X;
            final int by = this.topPos + BUTTON_Y;
            if (mouseX >= bx && mouseX < bx + BUTTON_W && mouseY >= by && mouseY < by + BUTTON_H)
            {
                if (this.minecraft != null && this.minecraft.gameMode != null)
                {
                    this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, 0);
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private static int statusColor(MetalCondenserStatus status)
    {
        return switch (status)
        {
            case POURING -> 0xFFFFC24A;
            case COOLING -> 0xFF5FA8C8;
            case MOLD_INCOMPLETE, SUBSTRATE_HOT -> 0xFFE0A040;
            case NO_CRUCIBLE, CRUCIBLE_NOT_MOLTEN, NO_MOLD, OUTPUT_FULL, NO_FLUID,
                 SUBSTRATE_MELTED, NO_COOLANT, COOLANT_OUTPUT_FULL -> 0xFFE05030;
            case IDLE -> 0xFFB8A98A;
        };
    }
}
