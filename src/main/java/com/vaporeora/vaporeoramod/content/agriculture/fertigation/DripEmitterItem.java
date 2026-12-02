package com.vaporeora.vaporeoramod.content.agriculture.fertigation;

import com.vaporeora.vaporeoramod.content.smoke.SmokeBlockItem;
import net.minecraft.world.level.block.Block;

/**
 * Block item for the combined copper pipe + drip emitter block.
 *
 * The default placement path is all that is needed now: the block connects
 * to adjacent pipes by itself instead of hanging below a separate pipe.
 */
public class DripEmitterItem extends SmokeBlockItem
{
    public DripEmitterItem(Block block, Properties properties, String... tooltipKeys)
    {
        super(block, properties, tooltipKeys);
    }
}
