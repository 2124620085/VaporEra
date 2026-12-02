package com.vaporeora.vaporeoramod.content.minesupport;

import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.wood.VerticalSupportBlock;

/**
 * A decorative version of TFC's vertical support.
 *
 * <p>It keeps TFC's placement, three-block auto-stacking and connection
 * behaviour, and it is added to {@code #tfc:support_beams} so horizontal
 * beams can use it as an end post. It deliberately has <b>no</b>
 * {@code tfc:support} data, so the pillar itself never provides a support
 * box; only the matching horizontal beam does.</p>
 */
public class DecorativeSupportPillarBlock extends VerticalSupportBlock
{
    public DecorativeSupportPillarBlock(ExtendedProperties properties)
    {
        super(properties);
    }
}
