package com.vaporeora.vaporeoramod.client;

import com.vaporeora.vaporeoramod.content.trade.TestTradePostMenu;
import com.vaporeora.vaporeoramod.content.trade.TradeCurrency;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class TestTradePostScreen extends AbstractContainerScreen<TestTradePostMenu>
{
    private Button sell;
    private Button buy;

    public TestTradePostScreen(TestTradePostMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title);
        imageWidth = 208;
        imageHeight = 210;
        inventoryLabelY = 117;
    }

    @Override
    protected void init()
    {
        super.init();
        buy = button("buy", TestTradePostMenu.BUY, 27);
        sell = button("sell", TestTradePostMenu.SELL, 50);
        button("exchange", TestTradePostMenu.EXCHANGE, 73);
    }

    private Button button(String key, int id, int y)
    {
        return addRenderableWidget(Button.builder(Component.translatable("trade.vaporeora.test." + key), button -> {
            if (minecraft != null && minecraft.gameMode != null)
            {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
            }
        }).bounds(leftPos + 43, topPos + y, 154, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        buy.setMessage(menu.buyLabel());
        sell.setMessage(menu.sellLabel());
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
    {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFFBAB1A1);
        for (var slot : menu.slots)
        {
            graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, 0xFF837B70);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        super.renderLabels(graphics, mouseX, mouseY);
        final Component balance = Component.translatable("trade.vaporeora.test.balance", TradeCurrency.balance(playerInventory()));
        graphics.drawString(font, balance, imageWidth - 8 - font.width(balance), 7, 0x404040, false);
        graphics.drawString(font, menu.statusMessage(), 8, 101, 0x404040, false);
    }

    private Inventory playerInventory()
    {
        return minecraft.player.getInventory();
    }
}
