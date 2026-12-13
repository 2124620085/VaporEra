package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.client.gui.LogisticChartRenderer;
import com.vaporeora.vaporeoramod.client.gui.PondWindow;
import com.vaporeora.vaporeoramod.content.agriculture.pond.AlgaePondMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import java.util.Locale;

public final class AlgaePondScreen extends AbstractContainerScreen<AlgaePondMenu>
{
    private static final int TEXT = 0xFFF4E5C9;
    private static final int MUTED = 0xFFC7B59F;
    private static final int EDGE = 0xFF865F44;
    private static final int GREEN = 0xFF9BD583;
    private static final int BLUE = 0xFF85D6DF;
    private static final int WARN = 0xFFFF9677;
    private static final int GOLD = LogisticChartRenderer.GOLD;
    private static final String KEY = "gui.vaporeora.algae_pond.";
    private static final int PLOT_X = 40;
    private static final int PLOT_Y = 151;
    private LogisticChartRenderer chart;
    private double chartGrowth;
    private double chartInoculum;

    public AlgaePondScreen(AlgaePondMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title);
        imageWidth = 308;
        imageHeight = 236;
    }

    private Component label(String key, Object... args)
    {
        return Component.translatable(KEY + key, args);
    }

    private void panel(GuiGraphics g, int x, int y, int w, int h)
    {
        g.fill(x, y, x + w, y + h, 0xFF171D1D);
        g.renderOutline(x, y, w, h, EDGE);
        g.hLine(x + 1, x + w - 2, y + 1, 0xFF101617);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY)
    {
        g.pose().pushPose();
        g.pose().translate(leftPos, topPos, 0);
        g.fill(0, 0, imageWidth, imageHeight, 0xFF151414);
        g.fillGradient(2, 2, 306, 234, 0xFF483D33, 0xFF282522);
        g.renderOutline(2, 2, 304, 232, 0xFFB67B50);
        g.hLine(7, 300, 20, EDGE);
        panel(g, 9, 24, 164, 64);
        panel(g, 177, 24, 122, 64);
        panel(g, 9, 114, 290, 100);
        g.pose().pushPose();
        g.pose().translate(11, 26, 0);
        PondWindow.draw(g, menu, minecraft.level.getGameTime() + (double) partialTick);
        g.pose().popPose();
        g.pose().popPose();
    }

    private void line(GuiGraphics g, Component text, int x, int y, int width, int color)
    {
        final float scale = Math.min(1f, (float) width / Math.max(1, font.width(text)));
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, text, 0, 0, color, false);
        g.pose().popPose();
    }

    private void meter(GuiGraphics g, int x, int y, int width, int value, int capacity, int color)
    {
        g.fill(x, y, x + width, y + 5, 0xFF090F10);
        int length = Math.min(width - 2, Math.max(0, (width - 2) * value / Math.max(1, capacity)));
        if (length > 0) g.fill(x + 1, y + 1, x + 1 + length, y + 4, color);
    }

    private void quality(GuiGraphics g, int y, String name, int value, int color)
    {
        line(g, Component.literal(name), 184, y, 37, MUTED);
        meter(g, 222, y + 2, 47, value, 100, color);
        String amount = Integer.toString(value);
        g.drawString(font, amount, 293 - font.width(amount), y, color, false);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY)
    {
        line(g, title, 12, 8, 176, TEXT);
        g.drawString(font, menu.mode(), 296 - font.width(menu.mode()), 8, GOLD, false);
        if (menu.showsQuality())
        {
            quality(g, 30, "N", menu.nitrogen(), GREEN);
            quality(g, 41, "P", menu.phosphorus(), GOLD);
            quality(g, 52, "K", menu.potassium(), BLUE);
            quality(g, 63, label("organic").getString(), menu.organic(), menu.organic() > 70 ? WARN : TEXT);
            quality(g, 74, label("turbidity").getString(), menu.turbidity(), menu.turbidity() > 50 ? WARN : TEXT);
        }
        else line(g, label("no_water"), 185, 51, 106, MUTED);
        line(g, label("water", menu.water(), menu.sources()), 12, 92, 142, BLUE);
        line(g, menu.readyWater() ? menu.condition() : label("paused"), 178, 92, 118, menu.readyWater() ? GREEN : WARN);
        line(g, menu.readyWater() ? menu.phase() : menu.condition(), 12, 103, 284, menu.readyWater() ? TEXT : WARN);
        if (menu.isBasic()) drawAlgae(g, mouseX - leftPos, mouseY - topPos);
        else if (menu.isFish()) drawFish(g);
        else drawIntake(g);
        if (menu.showsTreatment()) line(g, menu.treatment(), 12, 220, 284, BLUE);
        else if (menu.isBasic()) line(g, label("next", menu.mat(), menu.mud()), 12, 220, 284, TEXT);
        else if (menu.isFish()) line(g, label("fish_outputs", menu.fishEggs(), menu.mudLayers()), 12, 220, 284, TEXT);
    }

    private void drawFish(GuiGraphics g)
    {
        line(g, label("fish_species", menu.fishSpecies(), menu.fishOrigin()), 18, 122, 165, TEXT);
        line(g, label("fish_count", menu.fishCount(), menu.fishCapacity()), 194, 122, 96, BLUE);
        line(g, label("fish_feed", menu.fishFeed(), menu.fishRation()), 18, 141, 270, MUTED);
        meter(g, 18, 153, 272, menu.fishFeed(), 64, menu.fishFeed() < menu.fishRation() ? WARN : GREEN);
        line(g, menu.nursery() ? label("nursery", menu.fishProgress())
            : label("fish_generation", menu.fishGeneration(), menu.fishGenerations(), menu.fishProgress()), 18, 168, 272, TEXT);
        int stages = menu.nursery() ? 1 : menu.fishGenerations();
        int step = 276 / stages;
        for (int i = 0; i < stages; i++)
        {
            int progress = i < menu.fishGeneration() ? 100 : i == menu.fishGeneration() ? menu.fishProgress() : 0;
            meter(g, 18 + step * i, 181, step - 4, progress, 100, GOLD);
        }
        line(g, label("density"), 18, 196, 75, MUTED);
        meter(g, 98, 198, 192, menu.fishCount(), menu.fishCapacity(), menu.fishCount() > menu.fishCapacity() ? WARN : BLUE);
    }

    private void drawIntake(GuiGraphics g)
    {
        if (menu.hasCulture())
        {
            line(g, label("mat", menu.mat()), 18, 131, 270, GREEN);
            meter(g, 18, 146, 272, menu.mat(), 100, GREEN);
            line(g, label("net_layers", menu.matLayers()), 18, 174, 270, TEXT);
        }
        else
        {
            line(g, label("stock_algae"), 18, 130, 270, GREEN);
            line(g, label("stock_fish"), 18, 155, 270, BLUE);
            line(g, label("stock_eggs"), 18, 180, 270, GOLD);
        }
    }

    private void drawAlgae(GuiGraphics g, int mx, int my)
    {
        String days = String.format(Locale.ROOT, "%.1f", menu.ageSeconds() / 1200.0);
        line(g, label("population", menu.population(), days), 15, 120, 139, TEXT);
        line(g, label("layers", menu.matLayers(), menu.mudLayers()), 159, 120, 134, MUTED);
        line(g, label("chart.biomass"), 15, 133, 64, LogisticChartRenderer.GREEN);
        line(g, label("chart.mats"), 82, 133, 61, GOLD);
        line(g, label("chart.mud"), 147, 133, 65, LogisticChartRenderer.COPPER);
        line(g, label("chart.days"), 220, 133, 73, TEXT);
        if (menu.growthRate() <= 0) return;
        if (chart == null || chartGrowth != menu.growthRate() || chartInoculum != menu.inoculum())
        {
            chartGrowth = menu.growthRate();
            chartInoculum = menu.inoculum();
            chart = new LogisticChartRenderer(chartGrowth, chartInoculum);
        }
        g.pose().pushPose();
        g.pose().translate(PLOT_X, PLOT_Y, 0);
        chart.render(g, font, menu.population(), menu.ageSeconds() / 1200.0, onPlot(mx, my) ? mx - PLOT_X : -1);
        g.pose().popPose();
    }

    private boolean onPlot(int x, int y)
    {
        return x >= PLOT_X && x <= PLOT_X + 246 && y >= PLOT_Y && y <= PLOT_Y + 46;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick)
    {
        super.render(g, mouseX, mouseY, partialTick);
        int x = mouseX - leftPos;
        int y = mouseY - topPos;
        if (x >= 9 && x < 299 && y >= 89 && y < 114)
        {
            g.renderComponentTooltip(font, java.util.List.of(menu.condition(),
                label("structure", menu.area(), menu.depth()), label("capacity", menu.sources(), menu.fishCapacity())), mouseX, mouseY);
        }
        else if (menu.isBasic() && chart != null && onPlot(x, y))
        {
            g.renderComponentTooltip(font, java.util.List.of(chart.readout(x - PLOT_X),
                label("chart.peak"), label("next", menu.mat(), menu.mud())), mouseX, mouseY);
        }
        else if (menu.hasCulture() && x >= 9 && x < 173 && y >= 24 && y < 88)
        {
            g.renderComponentTooltip(font, java.util.List.of(menu.isFish() ? menu.phase() : label("net_layers", menu.matLayers()),
                label("manual_mud", menu.mudLayers())), mouseX, mouseY);
        }
        else if (menu.showsQuality() && x >= 177 && x < 299 && y >= 24 && y < 88)
        {
            g.renderComponentTooltip(font, java.util.List.of(label("npk", menu.nitrogen(), menu.phosphorus(), menu.potassium()),
                label("quality", menu.organic(), menu.turbidity())), mouseX, mouseY);
        }
    }
}
