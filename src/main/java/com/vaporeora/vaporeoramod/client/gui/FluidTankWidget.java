package com.vaporeora.vaporeoramod.client.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Small GUI tank that mimics GregTech's fluid slot: tinted fill, a temperature
 * stripe, and a hover tooltip with fluid name, amount, state and temperature.
 *
 * <p>Coordinates are relative to the screen's leftPos/topPos, so the same
 * widget works after the GUI is resized or moved.</p>
 */
public final class FluidTankWidget
{
    public enum Orientation
    {
        VERTICAL,
        HORIZONTAL
    }

    private final int x;
    private final int y;
    private final int width;
    private final int height;
    private final Orientation orientation;
    private final Supplier<FluidStack> fluid;
    private final IntSupplier capacity;
    private final boolean drawFrame;

    public FluidTankWidget(int x, int y, int width, int height, Orientation orientation,
        Supplier<FluidStack> fluid, IntSupplier capacity, boolean drawFrame)
    {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.orientation = orientation;
        this.fluid = fluid;
        this.capacity = capacity;
        this.drawFrame = drawFrame;
    }

    public void render(GuiGraphics graphics, int left, int top)
    {
        final int sx = left + x;
        final int sy = top + y;

        if (drawFrame)
        {
            graphics.fill(sx - 1, sy - 1, sx + width + 1, sy + height + 1, 0xFF2A2520);
            graphics.fill(sx, sy, sx + width, sy + height, 0xFF1A1613);
        }

        final FluidStack stack = fluid.get();
        final int cap = Math.max(1, capacity.getAsInt());
        final int amount = stack.isEmpty() ? 0 : Math.min(stack.getAmount(), cap);

        if (amount > 0)
        {
            final int color = tint(stack);
            final float ratio = amount / (float) cap;
            if (orientation == Orientation.VERTICAL)
            {
                final int fill = Math.max(1, Math.round(height * ratio));
                final int topY = sy + height - fill;
                graphics.fill(sx, topY, sx + width, sy + height, color);
                graphics.fill(sx, topY, sx + width, topY + 1, brighten(color));
                final int mid = topY + fill / 2;
                if (mid > topY && mid < sy + height)
                {
                    graphics.fill(sx, mid, sx + width, mid + 1, darken(color));
                }
            }
            else
            {
                final int fill = Math.max(1, Math.round(width * ratio));
                graphics.fill(sx, sy, sx + fill, sy + height, color);
                graphics.fill(sx, sy, sx + fill, sy + 1, brighten(color));
                final int mid = sx + fill / 2;
                if (mid > sx && mid < sx + fill)
                {
                    graphics.fill(mid, sy, mid + 1, sy + height, darken(color));
                }
            }
        }

    }

    /**
     * @return true when the mouse is over this tank, so the caller can skip
     *         the screen's normal tooltip pass.
     */
    public boolean renderTooltip(GuiGraphics graphics, Font font, int left, int top, int mouseX, int mouseY)
    {
        final int sx = left + x;
        final int sy = top + y;
        if (mouseX < sx || mouseX >= sx + width || mouseY < sy || mouseY >= sy + height)
        {
            return false;
        }

        final List<Component> tooltip = new ArrayList<>();
        FluidTooltip.append(tooltip, fluid.get(), capacity.getAsInt());
        graphics.renderComponentTooltip(font, tooltip, mouseX, mouseY);
        return true;
    }

    private static int tint(FluidStack stack)
    {
        int color = IClientFluidTypeExtensions.of(stack.getFluid()).getTintColor(stack);
        if ((color >>> 24) == 0)
        {
            return 0xFF3F76E4;
        }
        if (color == 0xFFFFFFFF)
        {
            return 0xFF7FA8C8;
        }
        return color;
    }

    private static int brighten(int color)
    {
        final int a = (color >>> 24) & 0xFF;
        final int r = Math.min(255, ((color >> 16) & 0xFF) + 40);
        final int g = Math.min(255, ((color >> 8) & 0xFF) + 40);
        final int b = Math.min(255, (color & 0xFF) + 40);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int darken(int color)
    {
        final int a = (color >>> 24) & 0xFF;
        final int r = Math.max(0, ((color >> 16) & 0xFF) - 30);
        final int g = Math.max(0, ((color >> 8) & 0xFF) - 30);
        final int b = Math.max(0, (color & 0xFF) - 30);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
