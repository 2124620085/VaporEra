package com.vaporeora.vaporeoramod.content.smelting;

import javax.annotation.Nullable;
import com.mojang.serialization.MapCodec;

import com.vaporeora.vaporeoramod.content.FurnaceFootprint;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.dries007.tfc.client.particle.TFCParticles;
import net.dries007.tfc.util.Helpers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Two-block-tall reduction furnace. The lower block owns the model, block
 * entity and GUI; the upper marker only reserves collision space.
 */
public class SmeltingFurnaceBlock extends BaseEntityBlock
{
    public static final MapCodec<SmeltingFurnaceBlock> CODEC = simpleCodec(SmeltingFurnaceBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    private static final VoxelShape SHAPE = Shapes.block();

    public SmeltingFurnaceBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(FACING, Direction.NORTH)
            .setValue(LIT, false));
    }

    @Override
    public MapCodec<SmeltingFurnaceBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING, LIT);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        Direction facing = context.getHorizontalDirection().getOpposite();
        if (!context.getLevel().getBlockState(context.getClickedPos().above()).canBeReplaced(context)
            || !FurnaceFootprint.SMELTING.canPlace(context.getLevel(), context.getClickedPos(), facing))
        {
            return null;
        }
        return defaultBlockState()
            .setValue(FACING, facing)
            .setValue(LIT, false);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide)
        {
            level.setBlock(pos.above(), ModBlocks.SMELTING_FURNACE_TOP.get().defaultBlockState(), Block.UPDATE_ALL);
            FurnaceFootprint.SMELTING.fillFreeCells(level, pos, state);
        }
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror)
    {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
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
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new SmeltingFurnaceBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) ->
        {
            if (blockEntity instanceof SmeltingFurnaceBlockEntity furnace)
            {
                furnace.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace)
        {
            player.openMenu(furnace);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace)
        {
            player.openMenu(furnace);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT))
        {
            return;
        }

        // Smelting is not a toxic process here, but a working furnace still
        // shows a low plume from its crown.
        final int smoke = 2;
        if (random.nextInt(10) == 0)
        {
            final double x = pos.getX() + 0.5;
            final double y = pos.getY() + 2.77;
            final double z = pos.getZ() + 0.5;
            for (int i = 0; i < 1 + random.nextInt(2); i++)
            {
                level.addAlwaysVisibleParticle(
                    TFCParticles.SMOKES.get(smoke).get(),
                    x + Helpers.triangle(random) * 0.4,
                    y + random.nextDouble() * 0.4,
                    z + Helpers.triangle(random) * 0.4,
                    0.0, 0.06, 0.0
                );
            }
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston)
    {
        if (!level.isClientSide && state.getBlock() != newState.getBlock())
        {
            FurnaceFootprint.SMELTING.removeExtensions(level, pos, state);
            if (level.getBlockEntity(pos) instanceof SmeltingFurnaceBlockEntity furnace)
            {
                furnace.dropContents();
            }
            if (level.getBlockState(pos.above()).is(ModBlocks.SMELTING_FURNACE_TOP.get()))
            {
                level.removeBlock(pos.above(), false);
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
