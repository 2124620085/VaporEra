package com.vaporeora.vaporeoramod.content.converting;

import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Second-layer center marker of the large converting furnace. It renders nothing and
 * forwards interactions to the lower block.
 */
public class ConvertingFurnaceTopBlock extends Block
{
    public static final MapCodec<ConvertingFurnaceTopBlock> CODEC = simpleCodec(ConvertingFurnaceTopBlock::new);

    private static final VoxelShape SHAPE = Shapes.block();

    public ConvertingFurnaceTopBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<ConvertingFurnaceTopBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (level.getBlockEntity(pos.below()) instanceof ConvertingFurnaceBlockEntity furnace)
        {
            if (!level.isClientSide)
            {
                player.openMenu(furnace);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (level.getBlockEntity(pos.below()) instanceof ConvertingFurnaceBlockEntity furnace)
        {
            if (!level.isClientSide)
            {
                player.openMenu(furnace);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide)
        {
            final BlockPos below = pos.below();
            if (level.getBlockState(below).is(ModBlocks.CONVERTING_FURNACE.get()))
            {
                level.destroyBlock(below, !player.isCreative());
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
