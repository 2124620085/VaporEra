package com.vaporeora.vaporeoramod.client;

import java.util.Locale;
import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankBlockEntity;
import com.vaporeora.vaporeoramod.content.agriculture.fertigation.FertigationTankMenu;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Fertigation tank display: fluid gauge plus a short status line. There are no
 * item slots; the tank is filled by right-clicking it with a bucket/container.
 */
public class FertigationTankScreen extends AbstractContainerScreen<FertigationTankMenu>
{
    private static final int TANK_X = 79;
    private static final int TANK_Y = 25;
    private static final int TANK_W = 18;
    private static final int TANK_H = 42;

    private final FluidTankWidget tank;

    public FertigationTankScreen(FertigationTankMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 4;
        this.tank = new FluidTankWidget(TANK_X, TANK_Y, TANK_W, TANK_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> new FluidStack(ModFluids.LIQUID_FERTILIZER_SOURCE.get(), menu.getFluidAmount()),
            menu::getCapacity,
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/fertigation_tank.png"),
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
        tank.render(guiGraphics, this.leftPos, this.topPos);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        final int x = 8;
        guiGraphics.drawString(this.font, this.title, x, 6, 0xFFE8D8A8, false);

        final Component amount = Component.translatable("gui.vaporeora.fertigation_tank.amount",
            this.menu.getFluidAmount(), this.menu.getCapacity());
        final Component status = Component.translatable(
            "gui.vaporeora.fertigation_tank.status." + this.menu.getStatus().name().toLowerCase(Locale.ROOT));
        final Component hint = Component.translatable("gui.vaporeora.fertigation_tank.hint");

        guiGraphics.pose().pushPose();
        guiGraphics.pose().scale(0.75f, 0.75f, 1f);
        guiGraphics.drawString(this.font, amount, Math.round(x / 0.75f), Math.round(74 / 0.75f), 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, status, Math.round(x / 0.75f), Math.round(88 / 0.75f),
            statusColor(this.menu.getStatus()), false);
        guiGraphics.drawString(this.font, hint, Math.round(x / 0.75f), Math.round(104 / 0.75f), 0xFFB8A98A, false);
        guiGraphics.pose().popPose();
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (this.tank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    private static int statusColor(FertigationTankBlockEntity.Status status)
    {
        return switch (status)
        {
            case READY -> 0xFF8AD06A;
            case NO_FLUID -> 0xFFE0C050;
            case NO_PIPE -> 0xFFD07050;
        };
    }
}
