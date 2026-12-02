package com.vaporeora.vaporeoramod.client;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.content.roasting.RoastingFurnaceMenu;
import com.vaporeora.vaporeoramod.recipe.RoastingHazard;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Roasting furnace GUI: dark stone panel, copper-framed vertical slots,
 * a copper progress track and a small flame indicator.
 */
public class RoastingFurnaceScreen extends AbstractContainerScreen<RoastingFurnaceMenu>
{
    private static final int PROGRESS_WIDTH = 23;

    public RoastingFurnaceScreen(RoastingFurnaceMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.titleLabelY = 4;
        this.inventoryLabelY = 72;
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/roasting_furnace.png"),
                0, 0, this.imageWidth, this.imageHeight
            )
        );
        setBackground(background);
        background.startRenderable();
    }

    @Override
    public void renderBackground(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick)
    {
        // UI Lib draws its TextureBackground here. The vanilla render path calls
        // renderBackground, not renderBg, so the progress fill must live here.
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);

        final int x = this.leftPos;
        final int y = this.topPos;
        final int recipeTime = this.menu.getRecipeTime();
        final int progressWidth = Math.min(PROGRESS_WIDTH,
            this.menu.getProgress() * PROGRESS_WIDTH / recipeTime);

        // Copper progress fill inside the recessed track.
        guiGraphics.fill(x + 104, y + 42, x + 104 + progressWidth, y + 47, 0xFFB86A2A);
        guiGraphics.fill(x + 104, y + 42, x + 104 + progressWidth, y + 43, 0xFFE8A050);

        // A dim ember when idle, a brighter flame while roasting.
        drawFlame(guiGraphics, x + 110, y + 49, this.menu.getProgress() > 0);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFFB8A98A, false);

        final RoastingHazard hazard = this.menu.getHazard();
        if (hazard != RoastingHazard.NONE)
        {
            guiGraphics.drawString(this.font, Component.translatable(hazard.translationKey()), 8, 35, 0xFFD08050, false);
        }
    }

    private static void drawFlame(GuiGraphics guiGraphics, int x, int y, boolean active)
    {
        final int outer = active ? 0xFF6A2A10 : 0xFF4A2E1E;
        final int mid = active ? 0xFFB44A18 : 0xFF7A4526;
        final int inner = active ? 0xFFE08030 : 0xFFA85A2A;
        final int tip = active ? 0xFFFFD070 : 0xFFC07030;

        guiGraphics.fill(x + 2, y + 10, x + 8, y + 11, outer);
        guiGraphics.fill(x, y + 7, x + 10, y + 10, outer);
        guiGraphics.fill(x + 1, y + 4, x + 9, y + 7, mid);
        guiGraphics.fill(x + 3, y + 2, x + 7, y + 4, inner);
        guiGraphics.fill(x + 4, y, x + 6, y + 2, tip);
    }
}
