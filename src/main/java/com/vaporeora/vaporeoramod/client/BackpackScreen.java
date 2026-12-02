package com.vaporeora.vaporeoramod.client;

import java.util.List;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.client.gui.FluidTankWidget;
import com.vaporeora.vaporeoramod.client.gui.FluidTooltip;
import com.vaporeora.vaporeoramod.content.qol.backpack.BackpackMenu;
import com.vaporeora.vaporeoramod.content.qol.container.BackpackContents;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;

/**
 * 3x3 backpack screen: tool, fluid, and seven general slots.
 */
public class BackpackScreen extends AbstractContainerScreen<BackpackMenu>
{
    private static final int FLUID_TANK_X = 90;
    private static final int FLUID_TANK_Y = 24;
    private static final int FLUID_TANK_W = 20;
    private static final int FLUID_TANK_H = 48;

    private final FluidTankWidget fluidTank;

    public BackpackScreen(BackpackMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 6;
        this.inventoryLabelY = 74;
        this.fluidTank = new FluidTankWidget(FLUID_TANK_X, FLUID_TANK_Y, FLUID_TANK_W, FLUID_TANK_H,
            FluidTankWidget.Orientation.VERTICAL,
            () -> {
                final IFluidHandlerItem handler = fluidHandler();
                return handler == null ? FluidStack.EMPTY : handler.getFluidInTank(0);
            },
            () -> {
                final IFluidHandlerItem handler = fluidHandler();
                return handler == null ? 0 : handler.getTankCapacity(0);
            },
            true);
    }

    private IFluidHandlerItem fluidHandler()
    {
        final ItemStack stack = this.menu.getFluidSlotStack();
        return stack.isEmpty() ? null : stack.getCapability(Capabilities.FluidHandler.ITEM);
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/backpack.png"),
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
        fluidTank.render(guiGraphics, this.leftPos, this.topPos);
    }

    @Override
    public void renderTooltips(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        if (fluidTank.renderTooltip(guiGraphics, this.font, this.leftPos, this.topPos, mouseX, mouseY))
        {
            return;
        }
        super.renderTooltips(guiGraphics, mouseX, mouseY, partialTick);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack)
    {
        final List<Component> tooltip = super.getTooltipFromContainerItem(stack);
        if (this.hoveredSlot != null && this.hoveredSlot.index == BackpackContents.FLUID_SLOT)
        {
            FluidTooltip.appendContainer(tooltip, stack);
        }
        return tooltip;
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.backpack.general",
            this.menu.getGeneralWeight(), this.menu.getGeneralCapacity()), 100, 4, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.backpack.fluid"),
            FLUID_TANK_X, 14, 0xFF9FC8E8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY,
            0xFFB8A98A, false);
    }
}
