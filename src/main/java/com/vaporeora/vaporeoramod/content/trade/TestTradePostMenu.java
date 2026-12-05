package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class TestTradePostMenu extends AbstractContainerMenu
{
    public static final int BUY = 0;
    public static final int SELL = 1;
    public static final int EXCHANGE = 2;
    private static final ResourceLocation MAIZE_SEEDS = ResourceLocation.fromNamespaceAndPath("tfc", "seeds/maize");
    // Preserve the test shop's base buy price before the daily adjustment.
    private static final TradeTier TEST_BUY_TIER = TradeTier.STEEL;

    private final ContainerLevelAccess access;
    private final SimpleContainer input = new SimpleContainer(1);
    private final DataSlot status = DataSlot.standalone();
    private final DataSlot seedCount = DataSlot.standalone();
    private final DataSlot seedPrice = DataSlot.standalone();
    private final DataSlot sellCount = DataSlot.standalone();
    private final DataSlot sellPrice = DataSlot.standalone();
    private final TradeValueTable.Values values;
    private final TradeOffer seedOffer;

    public TestTradePostMenu(int id, Inventory inventory, ContainerLevelAccess access)
    {
        super(ModMenus.TEST_TRADE_POST.get(), id);
        this.access = access;
        this.values = inventory.player instanceof ServerPlayer ? TradeValueTable.current() : null;
        this.seedOffer = values == null ? null : access.evaluate((level, pos) -> {
            final ServerLevel serverLevel = (ServerLevel) level;
            return TradeViewBuilder.purchase(MAIZE_SEEDS, values.testMaizeSeeds(), values.markupPercent(TEST_BUY_TIER),
                serverLevel.getSeed(), pos.asLong(), level.dimension().location(),
                Calendars.get(level).getTotalCalendarDays(), TEST_BUY_TIER);
        }).orElseThrow();
        if (seedOffer != null)
        {
            seedCount.set(seedOffer.count());
            seedPrice.set(seedOffer.coins());
        }
        addSlot(new Slot(input, 0, 13, 53)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return values == null || values.bundle(stack) != null;
            }
        });
        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(inventory, 9 + row * 9 + col, 24 + 18 * col, 128 + 18 * row));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(inventory, col, 24 + 18 * col, 186));
        }
        addDataSlot(status);
        addDataSlot(seedCount);
        addDataSlot(seedPrice);
        addDataSlot(sellCount);
        addDataSlot(sellPrice);
    }

    public Component statusMessage()
    {
        return Component.translatable(switch (status.get())
        {
            case 1 -> "trade.vaporeora.test.success";
            case 2 -> "trade.vaporeora.test.insufficient";
            case 3 -> "trade.vaporeora.test.missing_bundle";
            case 4 -> "trade.vaporeora.test.freshness";
            case 5 -> "trade.vaporeora.test.needs_stars";
            default -> "trade.vaporeora.test.hint";
        });
    }

    public Component buyLabel()
    {
        return Component.translatable("trade.vaporeora.test.buy", seedPrice.get(), seedCount.get());
    }

    public Component sellLabel()
    {
        return sellCount.get() == 0 ? Component.translatable("trade.vaporeora.test.sell")
            : Component.translatable("trade.vaporeora.test.sell_quote", sellCount.get(), sellPrice.get());
    }

    @Override
    public void broadcastChanges()
    {
        if (values != null)
        {
            final ItemStack product = input.getItem(0);
            final TradeValueTable.Bundle bundle = values.bundle(product);
            sellCount.set(bundle == null ? 0 : bundle.count());
            sellPrice.set(bundle == null ? 0 : values.testSellValue(bundle, TradeProduct.quality(product)));
        }
        super.broadcastChanges();
    }

    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        if (!(player instanceof ServerPlayer serverPlayer) || player.containerMenu != this || !stillValid(player))
        {
            return false;
        }
        switch (id)
        {
            case BUY -> buySeeds(serverPlayer);
            case SELL, EXCHANGE -> tradeProduct(serverPlayer, id == EXCHANGE);
            default -> { return false; }
        }
        return true;
    }

    private void buySeeds(ServerPlayer player)
    {
        final ItemStack seeds = new ItemStack(BuiltInRegistries.ITEM.get(seedOffer.item()), seedOffer.count());
        if (seeds.isEmpty() || !TradeCurrency.tryPay(player, seedOffer.coins() * TradeCurrency.CENTS_PER_COIN))
        {
            status.set(2);
            return;
        }
        player.getInventory().placeItemBackInInventory(seeds);
        status.set(1);
    }

    private void tradeProduct(ServerPlayer player, boolean exchange)
    {
        final ItemStack product = input.getItem(0);
        final TradeValueTable.Bundle bundle = values.bundle(product);
        if (bundle == null || product.getCount() < (exchange ? 1 : bundle.count()))
        {
            status.set(3);
            return;
        }
        if (!TradeProduct.isFresh(product, seedOffer.day(), values.milkMinDays()))
        {
            status.set(4);
            return;
        }

        if (exchange)
        {
            if (TradeProduct.quality(product) == TradeQuality.NONE)
            {
                status.set(5);
                return;
            }
            final ItemStack ordinary = TradeProduct.ordinary(product, 2);
            input.removeItem(0, 1);
            player.getInventory().placeItemBackInInventory(ordinary);
        }
        else
        {
            final int coins = values.testSellValue(bundle, TradeProduct.quality(product));
            input.removeItem(0, bundle.count());
            TradeCurrency.giveCoins(player, coins);
        }
        status.set(1);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        final Slot source = slots.get(index);
        final ItemStack stack = source.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        final ItemStack original = stack.copy();
        final boolean moved = index == 0
            ? moveItemStackTo(stack, 1, slots.size(), true)
            : moveItemStackTo(stack, 0, 1, false);
        if (!moved) return ItemStack.EMPTY;
        if (stack.isEmpty()) source.setByPlayer(ItemStack.EMPTY);
        else source.setChanged();
        source.onTake(player, stack);
        return original;
    }

    @Override
    public void removed(Player player)
    {
        super.removed(player);
        if (player instanceof ServerPlayer)
        {
            clearContainer(player, input);
        }
    }

    @Override
    public boolean stillValid(Player player)
    {
        return (values == null || (values == TradeValueTable.current()
            && seedOffer.day() == Calendars.get(player.level()).getTotalCalendarDays()))
            && stillValid(access, player, ModBlocks.TEST_TRADE_POST.get());
    }
}
