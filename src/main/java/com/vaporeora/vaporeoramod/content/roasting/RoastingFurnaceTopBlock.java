package com.vaporeora.vaporeoramod.content.roasting;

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
 * Upper half of the two-block-tall roasting furnace. It has no model and no
 * block entity: the lower block renders the full model, while this block
 * reserves the upper space, provides collision and forwards interactions.
 */
public class RoastingFurnaceTopBlock extends Block
{
    public static final MapCodec<RoastingFurnaceTopBlock> CODEC = simpleCodec(RoastingFurnaceTopBlock::new);

    // Full chamber up to the roof, then the stepped roof and chimney. This
    // mirrors the upper half of the V3 two-block roasting furnace model.
    private static final VoxelShape SHAPE = Shapes.or(
        Block.box(0.0, 0.0, 0.0, 16.0, 10.0, 16.0),
        Block.box(2.0, 10.0, 2.0, 14.0, 11.0, 14.0),
        Block.box(3.5, 11.0, 3.5, 12.5, 13.0, 12.5),
        Block.box(4.5, 13.0, 4.5, 11.5, 14.0, 11.5),
        Block.box(5.0, 14.0, 5.0, 11.0, 15.0, 11.0),
        Block.box(4.5, 15.0, 4.5, 11.5, 16.0, 11.5)
    );

    public RoastingFurnaceTopBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<RoastingFurnaceTopBlock> codec()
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
        if (level.getBlockEntity(pos.below()) instanceof RoastingFurnaceBlockEntity furnace)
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
        if (level.getBlockEntity(pos.below()) instanceof RoastingFurnaceBlockEntity furnace)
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
            if (level.getBlockState(below).is(ModBlocks.ROASTING_FURNACE.get()))
            {
                // Breaking the upper half breaks the whole machine. The lower
                // block handles its own loot and inventory drops.
                level.destroyBlock(below, !player.isCreative());
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
