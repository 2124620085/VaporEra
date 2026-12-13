package com.vaporeora.vaporeoramod.content.agriculture.compost;

import javax.annotation.Nullable;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.content.agriculture.niter.FluidContainerHelper;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

public final class CompostTowerBlock extends BaseEntityBlock
{
    public static final MapCodec<CompostTowerBlock> CODEC = simpleCodec(CompostTowerBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;

    public CompostTowerBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected MapCodec<CompostTowerBlock> codec()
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
        final Level level = context.getLevel();
        final BlockPos above = context.getClickedPos().above();
        if (!level.isInWorldBounds(above) || !level.getBlockState(above).canBeReplaced(context))
        {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack)
    {
        if (!level.isClientSide)
        {
            level.setBlock(pos.above(), ModBlocks.COMPOST_TOWER_TOP.get().defaultBlockState(), Block.UPDATE_ALL);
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
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(LIT) || random.nextInt(3) != 0)
        {
            return;
        }
        final Direction side = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        final double height = 0.35 + random.nextDouble() * 1.35;
        final BlockPos adjacent = (height < 1 ? pos : pos.above()).relative(side);
        if (!level.isEmptyBlock(adjacent))
        {
            return;
        }
        final double offset = (random.nextDouble() - 0.5) * 0.7;
        final int dx = side.getStepX();
        final int dz = side.getStepZ();
        level.addParticle(ParticleTypes.CLOUD,
            pos.getX() + 0.5 + dx * 0.53 + dz * offset, pos.getY() + height,
            pos.getZ() + 0.5 + dz * 0.53 + dx * offset, dx * 0.035, 0, dz * 0.035);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CompostTowerBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide ? null
            : createTickerHelper(type, ModBlockEntities.COMPOST_TOWER.get(), (world, pos, blockState, tower) -> tower.serverTick());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        return useTowerItem(stack, level, pos, player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        return openTower(level, pos, player);
    }

    static ItemInteractionResult useTowerItem(ItemStack stack, Level level, BlockPos pos, Player player, InteractionHand hand)
    {
        if (!(level.getBlockEntity(pos) instanceof CompostTowerBlockEntity tower))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (stack.is(ItemTags.HOES) || stack.is(ItemTags.SHOVELS))
        {
            if (!level.isClientSide && tower.tryTurn())
            {
                stack.hurtAndBreak(1, player,
                    hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1, 1);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (FluidContainerHelper.hasFluid(stack, Fluids.WATER, CompostTowerBlockEntity.CONTAINER_WATER))
        {
            if (!level.isClientSide && tower.fillWater(player, hand, stack))
            {
                level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1, 1);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    static InteractionResult openTower(Level level, BlockPos pos, Player player)
    {
        if (level.getBlockEntity(pos) instanceof CompostTowerBlockEntity tower)
        {
            if (!level.isClientSide)
            {
                player.openMenu(tower);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean movedByPiston)
    {
        if (!level.isClientSide && !replacement.is(this))
        {
            if (level.getBlockEntity(pos) instanceof CompostTowerBlockEntity tower)
            {
                tower.dropContents();
            }
            if (level.getBlockState(pos.above()).is(ModBlocks.COMPOST_TOWER_TOP.get()))
            {
                level.removeBlock(pos.above(), false);
            }
        }
        super.onRemove(state, level, pos, replacement, movedByPiston);
    }
}
