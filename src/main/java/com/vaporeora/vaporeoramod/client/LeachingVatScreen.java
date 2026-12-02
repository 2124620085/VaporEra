package com.vaporeora.vaporeoramod.client;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.content.roasting.LeachingVatBlockEntity;
import com.vaporeora.vaporeoramod.content.roasting.LeachingVatMenu;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Leaching vat GUI: input and three outputs, a progress bar, and water /
 * molten zinc tank gauges.
 */
public class LeachingVatScreen extends AbstractContainerScreen<LeachingVatMenu>
{
    private static final int TANK_X = 15;
    private static final int TANK_Y = 26;
    private static final int TANK_W = 12;
    private static final int TANK_H = 40;
    private static final int ZINC_X = 159;
    private static final int PROGRESS_X = 63;
    private static final int PROGRESS_Y = 35;
    private static final int PROGRESS_W = 22;
    private static final int PROGRESS_H = 3;

    private final FluidTankWidget waterTank;
    private final FluidTankWidget zincTank;

    public LeachingVatScreen(LeachingVatMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
        this.inventoryLabelY = 72;
        this.waterTank = new FluidTankWidget(TANK_X, TANK_Y, TANK_W, TANK_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(Fluids.WATER, menu.getWater()),
            menu::getWaterCapacity,
            false);
        this.zincTank = new FluidTankWidget(ZINC_X, TANK_Y, TANK_W, TANK_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(LeachingVatBlockEntity.zincFluid(), menu.getZinc()),
            menu::getZincCapacity,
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/leaching_vat.png"),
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
        zincTank.render(guiGraphics, x, y);

        final int progress = Math.min(PROGRESS_W,
            menu.getProgress() * PROGRESS_W / Math.max(1, menu.getProcessTime()));
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + progress, y + PROGRESS_Y + PROGRESS_H,
            0xFFB86A2A);
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y, x + PROGRESS_X + progress, y + PROGRESS_Y + 1,
            0xFFE8A050);
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (waterTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        if (zincTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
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
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.leaching_vat.water"), 15, 14,
            0xFF9FC8E8, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.leaching_vat.zinc"), 159, 14,
            0xFFE0E0E8, false);
    }
}
