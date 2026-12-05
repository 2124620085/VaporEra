package com.vaporeora.vaporeoramod.content.trade;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/** Currency operations run on the server thread against the player's main inventory and hotbar. */
public final class TradeCurrency
{
    public static final int CENTS_PER_COIN = 100;
    private static final CurrencyUnit[] UNITS = CurrencyUnit.values();

    public static long balance(Inventory inventory)
    {
        final int[] available = countIngots(inventory);
        long balance = 0;
        for (CurrencyUnit unit : UNITS)
        {
            balance += (long) available[unit.ordinal()] * unit.coins();
        }
        return balance;
    }

    /** Purchases round up to a whole coin. A failed payment leaves the inventory intact. */
    public static boolean tryPay(ServerPlayer player, long priceCents)
    {
        if (priceCents < 0)
        {
            throw new IllegalArgumentException("Negative price");
        }
        final long coinsDue = priceCents / CENTS_PER_COIN + (priceCents % CENTS_PER_COIN == 0 ? 0 : 1);
        final Inventory inventory = player.getInventory();
        final Payment payment = plan(coinsDue, countIngots(inventory));
        if (payment == null)
        {
            return false;
        }

        for (ItemStack stack : inventory.items)
        {
            final CurrencyUnit unit = unitOf(stack);
            if (unit != null)
            {
                final int index = unit.ordinal();
                final int count = Math.min(stack.getCount(), payment.ingots()[index]);
                stack.shrink(count);
                payment.ingots()[index] -= count;
            }
        }
        inventory.setChanged();
        giveCoins(player, payment.change());
        return true;
    }

    /** Pay out in descending denominations, dropping any overflow at the player. */
    public static void giveCoins(ServerPlayer player, long coins)
    {
        forEachPayoutStack(coins, player.getInventory()::placeItemBackInInventory);
    }

    static void forEachPayoutStack(long coins, java.util.function.Consumer<ItemStack> output)
    {
        if (coins < 0)
        {
            throw new IllegalArgumentException("Negative payout");
        }
        for (CurrencyUnit unit : UNITS)
        {
            long count = coins / unit.coins();
            coins %= unit.coins();
            if (count == 0)
            {
                continue;
            }
            final ItemStack ingots = new ItemStack(unit.payoutItem());
            while (count > 0)
            {
                final int stackSize = (int) Math.min(count, ingots.getMaxStackSize());
                output.accept(ingots.copyWithCount(stackSize));
                count -= stackSize;
            }
        }
    }

    /** Split a sale credit into physical coins and the remainder stored by the regional account. */
    public static Credit settleCredit(long payoutCents, int previousRemainder)
    {
        if (payoutCents < 0 || previousRemainder < 0 || previousRemainder >= CENTS_PER_COIN)
        {
            throw new IllegalArgumentException("Invalid sale credit");
        }
        final int cents = (int) (payoutCents % CENTS_PER_COIN) + previousRemainder;
        return new Credit(payoutCents / CENTS_PER_COIN + cents / CENTS_PER_COIN, cents % CENTS_PER_COIN);
    }

    static Payment plan(long coinsDue, int[] available)
    {
        final int[] used = new int[UNITS.length];
        long remaining = coinsDue;
        for (CurrencyUnit unit : UNITS)
        {
            final int index = unit.ordinal();
            used[index] = (int) Math.min(available[index], remaining / unit.coins());
            remaining -= (long) used[index] * unit.coins();
        }
        if (remaining == 0)
        {
            return new Payment(used, 0);
        }

        // The denominations divide each other. The smallest unused ingot covers the shortfall.
        // Returning every smaller ingot from the draft minimizes change.
        for (int index = UNITS.length - 1; index >= 0; index--)
        {
            if (used[index] < available[index])
            {
                used[index]++;
                return new Payment(used, UNITS[index].coins() - remaining);
            }
            remaining += (long) used[index] * UNITS[index].coins();
            used[index] = 0;
        }
        return null;
    }

    private static int[] countIngots(Inventory inventory)
    {
        final int[] available = new int[UNITS.length];
        for (ItemStack stack : inventory.items)
        {
            final CurrencyUnit unit = unitOf(stack);
            if (unit != null)
            {
                available[unit.ordinal()] += stack.getCount();
            }
        }
        return available;
    }

    private static CurrencyUnit unitOf(ItemStack stack)
    {
        for (CurrencyUnit unit : UNITS)
        {
            if (unit.accepts(stack))
            {
                return unit;
            }
        }
        return null;
    }

    record Payment(int[] ingots, long change) {}

    public record Credit(long coins, int remainderCents) {}

    private TradeCurrency() {}
}
