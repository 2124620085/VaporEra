package com.vaporeora.vaporeoramod.content.animal.environment;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

public final class AnimalWaterTroughBlock extends Block
{
    public static final IntegerProperty CONTENTS = IntegerProperty.create("contents", 0, 2);
    private static final int ICE_DURATION = 4800;
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 8, 16);
    private static final MapCodec<AnimalWaterTroughBlock> CODEC = simpleCodec(AnimalWaterTroughBlock::new);
    private static final TagKey<Item> ICE = ItemTags.create(ResourceLocation.fromNamespaceAndPath("vaporeora", "animal_trough_ice"));

    public AnimalWaterTroughBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CONTENTS, 0));
    }

    @Override
    protected MapCodec<AnimalWaterTroughBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(CONTENTS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        final int contents = state.getValue(CONTENTS);
        if (stack.is(Items.WATER_BUCKET) && contents == 0)
        {
            if (!level.isClientSide())
            {
                level.setBlockAndUpdate(pos, state.setValue(CONTENTS, 1));
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.BUCKET)));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (stack.is(Items.BUCKET) && contents == 1)
        {
            if (!level.isClientSide())
            {
                level.setBlockAndUpdate(pos, state.setValue(CONTENTS, 0));
                player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, new ItemStack(Items.WATER_BUCKET)));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (contents != 2 && AnimalHeat.isWoodenBucket(stack))
        {
            final FluidTank tank = new FluidTank(1000, AnimalHeat::isFreshWater);
            if (contents == 1) tank.setFluid(new FluidStack(Fluids.WATER, 1000));
            final var result = contents == 0 ? FluidUtil.tryEmptyContainer(stack, tank, 1000, null, true)
                : FluidUtil.tryFillContainer(stack, tank, 1000, null, true);
            if (result.isSuccess() && tank.getFluidAmount() == (contents == 0 ? 1000 : 0))
            {
                if (!level.isClientSide())
                {
                    level.setBlockAndUpdate(pos, state.setValue(CONTENTS, 1 - contents));
                    player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, result.getResult()));
                }
                return ItemInteractionResult.sidedSuccess(level.isClientSide());
            }
        }
        final boolean ice = stack.is(ICE);
        if (ice && isChilled(state))
        {
            if (!level.isClientSide())
            {
                if (contents == 1)
                {
                    stack.consume(1, player);
                    level.setBlockAndUpdate(pos, state.setValue(CONTENTS, 2));
                    level.scheduleTick(pos, this, ICE_DURATION);
                }
                else
                {
                    player.displayClientMessage(Component.translatable(contents == 0
                        ? "vaporeora.animal_environment.trough_fill_first" : "vaporeora.animal_environment.trough_already_chilled"), true);
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (state.getValue(CONTENTS) == 2) level.setBlockAndUpdate(pos, state.setValue(CONTENTS, 1));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston)
    {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!level.isClientSide() && state.getValue(CONTENTS) == 2 && !oldState.is(this))
            level.scheduleTick(pos, this, ICE_DURATION);
    }

    static boolean isChilled(BlockState state)
    {
        return state.is(com.vaporeora.vaporeoramod.registry.ModBlocks.ANIMAL_COLD_TROUGH.get());
    }

    static float cooling(BlockState state)
    {
        if (state.getBlock() instanceof AnimalWaterTroughBlock)
            return switch (state.getValue(CONTENTS))
            {
                case 2 -> 6;
                case 1 -> 3;
                default -> 0;
            };
        return 0;
    }
}
