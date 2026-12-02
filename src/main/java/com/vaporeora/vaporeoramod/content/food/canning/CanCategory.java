package com.vaporeora.vaporeoramod.content.food.canning;

/** The five generic NBT/component can types. */
public enum CanCategory
{
    DAIRY,
    MEAT,
    VEGETABLE,
    BREAD,
    FRUIT;

    public boolean isFruit()
    {
        return this == FRUIT;
    }

    /** Meat, vegetables and fruit are wet-packed; bread and dairy may be dry-packed. */
    public boolean requiresPackingLiquid()
    {
        return this == MEAT || this == VEGETABLE || this == FRUIT;
    }
}
