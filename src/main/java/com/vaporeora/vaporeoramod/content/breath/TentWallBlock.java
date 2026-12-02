package com.vaporeora.vaporeoramod.content.breath;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Canvas wall or roof of an oxygen tent. Breaking any shell block collapses
 * the whole tent back into its kit.
 */
public class TentWallBlock extends Block
{
    public static final MapCodec<TentWallBlock> CODEC = simpleCodec(TentWallBlock::new);

    public TentWallBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<TentWallBlock> codec()
    {
        return CODEC;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide && level instanceof ServerLevel serverLevel)
        {
            final OxygenTentBlockEntity tent = TentManager.tentForShell(serverLevel, pos);
            if (tent != null)
            {
                tent.collapse(player, true, true);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
