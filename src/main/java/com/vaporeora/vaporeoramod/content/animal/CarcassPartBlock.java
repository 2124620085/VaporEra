package com.vaporeora.vaporeoramod.content.animal;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Occupies each cell touched by the carcass model and forwards interaction to its anchor. */
public final class CarcassPartBlock extends Block
{
    static final int RADIUS = 2;
    static final int MAX_Y = 2;
    private static final IntegerProperty X = IntegerProperty.create("anchor_x", 0, RADIUS * 2);
    private static final IntegerProperty Y = IntegerProperty.create("anchor_y", 0, MAX_Y);
    private static final IntegerProperty Z = IntegerProperty.create("anchor_z", 0, RADIUS * 2);

    public CarcassPartBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(X, RADIUS).setValue(Y, 0).setValue(Z, RADIUS));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(X, Y, Z);
    }

    static BlockState at(BlockPos offset)
    {
        return ModBlocks.CARCASS_PART.get().defaultBlockState()
            .setValue(X, offset.getX() + RADIUS).setValue(Y, offset.getY()).setValue(Z, offset.getZ() + RADIUS);
    }

    static BlockPos anchor(BlockState state, BlockPos pos)
    {
        return pos.offset(RADIUS - state.getValue(X), -state.getValue(Y), RADIUS - state.getValue(Z));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        final BlockPos anchor = anchor(state, pos);
        if (level.getBlockEntity(anchor) instanceof CarcassBlockEntity carcass && carcass.hasFullFootprint())
        {
            return CarcassGeometry.cellShape(CarcassGeometry.footprint(carcass.getSpecies(),
                carcass.getBlockState().getValue(CarcassBlock.FACING)), pos.subtract(anchor));
        }
        return Shapes.empty();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                               Player player, InteractionHand hand, BlockHitResult hit)
    {
        final BlockPos anchor = anchor(state, pos);
        final BlockState anchorState = level.getBlockState(anchor);
        if (anchorState.getBlock() instanceof CarcassBlock carcass)
        {
            return carcass.useItemOn(stack, anchorState, level, anchor, player, hand, hit.withPosition(anchor));
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        final BlockPos anchor = anchor(state, pos);
        final BlockState anchorState = level.getBlockState(anchor);
        if (anchorState.getBlock() instanceof CarcassBlock carcass)
        {
            return carcass.useWithoutItem(anchorState, level, anchor, player, hit.withPosition(anchor));
        }
        return InteractionResult.PASS;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state)
    {
        final BlockPos anchor = anchor(state, pos);
        return ModBlocks.CARCASS.get().getCloneItemStack(level, anchor, level.getBlockState(anchor));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        final BlockPos anchor = anchor(state, pos);
        if (!level.isClientSide && level.getBlockState(anchor).is(ModBlocks.CARCASS.get()))
        {
            level.destroyBlock(anchor, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving)
    {
        super.onRemove(state, level, pos, next, moving);
        if (!level.isClientSide && !state.is(next.getBlock()))
        {
            final BlockPos anchor = anchor(state, pos);
            if (level.getBlockState(anchor).is(ModBlocks.CARCASS.get()))
            {
                level.destroyBlock(anchor, true);
            }
        }
    }
}
