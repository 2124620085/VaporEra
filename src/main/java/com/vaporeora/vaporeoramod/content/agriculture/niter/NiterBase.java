package com.vaporeora.vaporeoramod.content.agriculture.niter;

import net.dries007.tfc.common.TFCTags;
import net.dries007.tfc.util.Helpers;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The niter pile/field needs a soil base. TFC grass can spread under a field,
 * so both dirt and grass are accepted; otherwise the field would break when
 * the supporting dirt turns grassy.
 */
public final class NiterBase
{
    public static boolean isValid(BlockState state)
    {
        return Helpers.isBlock(state, TFCTags.Blocks.DIRT) || Helpers.isBlock(state, TFCTags.Blocks.GRASS);
    }

    private NiterBase() {}
}
