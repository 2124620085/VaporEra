package com.vaporeora.vaporeoramod.content.tool;

import net.minecraft.world.item.Item;

/**
 * Marker for fueled tools. Implementing this interface makes the item
 * recognized by the oil filler and the GT6-style drop collector; each tool also
 * provides the headless item it turns into when its durability is exhausted.
 */
public interface PoweredTool
{
    Item headlessItem();
}
