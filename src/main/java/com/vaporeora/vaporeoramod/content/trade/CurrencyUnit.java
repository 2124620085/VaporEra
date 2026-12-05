package com.vaporeora.vaporeoramod.content.trade;

import com.vaporeora.vaporeoramod.registry.ModItems;
import java.util.function.Supplier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public enum CurrencyUnit
{
    HUNDRED(ModItems.TRADE_COIN_100, 100),
    TEN(ModItems.TRADE_COIN_10, 10),
    ONE(ModItems.TRADE_COIN_1, 1);

    private final int coins;
    private final Supplier<Item> item;

    CurrencyUnit(Supplier<Item> item, int coins)
    {
        this.coins = coins;
        this.item = item;
    }

    public int coins()
    {
        return coins;
    }

    public boolean accepts(ItemStack stack)
    {
        return stack.is(payoutItem());
    }

    public Item payoutItem()
    {
        return item.get();
    }
}
