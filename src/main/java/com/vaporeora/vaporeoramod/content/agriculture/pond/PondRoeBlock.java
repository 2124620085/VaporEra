package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.mojang.serialization.MapCodec;
import net.dries007.tfc.common.fluids.FluidProperty;
import net.dries007.tfc.common.fluids.IFluidLoggable;
import net.dries007.tfc.common.fluids.TFCFluids;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;
import java.util.stream.Stream;

public final class PondRoeBlock extends Block implements IFluidLoggable
{
    static final EnumProperty<PondFishSpecies> SPECIES = EnumProperty.create("species", PondFishSpecies.class);
    static final IntegerProperty EGGS = IntegerProperty.create("eggs", 1, 4);
    private static final FluidProperty FLUID = FluidProperty.create("fluid",
        Stream.of(Fluids.EMPTY, Fluids.WATER, TFCFluids.RIVER_WATER.getId(), TFCFluids.SALT_WATER));
    private static final MapCodec<PondRoeBlock> CODEC = simpleCodec(PondRoeBlock::new);

    public PondRoeBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FLUID, FLUID.keyFor(Fluids.EMPTY)).setValue(EGGS, 1));
    }

    @Override
    protected MapCodec<PondRoeBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SPECIES, EGGS, FLUID);
    }

    @Override
    public FluidProperty getFluidProperty() { return FLUID; }

    @Override
    public FluidState getFluidState(BlockState state) { return IFluidLoggable.super.getFluidState(state); }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
        LevelAccessor level, BlockPos pos, BlockPos neighborPos)
    {
        final var fluid = state.getFluidState();
        if (!fluid.isEmpty()) level.scheduleTick(pos, fluid.getType(), fluid.getType().getTickDelay(level));
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return box(2, 0, 2, 14, 5, 14);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params)
    {
        return List.of(new ItemStack(state.getValue(SPECIES).roe(), state.getValue(EGGS)));
    }

    BlockState placeIn(FluidState fluid, PondFishSpecies species)
    {
        return defaultBlockState().setValue(SPECIES, species).setValue(FLUID, FLUID.keyFor(fluid.getType()));
    }

    static BlockState remove(BlockState state, int amount)
    {
        final int remaining = state.getValue(EGGS) - amount;
        return remaining == 0 ? state.getFluidState().createLegacyBlock() : state.setValue(EGGS, remaining);
    }
}
