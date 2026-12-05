package com.vaporeora.vaporeoramod.client;

import java.util.List;
import com.vaporeora.vaporeoramod.content.trade.TradeCurrency;
import com.vaporeora.vaporeoramod.content.trade.TradeLimitCalculator;
import com.vaporeora.vaporeoramod.content.trade.TradeMenu;
import com.vaporeora.vaporeoramod.content.trade.TradePostView;
import com.vaporeora.vaporeoramod.content.trade.TradeQuality;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

public final class TradeScreen extends AbstractContainerScreen<TradeMenu>
{
    private static final int TEXT = 0xFFF2E6CF;
    private static final int MUTED = 0xFFC4B597;
    private static final int GOLD = 0xFFE4BC7C;
    private static final int BLUE = 0xFF90BDDE;
    private static final int LEFT_X = 13;
    private static final int LEFT_RIGHT = 169;
    private static final int ROW_Y = 55;
    private static final int ROW_HEIGHT = 18;
    private static final int ROWS_PER_PAGE = 4;

    private enum Tab { SELL, BUY, EXCHANGE, SPECIAL }

    private record Row(ItemStack icon, Component title, int count, int coins, boolean crop, int offer, int bonus)
    {
        private Row(ItemStack icon, Component title, int count, int coins)
        {
            this(icon, title, count, coins, false, -1, 0);
        }
    }

    private final Inventory inventory;
    private final List<Row> sellRows;
    private final List<Row> catalogRows;
    private final List<Row> exchangeRows;
    private Tab tab = Tab.SELL;
    private int page;
    private int selectedOffer = -1;
    private LedgerButton compost;
    private LedgerButton action;
    private LedgerButton previous;
    private LedgerButton next;

    public TradeScreen(TradeMenu menu, Inventory inventory, Component title)
    {
        super(menu, inventory, title);
        this.inventory = inventory;
        imageWidth = 320;
        imageHeight = 236;
        catalogRows = java.util.stream.IntStream.range(0, menu.view().offers().size()).mapToObj(index -> {
            final var offer = menu.view().offers().get(index);
            final var stack = new ItemStack(BuiltInRegistries.ITEM.get(offer.item()));
            return new Row(stack, stack.getHoverName(), offer.count(), offer.coins(), false, index, 0);
        }).toList();
        sellRows = menu.view().purchases().stream().map(row -> {
            final var icon = new ItemStack(row.icon());
            final var name = row.group() < 0 ? icon.getHoverName() : Component.translatable(
                TradePostView.groupKey(row.group()));
            return new Row(icon, name, row.count(), row.coins(), row.crop(), -1, menu.view().demandBonus(row.icon()));
        }).sorted(java.util.Comparator.comparingInt((Row row) -> row.bonus() > 0 ? 0 : 1)).toList();
        final var copper = exchangeRow(TradeQuality.COPPER, "copper");
        final var iron = exchangeRow(TradeQuality.IRON, "wrought_iron");
        exchangeRows = switch (menu.view().tier())
        {
            case COPPER -> List.of(new Row(copper.icon(), label("quality.any"), 1, copper.coins()));
            case IRON -> List.of(copper, new Row(iron.icon(), label("quality.iron_plus"), 1, iron.coins()));
            default -> List.of(copper, iron, exchangeRow(TradeQuality.STEEL, "steel"));
        };
    }

    private Row exchangeRow(TradeQuality quality, String metal)
    {
        final var icon = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tfc", "metal/ingot/" + metal));
        return new Row(new ItemStack(icon), label("quality." + quality.getSerializedName()),
            1, menu.view().exchangeCount(quality));
    }

