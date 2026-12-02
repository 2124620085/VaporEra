package com.vaporeora.vaporeoramod.content.minesupport;

import net.minecraft.core.Direction;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;

/**
 * One item per tier, matching TFC's support item behaviour:
 * clicking a top/bottom face places the decorative pillar, clicking a side
 * face places the functional horizontal beam.
 */
public class MineSupportItem extends StandingAndWallBlockItem
{
    private final MineSupportTier tier;

    public MineSupportItem(Block standingBlock, Block wallBlock, MineSupportTier tier, Item.Properties properties, Direction attachmentDirection)
    {
        super(standingBlock, wallBlock, properties, attachmentDirection);
        this.tier = tier;
    }

    public MineSupportTier getTier()
    {
        return tier;
    }

    @Override
    public String getDescriptionId()
    {
        return "item.vaporeora." + tier.id() + "_support";
    }
}
