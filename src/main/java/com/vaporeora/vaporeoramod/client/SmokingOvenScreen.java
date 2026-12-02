package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenMenu;
import com.vaporeora.vaporeoramod.content.food.smoking.SmokingOvenStatus;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class SmokingOvenScreen extends AbstractContainerScreen<SmokingOvenMenu>
{
    private static final ResourceLocation TEXTURE =
        ResourceLocation.fromNamespaceAndPath("vaporeora", "textures/gui/smoking_oven.png");

    public SmokingOvenScreen(SmokingOvenMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.inventoryLabelY = 73;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
    {
        graphics.blit(TEXTURE, leftPos, topPos, 0, 0, 0, imageWidth, imageHeight, 176, 166);

        final int progress = menu.getProgress();
        final int maxProgress = menu.getMaxProgress();
        final int progressWidth = Math.min(24, progress * 24 / maxProgress);
        if (progressWidth > 0)
        {
            graphics.fill(leftPos + 84, topPos + 28, leftPos + 84 + progressWidth, topPos + 34, 0xFFE0A040);
        }

        final int burnTime = menu.getBurnTime();
        final int burnDuration = menu.getBurnDuration();
        if (burnTime > 0)
        {
            final int burnHeight = Math.min(14, burnTime * 14 / burnDuration);
            graphics.fill(leftPos + 116, topPos + 72 - burnHeight, leftPos + 130, topPos + 72, 0xFFFF7020);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        graphics.drawString(font, title, titleLabelX, titleLabelY, 0x404040, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0x404040, false);

        final SmokingOvenStatus status = menu.getStatus();
        final Component statusText = Component.translatable("container.vaporeora.smoking_oven.status." + status.name().toLowerCase());
        graphics.drawString(font, statusText, 84, 50, 0xFF666666, false);
    }
}
