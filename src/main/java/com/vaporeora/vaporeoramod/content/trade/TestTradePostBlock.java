package com.vaporeora.vaporeoramod.content.trade;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class TestTradePostBlock extends Block
{
    public TestTradePostBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!level.isClientSide())
        {
            player.openMenu(new SimpleMenuProvider(
                (id, inventory, viewer) -> new TestTradePostMenu(id, inventory, ContainerLevelAccess.create(level, pos)),
                Component.translatable("block.vaporeora.test_trade_post")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
