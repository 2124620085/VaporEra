package com.vaporeora.vaporeoramod.content.agriculture.niter;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.Config;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModFluids;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.client.particle.TFCParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A long-lived niter field. The block is a full block placed on TFC dirt; it
 * accumulates nitrate and grows a {@link RichNitrateSoilBlock} layer on its own
 * top face. The field has no GUI and no block item.
 */
public class NiterFieldBlock extends BaseEntityBlock
{
    public static final MapCodec<NiterFieldBlock> CODEC = simpleCodec(NiterFieldBlock::new);
    public static final IntegerProperty NITRATE = IntegerProperty.create("nitrate", 0, 3);
    public static final BooleanProperty WORKING = BooleanProperty.create("working");

    public NiterFieldBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(NITRATE, 0).setValue(WORKING, false));
    }

    @Override
    public MapCodec<NiterFieldBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(NITRATE, WORKING);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new NiterFieldBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) -> {
            if (blockEntity instanceof NiterFieldBlockEntity field)
            {
                field.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        // Some interaction paths reach useItemOn with an empty stack; make
        // sure the status is still readable without a GUI.
        if (stack.isEmpty())
        {
            showStatus(level, pos, player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        final boolean urine = FluidContainerHelper.hasFluid(stack, ModFluids.URINE_SOURCE.get(), 1000);
        final boolean turning = stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES);

        if (!level.isClientSide && level.getBlockEntity(pos) instanceof NiterFieldBlockEntity field)
        {
            if (urine && !field.isUrineDone())
            {
                if (FluidContainerHelper.drain(player, hand, stack, ModFluids.URINE_SOURCE.get(), 1000))
                {
                    field.applyUrine();
                    level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
                }
            }
            else if (turning && !field.isTurned())
            {
                field.applyTurn();
                if (!player.isCreative())
                {
                    stack.hurtAndBreak(1, player,
                        hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
                }
                level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1f, 1f);
            }
            else
            {
                // Holding something that is not an active care action: show
                // the status instead of silently consuming the click.
                showStatus(level, pos, player);
            }
        }
        // Consume other item uses too, so a block item cannot cover the field.
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        showStatus(level, pos, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    public static void showStatus(Level level, BlockPos pos, Player player)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof NiterFieldBlockEntity field)
        {
            player.displayClientMessage(field.getStatus(), true);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random)
    {
        if (!state.getValue(WORKING))
        {
            return;
        }
        if (random.nextInt(Math.max(1, Config.NITER_FIELD_SMOKE_INTERVAL.get())) != 0)
        {
            return;
        }

        int layers = 0;
        final BlockState top = level.getBlockState(pos.above());
        if (top.getBlock() instanceof RichNitrateSoilBlock)
        {
            layers = top.getValue(RichNitrateSoilBlock.LAYERS);
        }
        final double y = pos.getY() + 1.0 + layers * 2.0 / 16.0;
        level.addAlwaysVisibleParticle(TFCParticles.SMOKES.get(0).get(),
            pos.getX() + 0.5, y, pos.getZ() + 0.5, 0.0, 0.02, 0.0);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        return NiterBase.isValid(level.getBlockState(pos.below()));
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction facing, BlockState facingState, LevelAccessor level, BlockPos currentPos, BlockPos facingPos)
    {
        if (facing == Direction.DOWN && !NiterBase.isValid(facingState))
        {
            if (level instanceof Level realLevel)
            {
                dropRichSoil(realLevel, currentPos);
            }
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, facing, facingState, level, currentPos, facingPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        if (!level.isClientSide)
        {
            dropRichSoil(level, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    public static void dropRichSoil(Level level, BlockPos fieldPos)
    {
        final BlockPos topPos = fieldPos.above();
        final BlockState top = level.getBlockState(topPos);
        if (top.getBlock() instanceof RichNitrateSoilBlock)
        {
            final int layers = top.getValue(RichNitrateSoilBlock.LAYERS);
            if (layers > 0)
            {
                Block.popResource(level, topPos, new ItemStack(ModItems.NITER_SOIL.get(), layers));
            }
            level.removeBlock(topPos, false);
        }
    }

    public static void convertToDirt(Level level, BlockPos pos)
    {
        dropRichSoil(level, pos);
        final BlockState below = level.getBlockState(pos.below());
        if (NiterBase.isValid(below))
        {
            level.setBlockAndUpdate(pos, below);
        }
        else
        {
            level.removeBlock(pos, false);
        }
        level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1.0f, 1.0f);
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, net.minecraft.world.phys.HitResult target,
        LevelReader level, BlockPos pos, Player player)
    {
        return ItemStack.EMPTY;
    }
}
