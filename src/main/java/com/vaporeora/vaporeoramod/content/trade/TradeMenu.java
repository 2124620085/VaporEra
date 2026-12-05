package com.vaporeora.vaporeoramod.content.trade;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.component.food.FoodCapability;
import com.vaporeora.vaporeoramod.registry.ModMenus;
import net.dries007.tfc.util.calendar.Calendars;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;

public final class TradeMenu extends AbstractContainerMenu
{
    public static final int BUY = 0;
    public static final int SELL = 1;
    public static final int EXCHANGE = 2;
    public static final int COMPOST = 3;
    public static final int INPUT_SIZE = 6;
    public static final int TRAY_SIZE = 12;
    private static final int FIRST_INVENTORY_SLOT = INPUT_SIZE + TRAY_SIZE;
    private static final int LOW_MASK = 0xffff; // Each DataSlot is sent as a signed short.
    private static final int STOPS_ALL = 1 << 7;
    private static final int PURCHASE_PRICE_BITS = 16;
    private static final int BUY_REQUEST = 1 << 30;

    private final TradePostView view;
    private final Player owner;
    private final ContainerLevelAccess access;
    private final TradePostBlockEntity post;
    private final BlockPos tradePos;
    private final MerchantEntity merchant;
    private final TradeValueTable.Values values;
    private final SimpleContainer input = new SimpleContainer(INPUT_SIZE);
    private final SimpleContainer tray = new SimpleContainer(TRAY_SIZE);
    private final DataSlot status = DataSlot.standalone();
    private final DataSlot sellCount = DataSlot.standalone();
    private final DataSlot sellCoinsLow = DataSlot.standalone();
    private final DataSlot sellCoinsHigh = DataSlot.standalone();
    private final DataSlot sellCoinsTop = DataSlot.standalone();
    private final DataSlot exchangeInput = DataSlot.standalone();
    private final DataSlot exchangeCount = DataSlot.standalone();
    private final DataSlot credit = DataSlot.standalone();
    private final DataSlot remainingLow = DataSlot.standalone();
    private final DataSlot remainingHigh = DataSlot.standalone();
    private final DataSlot salesLow = DataSlot.standalone();
    private final DataSlot salesHigh = DataSlot.standalone();
    private final DataSlot settings = DataSlot.standalone();
    private final DataSlot players = DataSlot.standalone();
    private final DataSlot scale = DataSlot.standalone();
    private final DataSlot exceedsCap = DataSlot.standalone();
    private final List<DataSlot> stock = new ArrayList<>();
    private final DataSlot plantingLimit = DataSlot.standalone();
    private final DataSlot compostCount = DataSlot.standalone();
    private final DataSlot compostRatio = DataSlot.standalone();
    private final DataSlot compostFoodRatio = DataSlot.standalone();

    public TradeMenu(int id, Inventory inventory, TradePostView view)
    {
        this(id, inventory, view, ContainerLevelAccess.NULL, null, null, null);
    }

