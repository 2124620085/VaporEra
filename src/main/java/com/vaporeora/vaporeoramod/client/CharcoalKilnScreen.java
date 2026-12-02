package com.vaporeora.vaporeoramod.client;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.content.charcoal.CharcoalKilnMenu;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Charcoal kiln GUI: 3x3 log slots, vertical product slots, a progress track,
 * a vertical tar gauge and two lines of status text.
 */
public class CharcoalKilnScreen extends AbstractContainerScreen<CharcoalKilnMenu>
{
    private static final int PROGRESS_WIDTH = 17;
    private static final int TAR_X = 153;
    private static final int TAR_Y = 21;
    private static final int TAR_W = 10;
    private static final int TAR_H = 53;

    private final FluidTankWidget tarTank;

    public CharcoalKilnScreen(CharcoalKilnMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 192;
        this.titleLabelY = 4;
        this.inventoryLabelY = 96;
        this.tarTank = new FluidTankWidget(TAR_X, TAR_Y, TAR_W, TAR_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(ModFluids.TAR_SOURCE.get(), menu.getTarBuffer()),
            menu::getTarCapacity,
            false);
    }

    @Override
    public void startScreen()
    {
        // Background and components are set up in init() so they follow leftPos/topPos.
    }

    @Override
    public void onTickScreen(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        // No per-frame component logic needed.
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/charcoal_kiln.png"),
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
        final int max = this.menu.getProgressMax();
        final int progress = Math.min(this.menu.getProgress(), max);
        final int progressWidth = Math.min(PROGRESS_WIDTH, progress * PROGRESS_WIDTH / max);

        // Copper progress fill inside the track at x=101..117, y=40..46.
        guiGraphics.fill(x + 101, y + 40, x + 101 + progressWidth, y + 47, 0xFFB86A2A);
        guiGraphics.fill(x + 101, y + 40, x + 101 + progressWidth, y + 41, 0xFFE8A050);

        tarTank.render(guiGraphics, x, y);

        final Component status;
        if (this.menu.getStructureMissing() > 0)
        {
            status = Component.translatable("gui.vaporeora.charcoal_kiln.status.missing",
                this.menu.getStructureMissing());
        }
        else if (this.menu.isLit())
        {
            status = Component.translatable("gui.vaporeora.charcoal_kiln.status.burning",
                this.menu.getRemainingSeconds());
        }
        else if (this.menu.isDone() && this.menu.hasProducts())
        {
            status = Component.translatable("gui.vaporeora.charcoal_kiln.status.done");
        }
        else
        {
            status = Component.translatable("gui.vaporeora.charcoal_kiln.status.idle",
                this.menu.getLogCount(), this.menu.getCapacity());
        }

        final int statusColor = this.menu.getStructureMissing() > 0 ? 0xFFFFAA00 : 0xFFD8C8A8;
        guiGraphics.drawString(this.font, status, x + 8, y + 76, statusColor, false);

        final Component tarLine = Component.translatable("gui.vaporeora.charcoal_kiln.tar_line",
            this.menu.getTarBuffer(), this.menu.getTarCapacity());
        guiGraphics.drawString(this.font, tarLine, x + 8, y + 86,
            this.menu.isBlocked() ? 0xFFFF5555 : 0xFFB8A98A, false);

        if (this.menu.isBlocked())
        {
            final Component blocked = Component.translatable("gui.vaporeora.charcoal_kiln.blocked");
            guiGraphics.drawString(this.font, blocked,
                x + 8 + this.font.width(tarLine) + 6, y + 86, 0xFFFF5555, false);
        }
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (tarTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.charcoal_kiln.title"),
            this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle,
            this.inventoryLabelX, this.inventoryLabelY, 0xFFB8A98A, false);

        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.charcoal_kiln.input"), 44, 4, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.charcoal_kiln.output"), 124, 4, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font,
            Component.translatable("gui.vaporeora.charcoal_kiln.tar"), 148, 4, 0xFFB8A98A, false);
    }
}
