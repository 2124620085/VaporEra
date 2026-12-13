package com.vaporeora.vaporeoramod.content.agriculture.compost;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

public final class CompostTowerTopBlock extends Block implements EntityBlock
{
    public static final MapCodec<CompostTowerTopBlock> CODEC = simpleCodec(CompostTowerTopBlock::new);

    public CompostTowerTopBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected MapCodec<CompostTowerTopBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CompostTowerPowerPort(pos, state);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return level.getBlockState(pos.below()).is(ModBlocks.COMPOST_TOWER.get());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        return CompostTowerBlock.useTowerItem(stack, level, pos.below(), player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        return CompostTowerBlock.openTower(level, pos.below(), player);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide && player.isCreative() && level.getBlockState(pos.below()).is(ModBlocks.COMPOST_TOWER.get()))
        {
            level.destroyBlock(pos.below(), false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston)
    {
        if (!level.isClientSide && !replacement.is(this) && level.getBlockState(pos.below()).is(ModBlocks.COMPOST_TOWER.get()))
        {
            level.destroyBlock(pos.below(), true);
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos, Player player)
    {
        return new ItemStack(ModBlocks.COMPOST_TOWER.get());
    }
}
