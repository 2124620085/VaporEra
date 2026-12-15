package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.client.gui.FurnacePanel;
import com.vaporeora.vaporeoramod.client.gui.FurnaceWindow;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import java.util.List;

abstract class FurnaceScreen<M extends AbstractContainerMenu> extends AbstractContainerScreen<M>
{
    private static final int COPPER = 0xFFBE855A, TEXT = 0xFFF6E5C7, CYAN = 0xFF90DFE2, GOLD = 0xFFFFBC64;
    private final boolean smelting;
    private final String[] roles;
    private final String airKey;

    protected record Readout(int heat, int air, int progress, int duration, String status,
                             boolean running, boolean idle, boolean recycling, boolean blocked) {}
    protected abstract Readout readout();

    FurnaceScreen(M menu, Inventory inventory, Component title, boolean smelting)
    {
        super(menu, inventory, title);
        imageWidth = 288;
        imageHeight = 232;
        this.smelting = smelting;
        roles = smelting ? new String[]{"ore", "carbon", "flux", "result", "slag"}
                         : new String[]{"matte", "flux", "result", "slag"};
        airKey = "gui.vaporeora." + (smelting ? "smelting" : "converting") + "_furnace.air.";
    }

    private Component label(String key, Object... args)
    {
        return Component.translatable("gui.vaporeora.forge_panel." + key, args);
    }

    private Component wind(int tier)
    {
        return Component.translatable(airKey + (tier >= 2 ? "high" : tier == 1 ? "hot" : "none"));
    }

    private void meter(GuiGraphics g, int y, int value, int max, int color)
    {
        int width = Math.min(136, 136 * value / max);
        g.fill(80, y, 216, y+6, 0xFF090E10);
        if (width > 0) g.fillGradient(80, y, 80+width, y+6, color, color == CYAN ? 0xFF266B70 : 0xFFB5451C);
        for (int x = 88; x < 216; x += 8) g.fill(x-1, y, x, y+6, 0xFF211E1A);
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mx, int my)
    {
        drawPanel(g, readout(), minecraft.level.getGameTime() + (double)partialTick);
    }

    final void drawPanel(GuiGraphics g, Readout r, double ticks)
    {
        g.pose().pushPose();
        g.pose().translate(leftPos, topPos, 0);
        (smelting ? FurnacePanel.SMELTING : FurnacePanel.CONVERTING).draw(g);
        meter(g, 115, r.heat, 1500, GOLD);
        meter(g, 129, r.progress, r.duration, CYAN);

        for (var slot : menu.slots)
        {
            g.fill(slot.x-1, slot.y-1, slot.x+17, slot.y+17, 0xFF101313);
            boolean machine = slot.index < roles.length;
            g.fillGradient(slot.x, slot.y+1, slot.x+16, slot.y+16, 0xFF171519, machine ? 0xFF432D29 : 0xFF312827);
            int edge = machine ? COPPER : 0xFF846452;
            g.hLine(slot.x-1, slot.x+16, slot.y+16, edge);
            g.vLine(slot.x+16, slot.y-2, slot.y+16, edge);
        }
        g.pose().translate(72, 26, 0);
        FurnaceWindow.draw(g, smelting, r.running, r.recycling, r.heat, r.air,
            ticks);
        g.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my)
    {
        var r = readout();
        g.drawString(font, title, 14, 8, TEXT, false);
        if (r.blocked || r.recycling) g.drawCenteredString(font, label(r.blocked ? "blocked" : "recycle"), 144, 8, GOLD);
        Component status = Component.translatable(r.status);
        int x = 273 - font.width(status);
        int color = r.running ? 0xFFA7DB87 : r.idle ? 0xFFC8B8A5 : 0xFFFF9571;
        g.fill(x-9, 10, x-4, 15, color);
        g.drawString(font, status, x, 8, color, false);
        for (int i=0; i<roles.length; i++)
        {
            var slot = menu.getSlot(i);
            g.drawCenteredString(font, label(roles[i]), slot.x < 70 ? 27 : 261, slot.y+4, TEXT);
        }
        g.drawString(font, label("temp"), 12, 114, GOLD, false);
        g.drawString(font, r.heat + "°C", 76-font.width(r.heat + "°C"), 114, TEXT, false);
        g.drawString(font, label("progress"), 12, 128, CYAN, false);
        String percent = Math.min(100, r.progress * 100 / r.duration) + "%";
        g.drawString(font, percent, 76-font.width(percent), 128, TEXT, false);
        g.drawCenteredString(font, label("air"), 249, 114, TEXT);
        g.drawCenteredString(font, wind(r.air), 249, 128, CYAN);
        g.drawCenteredString(font, playerInventoryTitle, 32, 154, TEXT);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partialTick)
    {
        super.render(g, mx, my, partialTick);
        int x = mx-leftPos, y = my-topPos;
        var r = readout();
        for (int i=0; i<roles.length; i++)
        {
            var slot = menu.getSlot(i);
            if (Math.abs(y-slot.y-8) <= 10 && (slot.x < 70 ? x>=9 && x<67 : x>=221 && x<279)
                && !(slot.hasItem() && isHovering(slot.x, slot.y, 16, 16, mx, my)))
            {
                var role = label(roles[i]);
                g.renderComponentTooltip(font, smelting && i==0 ? List.of(role, label("charge")) : List.of(role), mx, my);
                return;
            }
        }
        if ((x>=70 && x<218 && y>=24 && y<106) || (x>=8 && x<280 && y>=108 && y<142))
        {
            var lines = new java.util.ArrayList<Component>();
            lines.add(Component.translatable(r.status));
            lines.add(label("temp").copy().append("  " + r.heat + "°C  ").append(wind(r.air)));
            if (menu.getSlot(0).hasItem()) lines.add(label("ticks", r.progress, r.duration));
            if (r.recycling) lines.add(label("delivery"));
            if (r.blocked) lines.add(label("blocked"));
            g.renderComponentTooltip(font, lines, mx, my);
        }
        else renderTooltip(g, mx, my);
    }
}