    @Override
    protected void init()
    {
        super.init();
        final Tab[] tabs = Tab.values();
        final String[] tabNames = {"sell", "buy", "exchange", "special"};
        for (int i = 0; i < tabs.length; i++)
        {
            final Tab target = tabs[i];
            if (menu.view().tier() == com.vaporeora.vaporeoramod.content.trade.TradeTier.WILD
                && (target == Tab.EXCHANGE || target == Tab.SPECIAL)) continue;
            addRenderableWidget(new LedgerButton(13 + i * 39, 31, 37, 14, label(tabNames[i]), () -> {
                if (tab != target)
                {
                    tab = target;
                    page = 0;
                    selectedOffer = -1;
                }
            }, () -> tab == target));
        }
        previous = addRenderableWidget(new LedgerButton(116, 127, 19, 12, Component.literal("<"),
            () -> page = Math.max(0, page - 1), () -> false));
        next = addRenderableWidget(new LedgerButton(148, 127, 19, 12, Component.literal(">"),
            () -> page = Math.min(pageCount() - 1, page + 1), () -> false));
        action = addRenderableWidget(new LedgerButton(224, 89, 82, 14, label("confirm"), this::sendAction, () -> true));
        compost = addRenderableWidget(new LedgerButton(184, 89, 38, 14, label("compost"), () -> {
            if (minecraft != null && minecraft.gameMode != null)
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, TradeMenu.COMPOST);
        }, () -> false));
    }

    private void sendAction()
    {
        if (minecraft == null || minecraft.gameMode == null) return;
        if (tab == Tab.BUY || tab == Tab.SPECIAL)
        {
            if (selectedOffer >= 0)
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.quotedPurchase(selectedOffer));
            return;
        }
        final int request = switch (tab)
        {
            case SELL -> TradeMenu.SELL;
            case EXCHANGE -> TradeMenu.EXCHANGE;
            default -> throw new IllegalStateException();
        };
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, menu.quotedAction(request));
    }

    private List<Row> rows()
    {
        return switch (tab)
        {
            case BUY, SPECIAL -> catalogRows.stream().filter(row -> menu.stock(row.offer()) >= 0
                && menu.view().offers().get(row.offer()).special() == (tab == Tab.SPECIAL)).toList();
            case SELL -> sellRows;
            case EXCHANGE -> exchangeRows;
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button)
    {
        if (button == 0 && (tab == Tab.BUY || tab == Tab.SPECIAL) && mouseX >= leftPos + LEFT_X
            && mouseX < leftPos + LEFT_RIGHT && mouseY >= topPos + ROW_Y
            && mouseY < topPos + ROW_Y + ROWS_PER_PAGE * ROW_HEIGHT)
        {
            final int index = page * ROWS_PER_PAGE + (int) (mouseY - topPos - ROW_Y) / ROW_HEIGHT;
            final var rows = rows();
            if (index < rows.size())
            {
                selectedOffer = rows.get(index).offer();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private int pageCount()
    {
        return Math.max(1, (rows().size() + ROWS_PER_PAGE - 1) / ROWS_PER_PAGE);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical)
    {
        if (mouseX >= leftPos + LEFT_X && mouseX < leftPos + LEFT_RIGHT
            && mouseY >= topPos + ROW_Y && mouseY < topPos + 126 && vertical != 0 && pageCount() > 1)
        {
            page = Math.clamp(page + (vertical < 0 ? 1 : -1), 0, pageCount() - 1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
    {
        page = Math.min(page, pageCount() - 1);
        final boolean pageable = pageCount() > 1;
        previous.visible = pageable;
        previous.active = page > 0;
        next.visible = pageable;
        next.active = page + 1 < pageCount();
        action.visible = tab != Tab.SPECIAL || !rows().isEmpty();
        action.active = action.visible && ((tab != Tab.BUY && tab != Tab.SPECIAL)
            || (selectedOffer >= 0 && menu.stock(selectedOffer) > 0 && !menu.plantingLimited(selectedOffer)));
        compost.visible = tab == Tab.SPECIAL && menu.view().tier() == com.vaporeora.vaporeoramod.content.trade.TradeTier.STEEL;
        compost.active = compost.visible;
        action.setMessage(label(switch (tab)
        {
            case BUY, SPECIAL -> selectedOffer >= 0 && menu.view().offers().get(selectedOffer).coins() == 0 ? "claim_free" : "confirm_buy";
            case SELL -> "confirm_sell";
            case EXCHANGE -> "confirm_exchange";
        }));
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        final int row = (mouseY - topPos - ROW_Y) / ROW_HEIGHT;
        final int index = page * ROWS_PER_PAGE + row;
        if (mouseX >= leftPos + LEFT_X && mouseX < leftPos + LEFT_RIGHT
            && mouseY >= topPos + ROW_Y && mouseY < topPos + ROW_Y + ROWS_PER_PAGE * ROW_HEIGHT
            && row < ROWS_PER_PAGE && index < rows().size())
        {
            final Row offer = rows().get(index);
            final Component tooltip = offer.crop() ? label("crop_demand", offer.title()) : offer.title();
            if (offer.offer() >= 0)
            {
                final var lines = new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
                lines.add(tooltip.getVisualOrderText());
                lines.add(label("stock_tip", menu.stock(offer.offer())).getVisualOrderText());
                if (menu.view().offers().get(offer.offer()).planting())
                    lines.add(label(menu.plantingLimited(offer.offer()) ? "status.planting_limit" : "planting_tip")
                        .getVisualOrderText());
                graphics.renderTooltip(font, lines, mouseX, mouseY);
            }
            else if (offer.bonus() > 0)
            {
                graphics.renderTooltip(font, List.of(tooltip.getVisualOrderText(),
                    label(fixedSaleRate() ? "demand_fixed" : "demand_bonus", offer.bonus()).getVisualOrderText()), mouseX, mouseY);
            }
            else graphics.renderTooltip(font, tooltip, mouseX, mouseY);
        }
        if (showDailyDemand() && mouseX >= leftPos + LEFT_X && mouseX < leftPos + LEFT_RIGHT
            && mouseY >= topPos + 46 && mouseY < topPos + ROW_Y)
        {
            final var lines = new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
            for (var entry : menu.view().demand())
                lines.add(label("demand_summary", Component.translatable(entry.labelKey()), entry.bonus()).getVisualOrderText());
            graphics.renderTooltip(font, lines, mouseX, mouseY);
        }
        if (compost.visible && compost.isMouseOver(mouseX, mouseY))
        {
            graphics.renderTooltip(font, List.of(
                label("compost_tip", menu.compostFoodRatio(), menu.compostRatio()).getVisualOrderText(),
                label("compost_quote", menu.compostCount()).getVisualOrderText()), mouseX, mouseY);
        }
        if (mouseX >= leftPos + 252 && mouseX < leftPos + 306 && mouseY >= topPos + 165 && mouseY < topPos + 221)
        {
            graphics.renderTooltip(font, List.of(
                (menu.remainingCoins() < 0 ? label("quota_off") : label("quota_tip", menu.remainingCoins())).getVisualOrderText(),
                marketLine().getVisualOrderText(),
                rateLine().getVisualOrderText()), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY)
    {
        graphics.pose().pushPose();
        graphics.pose().translate(leftPos, topPos, 0);
        graphics.fill(0, 0, 320, 236, 0xFF17191C);
        graphics.fill(1, 1, 319, 235, 0xFF656970);
        graphics.fill(2, 2, 318, 234, 0xFF34393F);
        for (int y = 4; y < 233; y += 3)
        {
            graphics.fill(3, y, 317, y + 1, 0xFF373D43);
        }
        panel(graphics, 8, 6, 312, 25, 0xFF493C31);
        panel(graphics, 8, 28, 174, 143, 0xFF27292B);
        panel(graphics, 178, 28, 312, 143, 0xFF2C2925);
        panel(graphics, 8, 146, 312, 231, 0xFF292D31);
        final int tierAccent = switch (menu.view().tier())
        {
            case WILD -> 0xFF7D9773;
            case COPPER -> 0xFFBD8359;
            case IRON -> 0xFFB0BAC1;
            case STEEL -> 0xFF729FC7;
        };
        graphics.fill(9, 9, 11, 22, tierAccent);
        graphics.fill(179, 30, 180, 44, tierAccent);
        panel(graphics, 14, 165, 70, 221, 0xFF1E2429);
        panel(graphics, 252, 165, 306, 221, 0xFF1E2429);
        graphics.fill(13, 45, 169, 46, 0xFF605448);
        graphics.fill(184, 46, 306, 47, 0xFF605448);
        for (var slot : menu.slots)
        {
            final boolean output = slot.index >= TradeMenu.INPUT_SIZE && slot.index < TradeMenu.INPUT_SIZE + TradeMenu.TRAY_SIZE;
            panel(graphics, slot.x - 1, slot.y - 1, slot.x + 17, slot.y + 17,
                output ? 0xFF303B32 : 0xFF17191B);
            if (output)
            {
                graphics.fill(slot.x, slot.y + 16, slot.x + 16, slot.y + 17, 0xFF596A50);
            }
        }
        final int[] cornerX = {4, 315};
        final int[] cornerY = {4, 231};
        for (int x : cornerX)
        {
            for (int y : cornerY)
            {
                graphics.fill(x, y, x + 2, y + 2, 0xFFC39769);
            }
        }
        graphics.pose().popPose();
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY)
    {
        text(graphics, title, 14, 12, 150, TEXT);
        final var day = label("day", menu.view().day());
        graphics.drawString(font, day, 305 - font.width(day), 12, GOLD, false);
        text(graphics, label(switch (tab)
        {
            case SELL -> fixedSaleRate() ? "fixed_prices" : showDailyDemand() ? "daily_demand" : "base_prices";
            case BUY -> "daily_prices";
            case EXCHANGE -> "exchange_rates";
            case SPECIAL -> "special";
        }), LEFT_X, 46, 150, showDailyDemand() ? GOLD : MUTED);
        renderRows(graphics, mouseX - leftPos, mouseY - topPos);
        if (pageCount() > 1)
        {
            text(graphics, Component.literal((page + 1) + "/" + pageCount()), 14, 130, 90, MUTED);
        }

        final var marketStatus = menu.quotaClosesShop() ? label("status.quota_closed")
            : tab == Tab.SELL && (menu.overQuota() || menu.remainingCoins() == 0) ? label("status.quota") : null;
        text(graphics, marketStatus == null ? menu.statusMessage() : marketStatus, 185, 35, 121,
            marketStatus == null ? menu.statusColor() : 0xFFF0AA87);
        text(graphics, label("input"), 185, 48, 120, MUTED);
        final Component quote = switch (tab)
        {
            case BUY, SPECIAL -> selectedOffer < 0 ? label(tab == Tab.SPECIAL ? "special_empty" : "select_offer")
                : menu.plantingLimited(selectedOffer) ? label("status.planting_limit")
                : menu.stock(selectedOffer) == 0 ? label("status.sold_out")
                    : menu.view().offers().get(selectedOffer).coins() == 0 ? label("free") : label("buy_quote", menu.view().offers().get(selectedOffer).count(),
                        menu.buyPrice(menu.view().offers().get(selectedOffer).coins()));
            case SELL -> menu.sellCount() == 0 ? label("input_prompt")
                : label("sell_quote", menu.sellCount(), coinAmount(menu.sellHalfCents()));
            case EXCHANGE -> menu.exchangeCount() == 0 ? label("star_prompt")
                : label("exchange_quote", menu.exchangeInput(), menu.exchangeCount());
        };
        text(graphics, quote, 185, 78, 121, tab == Tab.BUY ? GOLD : BLUE);
        if (!compost.visible) text(graphics, label("tray"), 185, 93, 121, MUTED);

        text(graphics, playerInventoryTitle, 14, 153, 60, MUTED);
        text(graphics, label("balance_header"), 19, 172, 44, BLUE);
        text(graphics, Component.literal(Long.toString(TradeCurrency.balance(inventory))), 19, 182, 46, GOLD);
        text(graphics, label("credit_header"), 19, 196, 46, BLUE);
        text(graphics, Component.literal(coinAmount(menu.creditHalfCents())), 19, 206, 46, GOLD);
        text(graphics, label("quota_header"), 256, 172, 45, BLUE);
        text(graphics, menu.remainingCoins() < 0 ? Component.literal("∞")
            : Component.literal(Integer.toString(menu.remainingCoins())), 256, 182, 45,
            menu.remainingCoins() == 0 ? 0xFFF0AA87 : GOLD);
        text(graphics, marketLine(), 256, 196, 45, MUTED);
        text(graphics, rateLine(), 256, 206, 45, GOLD);
    }

    private Component marketLine()
    {
        return menu.limitMode() == TradeLimitCalculator.Mode.PLAYER_SCALED ? label("online", menu.onlinePlayers())
            : label("monthly_sales", menu.monthlySales());
    }

    private boolean fixedSaleRate()
    {
        return menu.saleRate() == TradeLimitCalculator.Rate.ONE_COIN;
    }

    private boolean showDailyDemand()
    {
        return tab == Tab.SELL && !fixedSaleRate() && !menu.view().demand().isEmpty();
    }

    private Component rateLine()
    {
        if (menu.limitMode() == TradeLimitCalculator.Mode.PLAYER_SCALED)
            return Component.literal("×" + java.math.BigDecimal.valueOf(menu.playerScale(), 3).stripTrailingZeros().toPlainString());
        if (menu.limitMode() == TradeLimitCalculator.Mode.NONE) return label("rate.none");
        return label(switch (menu.saleRate())
        {
            case NORMAL -> "rate.normal";
            case HALF -> "rate.half";
            case ONE_COIN -> "rate.one_coin";
        });
    }

    private void renderRows(GuiGraphics graphics, int mouseX, int mouseY)
    {
        final var rows = rows();
        for (int i = 0; i < ROWS_PER_PAGE; i++)
        {
            final int top = ROW_Y + i * ROW_HEIGHT;
            final int index = page * ROWS_PER_PAGE + i;
            if (index >= rows.size()) break;
            final Row row = rows.get(index);
            final boolean hover = mouseX >= LEFT_X && mouseX < LEFT_RIGHT && mouseY >= top && mouseY < top + ROW_HEIGHT;
            final boolean selected = row.offer() >= 0 && row.offer() == selectedOffer;
            graphics.fill(LEFT_X, top, LEFT_RIGHT, top + 17, selected ? 0xFF63513A
                : hover ? 0xFF524538 : (i & 1) == 0 ? 0xFF333435 : 0xFF2B2D2E);
            final int accent = showDailyDemand() && row.bonus() > 0 ? GOLD : row.crop() ? BLUE
                : hover ? 0xFFD69F60 : 0xFF6A5744;
            graphics.fill(LEFT_X, top, LEFT_X + 1, top + 17, accent);
            graphics.renderItem(row.icon(), LEFT_X + 3, top);
            final Component amount = switch (tab)
            {
                case SELL -> fixedSaleRate()
                    ? label("row_minimum", menu.bundleSize(row.count()))
                    : label("row_value", menu.bundleSize(row.count()), coinAmount(menu.bundlePrice(row.coins(), row.bonus())));
                case BUY, SPECIAL -> menu.stock(row.offer()) == 0 ? label("sold_out")
                    : row.coins() == 0 ? label("free") : label("offer_row", row.count(), menu.buyPrice(row.coins()), menu.stock(row.offer()));
                default -> label("row_exchange", row.count(), row.coins());
            };
            final int costX = LEFT_RIGHT - 4 - font.width(amount);
            text(graphics, row.title(), LEFT_X + 23, top + 5, costX - LEFT_X - 28, TEXT);
            graphics.drawString(font, amount, costX, top + 5, GOLD, false);
        }
        if (rows.isEmpty())
        {
            text(graphics, label(switch (tab)
            {
                case SPECIAL -> "market_empty";
                default -> "market_empty";
            }), LEFT_X + 5, 75, 146, MUTED);
        }
    }

    private void text(GuiGraphics graphics, Component text, int x, int y, int width, int color)
    {
        if (font.width(text) <= width)
        {
            graphics.drawString(font, text, x, y, color, false);
        }
        else
        {
            graphics.drawString(font, font.plainSubstrByWidth(text.getString(), Math.max(0, width - font.width("…"))),
                x, y, color, false);
            graphics.drawString(font, "…", x + width - font.width("…"), y, color, false);
        }
    }

    private static Component label(String name, Object... args)
    {
        return Component.translatable("trade.vaporeora.post." + name, args);
    }

    private static String coinAmount(long halfCents)
    {
        return java.math.BigDecimal.valueOf(5L * halfCents, 3).stripTrailingZeros().toPlainString();
    }

    private static void panel(GuiGraphics graphics, int x, int y, int right, int bottom, int inside)
    {
        graphics.fill(x, y, right, bottom, 0xFF1B1B1A);
        graphics.fill(x + 1, y + 1, right - 1, bottom - 1, 0xFF6E655A);
        graphics.fill(x + 1, y + 1, right - 2, bottom - 2, inside);
    }

    private final class LedgerButton extends Button
    {
        private final java.util.function.BooleanSupplier selected;

        private LedgerButton(int x, int y, int w, int h, Component text, Runnable handler,
                             java.util.function.BooleanSupplier selected)
        {
            super(leftPos + x, topPos + y, w, h, text, button -> handler.run(), DEFAULT_NARRATION);
            this.selected = selected;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick)
        {
            final int x = getX();
            final int y = getY();
            final int right = x + getWidth();
            final boolean highlighted = isHoveredOrFocused();
            final int face = !active ? 0xFF353536 : highlighted ? 0xFF715940 : selected.getAsBoolean() ? 0xFF59432E : 0xFF3B3E41;
            panel(graphics, x, y, right, y + getHeight(), face);
            if (active && (selected.getAsBoolean() || highlighted))
            {
                graphics.fill(x + 1, y + getHeight() - 2, right - 1, y + getHeight() - 1, 0xFFAF8154);
            }
            graphics.drawCenteredString(font, getMessage(), x + getWidth() / 2, y + (getHeight() - 8) / 2,
                active ? TEXT : 0xFF928C82);
        }
    }
}