    TradeMenu(int id, Inventory inventory, TradePostView view, ContainerLevelAccess access,
              TradePostBlockEntity post, TradeValueTable.Values values, MerchantEntity merchant)
    {
        super(ModMenus.TRADE_POST.get(), id);
        this.view = view;
        this.owner = inventory.player;
        this.access = access;
        this.post = post;
        this.tradePos = post != null ? post.getBlockPos() : merchant != null ? merchant.campPos() : null;
        this.merchant = merchant;
        this.values = values;

        for (int i = 0; i < INPUT_SIZE; i++)
        {
            addSlot(new Slot(input, i, 185 + i * 20, 57)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    // Only the server has the current value table, including data-pack overrides.
                    return values == null || saleBundle(stack) != null || (view.tier() == TradeTier.STEEL
                        && (isRottenCompost(stack) || FoodCapability.isRotten(stack)));
                }
            });
        }
        for (int i = 0; i < TRAY_SIZE; i++)
        {
            addSlot(new Slot(tray, i, 185 + i % 6 * 20, 105 + i / 6 * 18)
            {
                @Override
                public boolean mayPlace(ItemStack stack)
                {
                    return false;
                }
            });
        }
        for (int row = 0; row < 3; row++)
        {
            for (int col = 0; col < 9; col++)
            {
                addSlot(new Slot(inventory, 9 + row * 9 + col, 80 + col * 18, 154 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++)
        {
            addSlot(new Slot(inventory, col, 80 + col * 18, 212));
        }
        addDataSlot(status);
        addDataSlot(sellCount);
        addDataSlot(sellCoinsLow);
        addDataSlot(sellCoinsHigh);
        addDataSlot(sellCoinsTop);
        addDataSlot(exchangeInput);
        addDataSlot(exchangeCount);
        addDataSlot(credit);
        addDataSlot(remainingLow);
        addDataSlot(remainingHigh);
        addDataSlot(salesLow);
        addDataSlot(salesHigh);
        addDataSlot(settings);
        addDataSlot(players);
        scale.set(TradeLimitCalculator.FULL_SCALE);
        addDataSlot(scale);
        addDataSlot(exceedsCap);
        addDataSlot(plantingLimit);
        addDataSlot(compostCount);
        compostRatio.set(1);
        addDataSlot(compostRatio);
        compostFoodRatio.set(4);
        addDataSlot(compostFoodRatio);
        for (var offer : view.offers())
        {
            final var amount = DataSlot.standalone();
            amount.set(offer.item().equals(ModItems.MASTER_ALLOY_BLUEPRINT.getId()) ? -1 : offer.stock());
            stock.add(addDataSlot(amount));
        }
    }

    public TradePostView view() { return view; }
    public int sellCount() { return sellCount.get(); }
    public long sellHalfCents()
    {
        return ((long) (sellCoinsTop.get() & LOW_MASK) << 32)
            | Integer.toUnsignedLong(unpack(sellCoinsLow, sellCoinsHigh));
    }
    public int creditHalfCents() { return credit.get(); }
    public int remainingCoins() { return unpack(remainingLow, remainingHigh); }
    public int monthlySales() { return unpack(salesLow, salesHigh); }
    public int onlinePlayers() { return players.get() & LOW_MASK; }
    public int playerScale() { return scale.get(); }
    public boolean overQuota() { return exceedsCap.get() != 0; }
    public boolean quotaClosesShop() { return remainingCoins() == 0 && (settings.get() & STOPS_ALL) != 0; }
    public TradeLimitCalculator.Mode limitMode() { return TradeLimitCalculator.Mode.values()[settings.get() & 3]; }
    public TradeLimitCalculator.Rate saleRate() { return TradeLimitCalculator.Rate.values()[(settings.get() >> 2) & 3]; }
    public int buyPrice(int base) { return TradeLimitCalculator.scaleUp(base, enabledScale(TradeLimitCalculator.BUY)); }
    public int bundleSize(int base) { return TradeLimitCalculator.scaleUp(base, enabledScale(TradeLimitCalculator.COUNT)); }
    public int stock(int index) { return stock.get(index).get(); }
    public boolean plantingLimited(int index)
    {
        return plantingLimit.get() != 0 && view.offers().get(index).planting();
    }
    public int compostCount() { return compostCount.get(); }
    public int compostRatio() { return compostRatio.get(); }
    public int compostFoodRatio() { return compostFoodRatio.get(); }
    public int quotedPurchase(int index)
    {
        return BUY_REQUEST | (index << PURCHASE_PRICE_BITS) | buyPrice(view.offers().get(index).coins());
    }

    /** Confirm the displayed quote even if the market changes while the click is in flight. */
    public int quotedAction(int action)
    {
        return switch (action)
        {
            case SELL -> saleRequest(sellCount(), sellHalfCents());
            default -> action;
        };
    }

    private static int saleRequest(int count, long halfCents)
    {
        return Integer.MIN_VALUE | ((31 * Long.hashCode(halfCents) + count) & Integer.MAX_VALUE);
    }

    public long bundlePrice(int base, int demandBonus)
    {
        return TradeLimitCalculator.payout(saleRate(), (long) base * TradeCurrency.CENTS_PER_COIN * (100 + demandBonus),
            enabledScale(TradeLimitCalculator.PAYOUT));
    }

    private int enabledScale(int flag)
    {
        return (settings.get() & (flag << 4)) != 0 ? playerScale() : TradeLimitCalculator.FULL_SCALE;
    }

    private static int unpack(DataSlot low, DataSlot high)
    {
        return (high.get() << 16) | (low.get() & LOW_MASK);
    }

    private static void pack(DataSlot low, DataSlot high, int value)
    {
        low.set((short) value);
        high.set((short) (value >> 16));
    }
    public int exchangeInput() { return exchangeInput.get(); }
    public int exchangeCount() { return exchangeCount.get(); }

    public Component statusMessage()
    {
        return Component.translatable("trade.vaporeora.post.status." + switch (status.get())
        {
            case 1 -> "success";
            case 2 -> "funds";
            case 3 -> "quantity";
            case 4 -> "freshness";
            case 5 -> "stars";
            case 6 -> "tray_full";
            case 7 -> "unavailable";
            case 8 -> "overflow";
            case 9 -> "credit";
            case 10 -> "quota";
            case 11 -> "quota_closed";
            case 12 -> "quote_changed";
            case 13 -> "sold_out";
            case 14 -> "planting_limit";
            default -> "ready";
        });
    }

    public int statusColor()
    {
        return switch (status.get())
        {
            case 0 -> 0xFFB8A98A;
            case 1, 8, 9 -> 0xFFBACC99;
            default -> 0xFFF0AA87;
        };
    }

    @Override
    public void broadcastChanges()
    {
        if (values != null && owner instanceof ServerPlayer player)
        {
            final long ticks = Calendars.get(player.level()).getTicks();
            final var market = market(player);
            final var terms = market.terms();
            final Batch sales = planBatch(false, ticks, terms);
            final Batch swaps = planBatch(true, ticks, terms);
            final int barterScale = Config.TRADE_SCALE_BARTER.get() ? terms.scale() : TradeLimitCalculator.FULL_SCALE;
            final var steel = values.steelTrades();
            final int ratio = TradeLimitCalculator.scaleUp(steel.rottenFoodPerCompost(), barterScale);
            final int rottenRatio = TradeLimitCalculator.scaleUp(steel.rottenCompostPerCompost(), barterScale);
            compostRatio.set(rottenRatio);
            compostFoodRatio.set(ratio);
            compostCount.set(planCompost(ratio, rottenRatio).inputCount());
            final var inventory = TradeStockData.get(player.serverLevel());
            plantingLimit.set(TradeSession.boughtPlantingToday(player, view.day()) ? 1 : 0);
            for (int i = 0; i < stock.size(); i++)
                stock.get(i).set(available(player, inventory, view.offers().get(i)));
            sellCount.set(sales.inputCount());
            pack(sellCoinsLow, sellCoinsHigh, (int) sales.resultCount());
            sellCoinsTop.set((short) (sales.resultCount() >>> 32));
            exchangeInput.set(swaps.inputCount());
            exchangeCount.set((int) swaps.resultCount());
            credit.set(market.remainder());
            pack(remainingLow, remainingHigh, terms.remaining());
            pack(salesLow, salesHigh, terms.sales());
            settings.set(terms.mode().ordinal() | (terms.rate().ordinal() << 2) | (terms.flags() << 4)
                | (terms.stopsAll() ? STOPS_ALL : 0));
            players.set((short) Math.min(LOW_MASK, terms.players()));
            scale.set(terms.scale());
            exceedsCap.set(sales.inputCount() > 0 && !terms.accepts(
                TradeLimitCalculator.settle(sales.resultCount(), market.remainder()).coins()) ? 1 : 0);
        }
        super.broadcastChanges();
    }

    private TradeValueTable.Bundle saleBundle(ItemStack stack)
    {
        if (stack.isEmpty() || isRottenCompost(stack)) return null;
        if (view.tier() == TradeTier.WILD)
            return TradePostView.isAnimalProduct(stack.getItem()) ? values.bundle(stack) : null;
        if (!TradePostView.isCrop(stack.getItem())) return values.bundle(stack);
        final var demand = view.cropDemand(stack.getItem());
        return demand == null ? null : new TradeValueTable.Bundle(demand.count(), demand.coins());
    }

    @Override
    public boolean clickMenuButton(Player player, int request)
    {
        if (!(player instanceof ServerPlayer server) || player.containerMenu != this || !stillValid(player))
        {
            return false;
        }

        final boolean purchase = request >= BUY_REQUEST;
        final int action = request < 0 ? SELL : purchase ? BUY : request;
        if (action < BUY || action > COMPOST || (action == BUY && !purchase)) return false;
        if (view.tier() == TradeTier.WILD && (action == EXCHANGE || action == COMPOST)) return false;
        final var market = market(server);
        final int index = action == BUY ? (request ^ BUY_REQUEST) >>> PURCHASE_PRICE_BITS : -1;
        if (index >= view.offers().size()) return false;
        final boolean recommendation = index >= 0 && view.offers().get(index).item().equals(ModItems.TRADE_RECOMMENDATION.getId());
        if (market.terms().blocksOtherTrades() && !recommendation)
        {
            status.set(11);
        }
        else if (action == BUY)
        {

            final var offer = view.offers().get(index);
            final int price = recommendation ? 0 : market.terms().buyPrice(offer.coins());
            if ((request & LOW_MASK) != price) status.set(12);
            else buy(server, offer, price);
        }
        else if (action == COMPOST)
        {
            barter(server, market.terms());
        }
        else
        {
            handIn(server, action == EXCHANGE, market, request);
        }
        broadcastChanges();
        return true;
    }

    private record Market(TradeRegionData data, TradeRegionData.Region region, TradeRegionData.Account account,
                          TradeLimitCalculator.Terms terms, int remainder) {}

    private Market market(ServerPlayer player)
    {
        final var level = player.serverLevel();
        final var data = TradeRegionData.get(level);
        final var region = TradeRegionData.Region.at(level, tradePos, Config.TRADE_REGION_SIZE.get());
        final var account = data.account(region, TradeRegionData.Window.current(level));
        final int personalSales = account.sales(player.getUUID());
        final var terms = TradeLimitCalculator.terms(level, region, account, personalSales);
        // The old player-wide credit follows the player to their first successful regional sale.
        final int remainder = personalSales == 0 ? 2 * TradeSession.legacyCreditCents(player)
            : account.remainder(player.getUUID());
        return new Market(data, region, account, terms, remainder);
    }

    private int available(ServerPlayer player, TradeStockData inventory, TradeCatalog.Offer offer)
    {
        if (offer.item().equals(ModItems.MASTER_ALLOY_BLUEPRINT.getId()) && !WootzCityMapItem.hasUsed(player))
            return -1;
        if (offer.item().equals(ModItems.TRADE_RECOMMENDATION.getId()))
            return post != null && post.readyForPromotion(player, view.tier()) ? 1 : -1;
        return inventory.remaining(tradePos, view.day(), offer);
    }

    private void buy(ServerPlayer player, TradeCatalog.Offer offer, int price)
    {
        if (offer.planting() && TradeSession.boughtPlantingToday(player, view.day()))
        {
            status.set(14);
            return;
        }
        final var inventory = TradeStockData.get(player.serverLevel());
        final int remaining = available(player, inventory, offer);
        if (remaining <= 0)
        {
            status.set(remaining == 0 ? 13 : 7);
            return;
        }
        final boolean recommendation = offer.item().equals(ModItems.TRADE_RECOMMENDATION.getId());
        final var stack = recommendation && post != null ? post.issueRecommendation(player, view.tier())
            : new ItemStack(BuiltInRegistries.ITEM.get(offer.item()), offer.count());
        if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize())
        {
            status.set(7);
            return;
        }
        if (FoodCapability.get(stack) != null) FoodCapability.setCreatedNow(stack);
        final var result = copyTray();
        if (insert(result, stack, stack.getCount()) > 0)
        {
            status.set(6);
            return;
        }
        if (!recommendation && !TradeCurrency.tryPay(player, (long) price * TradeCurrency.CENTS_PER_COIN))
        {
            status.set(2);
            return;
        }
        if (!recommendation) inventory.recordPurchase(tradePos, view.day(), offer);
        if (offer.planting()) TradeSession.recordPlantingPurchase(player, view.day());
        deliver(result);
    }

    private static boolean isRottenCompost(ItemStack stack)
    {
        return stack.is(BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tfc", "rotten_compost")));
    }

    private Batch planCompost(int foodRatio, int rottenRatio)
    {
        final int[] consumption = new int[INPUT_SIZE];
        if (view.tier() != TradeTier.STEEL) return new Batch(consumption, 0, 0, 7);
        int food = 0;
        int rotten = 0;
        for (int i = 0; i < INPUT_SIZE; i++)
        {
            final var stack = input.getItem(i);
            if (isRottenCompost(stack)) rotten += stack.getCount();
            else if (FoodCapability.isRotten(stack)) food += stack.getCount();
        }
        int foodUsed = food - food % foodRatio;
        int rottenUsed = rotten - rotten % rottenRatio;
        final int output = foodUsed / foodRatio + rottenUsed / rottenRatio;
        for (int i = 0; i < INPUT_SIZE; i++)
        {
            final var stack = input.getItem(i);
            if (isRottenCompost(stack))
            {
                consumption[i] = Math.min(rottenUsed, stack.getCount());
                rottenUsed -= consumption[i];
            }
            else if (FoodCapability.isRotten(stack))
            {
                consumption[i] = Math.min(foodUsed, stack.getCount());
                foodUsed -= consumption[i];
            }
        }
        return new Batch(consumption, output, output, 3);
    }

    private void barter(ServerPlayer player, TradeLimitCalculator.Terms terms)
    {
        final int multiplier = Config.TRADE_SCALE_BARTER.get() ? terms.scale() : TradeLimitCalculator.FULL_SCALE;
        final var steel = values.steelTrades();
        final var batch = planCompost(TradeLimitCalculator.scaleUp(steel.rottenFoodPerCompost(), multiplier),
            TradeLimitCalculator.scaleUp(steel.rottenCompostPerCompost(), multiplier));
        if (batch.inputCount() == 0)
        {
            status.set(batch.failure());
            return;
        }
        final var result = copyTray();
        final var overflow = new ArrayList<ItemStack>();
        stageOutput(result, overflow, new ItemStack(BuiltInRegistries.ITEM.get(TradeCatalog.COMPOST)), batch.inputCount());
        for (int i = 0; i < INPUT_SIZE; i++)
            if (batch.consumption()[i] > 0) input.removeItem(i, batch.consumption()[i]);
        deliver(result);
        if (!overflow.isEmpty())
        {
            overflow.forEach(player.getInventory()::placeItemBackInInventory);
            status.set(8);
        }
    }

    private record SaleGroup(Item item, int multiplier, TradeValueTable.Bundle bundle, int percent) {}

    private record Batch(int[] consumption, int inputCount, long resultCount, int failure) {}

    private Batch planBatch(boolean exchange, long ticks, TradeLimitCalculator.Terms terms)
    {
        final int[] consumption = new int[INPUT_SIZE];
        final var groups = new LinkedHashMap<SaleGroup, List<Integer>>();
        int taken = 0;
        long result = 0;
        int failure = 3;
        for (int i = 0; i < INPUT_SIZE; i++)
        {
            final var stack = input.getItem(i);
            final var bundle = saleBundle(stack);
            if (bundle == null) continue;
            final boolean crop = TradePostView.isCrop(stack.getItem());
            final int percent = TradeSession.freshnessPercent(stack, crop, view, ticks, values);
            if (percent == 0)
            {
                failure = 4;
                continue;
            }
            final var quality = crop ? TradeQuality.NONE : TradeProduct.quality(stack);
            if (!exchange)
            {
                final var key = new SaleGroup(stack.getItem(), TradeSession.saleMultiplier(values, view.tier(), quality),
                    bundle, percent);
                groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(i);
                continue;
            }
            final int factor = view.exchangeCount(quality);
            if (factor == 0)
            {
                if (failure == 3) failure = 5;
                continue;
            }
            consumption[i] = stack.getCount();
            taken += consumption[i];
            result += consumption[i] * factor;
        }
        for (var entry : groups.entrySet())
        {
            final var key = entry.getKey();
            final var slots = entry.getValue();
            final int total = slots.stream().mapToInt(i -> input.getItem(i).getCount()).sum();
            final int bundleSize = terms.bundleSize(key.bundle().count());
            final int bundles = total / bundleSize;
            int remaining = bundles * bundleSize;
            taken += remaining;
            result += (long) bundles * key.bundle().value() * key.percent()
                * key.multiplier() * (100 + view.demandBonus(key.item()));
            for (int i : slots)
            {
                consumption[i] = Math.min(remaining, input.getItem(i).getCount());
                remaining -= consumption[i];
            }
        }
        // The dynamic tier prices the whole sale once, even when several goods are delivered together.
        return new Batch(consumption, taken, !exchange && taken > 0 ? terms.payout(result) : result, failure);
    }

    private void handIn(ServerPlayer player, boolean exchange, Market market, int request)
    {
        if (!exchange && market.terms().remaining() == 0)
        {
            status.set(10);
            return;
        }
        final Batch batch = planBatch(exchange, Calendars.get(player.level()).getTicks(), market.terms());
        if (batch.inputCount() == 0)
        {
            status.set(batch.failure());
            return;
        }
        if (request < 0 && saleRequest(batch.inputCount(), batch.resultCount()) != request)
        {
            status.set(12);
            return;
        }
        final var credit = exchange ? null : TradeLimitCalculator.settle(batch.resultCount(), market.remainder());
        if (credit != null && !market.terms().accepts(credit.coins()))
        {
            status.set(10);
            return;
        }
        final var result = copyTray();
        final List<ItemStack> overflow = new ArrayList<>();
        stagePayout(batch, credit, result, overflow);
        for (int i = 0; i < INPUT_SIZE; i++)
        {
            if (batch.consumption()[i] > 0) input.removeItem(i, batch.consumption()[i]);
        }
        deliver(result);
        if (credit != null)
        {
            market.data().recordSale(market.region(), market.account(), player.getUUID(), credit.coins(), credit.remainder());
            TradeSession.clearLegacyCredit(player);
            if (credit.coins() == 0) status.set(9);
        }
        if (!overflow.isEmpty())
        {
            overflow.forEach(player.getInventory()::placeItemBackInInventory);
            status.set(8);
        }
    }

    private void stagePayout(Batch batch, TradeLimitCalculator.Settlement credit, List<ItemStack> result,
                             List<ItemStack> overflow)
    {
        if (credit != null)
        {
            TradeCurrency.forEachPayoutStack(credit.coins(),
                stack -> stageOutput(result, overflow, stack, stack.getCount()));
            return;
        }
        for (int i = 0; i < INPUT_SIZE; i++)
        {
            final int count = batch.consumption()[i];
            if (count == 0) continue;
            final var product = input.getItem(i);
            final int amount = count * view.exchangeCount(TradeProduct.quality(product));
            stageOutput(result, overflow, TradeProduct.ordinary(product, 1), amount);
        }
    }

    private void stageOutput(List<ItemStack> result, List<ItemStack> overflow, ItemStack product, int count)
    {
        for (int remaining = insert(result, product, count); remaining > 0;)
        {
            final int size = Math.min(remaining, product.getMaxStackSize());
            overflow.add(product.copyWithCount(size));
            remaining -= size;
        }
    }

    private List<ItemStack> copyTray()
    {
        final List<ItemStack> copy = new ArrayList<>(TRAY_SIZE);
        for (int i = 0; i < TRAY_SIZE; i++) copy.add(tray.getItem(i).copy());
        return copy;
    }

    /** Fill existing stacks first, preserving all item components and stack limits. */
    private int insert(List<ItemStack> slots, ItemStack product, int remaining)
    {
        final int limit = Math.min(product.getMaxStackSize(), tray.getMaxStackSize());
        for (ItemStack stack : slots)
        {
            if (remaining == 0) return 0;
            if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, product)) continue;
            final int moved = Math.min(remaining, Math.max(0, limit - stack.getCount()));
            stack.grow(moved);
            remaining -= moved;
        }
        for (int i = 0; i < slots.size() && remaining > 0; i++)
        {
            if (!slots.get(i).isEmpty()) continue;
            final int moved = Math.min(limit, remaining);
            slots.set(i, product.copyWithCount(moved));
            remaining -= moved;
        }
        return remaining;
    }

    private void deliver(List<ItemStack> outputs)
    {
        for (int i = 0; i < outputs.size(); i++)
        {
            tray.setItem(i, outputs.get(i));
        }
        status.set(1);
        if (merchant != null) merchant.playSound(SoundEvents.WANDERING_TRADER_YES, 1.0F, 1.0F);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        final Slot source = slots.get(index);
        final var stack = source.getItem();
        if (stack.isEmpty()) return ItemStack.EMPTY;
        final var original = stack.copy();
        final boolean moved = index < FIRST_INVENTORY_SLOT
            ? moveItemStackTo(stack, FIRST_INVENTORY_SLOT, slots.size(), true)
            : moveItemStackTo(stack, 0, INPUT_SIZE, false);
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
            clearContainer(player, tray);
        }
    }

    @Override
    public boolean stillValid(Player player)
    {
        if (player.level().isClientSide()) return true;
        return merchant != null && merchant.level() == player.level() && merchant.isAlive()
            && player.canInteractWithEntity(merchant, 4.0)
            && values == TradeValueTable.current()
            && view.day() == Calendars.get(player.level()).getTotalCalendarDays()
            && (view.tier() == TradeTier.WILD
                ? merchant.isWildTrading(view.day())
                : post != null && post.isOperational() && access.evaluate((level, pos) -> level == player.level() && level.getBlockEntity(pos) == post, false));
    }

    boolean isTradingWith(MerchantEntity trader)
    {
        return merchant == trader;
    }

    boolean isForShop(TradePostBlockEntity shop)
    {
        return post == shop;
    }
}
