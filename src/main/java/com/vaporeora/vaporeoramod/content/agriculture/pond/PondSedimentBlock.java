package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.mojang.serialization.MapCodec;
import net.dries007.tfc.common.fluids.FluidProperty;
import net.dries007.tfc.common.fluids.IFluidLoggable;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.stream.Stream;
import java.util.Locale;

public final class PondSedimentBlock extends Block implements IFluidLoggable
{
    public enum Type implements StringRepresentable
    {
        BASIC, RICH_P, RICH_K, HARMFUL, FISH_FECES;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Type> TYPE = EnumProperty.create("type", Type.class);
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 4);
    private static final FluidProperty FLUID = FluidProperty.create("fluid",
        Stream.of(Fluids.EMPTY, Fluids.WATER, TFCFluids.RIVER_WATER.getId(), TFCFluids.SALT_WATER));
    private static final MapCodec<PondSedimentBlock> CODEC = simpleCodec(PondSedimentBlock::new);

    public PondSedimentBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLUID, FLUID.keyFor(Fluids.EMPTY))
            .setValue(TYPE, Type.BASIC).setValue(LAYERS, 1));
    }

    @Override
    protected MapCodec<PondSedimentBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FLUID, TYPE, LAYERS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        final int height = 3 * state.getValue(LAYERS);
        return box(0, 0, 0, 16, height, 16);
    }

    @Override
    public FluidProperty getFluidProperty()
    {
        return FLUID;
    }

    @Override
    public FluidState getFluidState(BlockState state)
    {
        return IFluidLoggable.super.getFluidState(state);
    }

    BlockState withWater(FluidState water, Type type)
    {
        return withWater(water, type, 1);
    }

    BlockState withWater(FluidState water, Type type, int layers)
    {
        return FLUID.canContain(water.getType())
            ? defaultBlockState().setValue(FLUID, FLUID.keyFor(water.getType()))
                .setValue(TYPE, type).setValue(LAYERS, layers) : null;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
        LevelAccessor level, BlockPos pos, BlockPos neighborPos)
    {
        final FluidState fluid = state.getFluidState();
        if (!fluid.isEmpty()) level.scheduleTick(pos, fluid.getType(), fluid.getType().getTickDelay(level));
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        if (!stack.is(ItemTags.SHOVELS)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide)
        {
            final int layers = state.getValue(LAYERS);
            if (!player.isCreative())
            {
                dropResources(state, level, pos, null, player, stack);
                stack.hurtAndBreak(1, player, Player.getSlotForHand(hand));
            }
            if (layers > 1)
            {
                level.setBlockAndUpdate(pos, state.setValue(LAYERS, layers - 1));
            }
            else
            {
                level.setBlockAndUpdate(pos, state.getFluidState().createLegacyBlock());
            }
            level.playSound(null, pos, SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 0.8f, 1.0f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, BlockEntity blockEntity, ItemStack tool)
    {
        if (!player.isCreative())
        {
            for (int i = 0; i < state.getValue(LAYERS); i++)
            {
                dropResources(state, level, pos, blockEntity, player, tool);
            }
        }
        // Breaking the mud with a non-shovel must still leave the pond floor covered in water.
        level.setBlockAndUpdate(pos, state.getFluidState().createLegacyBlock());
    }
}
