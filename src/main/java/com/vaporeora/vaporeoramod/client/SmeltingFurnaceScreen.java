package com.vaporeora.vaporeoramod.client;

import com.daqem.uilib.client.gui.AbstractContainerScreen;
import com.daqem.uilib.client.gui.background.TextureBackground;
import com.daqem.uilib.client.gui.texture.Texture;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceMenu;
import com.vaporeora.vaporeoramod.content.smelting.SmeltingFurnaceStatus;
import com.vaporeora.vaporeoramod.vaporeora;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/**
 * Smelting furnace GUI: three input columns on the left, two output slots on
 * the right, a copper progress arrow and a vertical temperature bar.
 */
public class SmeltingFurnaceScreen extends AbstractContainerScreen<SmeltingFurnaceMenu>
{
    private static final int PROGRESS_X = 55;
    private static final int PROGRESS_Y = 45;
    private static final int PROGRESS_WIDTH = 44;
    private static final int PROGRESS_HEIGHT = 5;

    private static final int TEMP_X = 145;
    private static final int TEMP_Y = 19;
    private static final int TEMP_WIDTH = 5;
    private static final int TEMP_HEIGHT = 44;
    private static final int MAX_TEMPERATURE = 1350;

    public SmeltingFurnaceScreen(SmeltingFurnaceMenu menu, Inventory playerInventory, Component title)
    {
        super(menu, playerInventory, title);
        this.imageWidth = 176;
        this.imageHeight = 176;
        this.titleLabelY = 4;
        this.inventoryLabelY = 80;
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
                ResourceLocation.fromNamespaceAndPath(vaporeora.MODID, "textures/gui/smelting_furnace.png"),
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

        final int recipeTime = this.menu.getRecipeTime();
        final int progressWidth = Math.min(PROGRESS_WIDTH,
            this.menu.getProgress() * PROGRESS_WIDTH / recipeTime);

        // Copper progress fill inside the recessed track.
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y,
            x + PROGRESS_X + progressWidth, y + PROGRESS_Y + PROGRESS_HEIGHT, 0xFFB86A2A);
        guiGraphics.fill(x + PROGRESS_X, y + PROGRESS_Y,
            x + PROGRESS_X + progressWidth, y + PROGRESS_Y + 1, 0xFFE8A050);

        // Vertical temperature bar, filled from the bottom up.
        final int temperature = Math.min(MAX_TEMPERATURE, this.menu.getTemperature());
        final int fillHeight = temperature * TEMP_HEIGHT / MAX_TEMPERATURE;
        final int fillTop = y + TEMP_Y + TEMP_HEIGHT - fillHeight;
        guiGraphics.fill(x + TEMP_X, fillTop, x + TEMP_X + TEMP_WIDTH, y + TEMP_Y + TEMP_HEIGHT,
            temperature >= 1100 ? 0xFFFFC060 : temperature >= 900 ? 0xFFE08030 : 0xFFB04A20);
    }

    @Override
    protected void renderLabels(GuiGraphics guiGraphics, int mouseX, int mouseY)
    {
        guiGraphics.drawString(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFFE8D8A8, false);
        guiGraphics.drawString(this.font, Component.translatable("gui.vaporeora.smelting_furnace.inventory"), 6, 80, 0xFFB8A98A, false);

        final SmeltingFurnaceStatus status = this.menu.getStatus();
        final int statusColor = switch (status)
        {
            case RUNNING, READY -> 0xFF90D080;
            case IDLE -> 0xFFB8A98A;
            default -> 0xFFD08050;
        };
        guiGraphics.drawString(this.font, Component.translatable(status.translationKey()), 52, 60, statusColor, false);

        final String airKey = "gui.vaporeora.smelting_furnace.air." + switch (this.menu.getAirTier())
        {
            case 2 -> "high";
            case 1 -> "hot";
            default -> "none";
        };
        guiGraphics.drawString(this.font, Component.translatable(airKey), 108, 60, 0xFFB8A98A, false);
        guiGraphics.drawString(this.font, Component.literal(this.menu.getTemperature() + "°C"), 108, 70, 0xFFFFD080, false);
    }
}
