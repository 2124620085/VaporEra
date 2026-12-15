package com.vaporeora.vaporeoramod.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;

/**
 * Custom bubble row for the deep-air system. It uses the vanilla sprites and
 * position, but depletes from the right edge instead of the left. The vanilla
 * air layer is cancelled while this one is active.
 */
public final class AirBubbleHudLayer implements LayeredDraw.Layer
{
    private static final ResourceLocation AIR_SPRITE =
        ResourceLocation.withDefaultNamespace("hud/air");
    private static final ResourceLocation AIR_BURSTING_SPRITE =
        ResourceLocation.withDefaultNamespace("hud/air_bursting");

    @Override
    public void render(GuiGraphics graphics, DeltaTracker delta)
    {
        final Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.options.hideGui)
        {
            return;
        }
        if (!minecraft.player.isEyeInFluid(FluidTags.WATER) && !ClientBreathStatus.diving())
        {
            return;
        }

        final int max = ClientBreathStatus.maxOxygen();
        if (max <= 0)
        {
            return;
        }

        final int oxygen = Math.min(ClientBreathStatus.oxygen(), max);
        final int right = graphics.guiWidth() / 2 + 91;
        final int left = right - 81;
        final int y = graphics.guiHeight() - minecraft.gui.rightHeight;
        final int full = Mth.ceil((oxygen - max / 150.0) * 10.0 / max);
        final int total = Mth.ceil(oxygen * 10.0 / max);

        RenderSystem.enableBlend();
        for (int i = 0; i < total; i++)
        {
            final ResourceLocation sprite = i < full ? AIR_SPRITE : AIR_BURSTING_SPRITE;
            graphics.blitSprite(sprite, left + i * 8, y, 9, 9);
        }
        RenderSystem.disableBlend();
    }
}
