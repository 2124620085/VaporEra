package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.content.qol.fishing.FishingNetItem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Locale;

public final class AlgaeMatBlock extends Block
{
    public enum Type implements StringRepresentable
    {
        FRESH, MARINE, EDIBLE, STARVED_P, STARVED_K, RICH_P, RICH_K, HARMFUL;

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<Type> TYPE = EnumProperty.create("type", Type.class);
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 1, 4);
    private static final MapCodec<AlgaeMatBlock> CODEC = simpleCodec(AlgaeMatBlock::new);

    public AlgaeMatBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TYPE, Type.FRESH).setValue(LAYERS, 1));
    }

    @Override
    protected MapCodec<AlgaeMatBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(TYPE, LAYERS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        final int height = 1 + state.getValue(LAYERS);
        return box(1, 0, 1, 15, height, 15);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        final var fluid = level.getFluidState(pos.below());
        final PondScan.Water water = PondScan.water(fluid);
        return fluid.isSource() && switch (state.getValue(TYPE))
        {
            case FRESH, STARVED_P, STARVED_K, RICH_P, RICH_K -> water == PondScan.Water.FRESH;
            case MARINE -> water == PondScan.Water.SALT;
            case EDIBLE, HARMFUL -> water == PondScan.Water.FRESH || water == PondScan.Water.SALT;
        };
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
        LevelAccessor level, BlockPos pos, BlockPos neighborPos)
    {
        // Preserve the crop if water freezes or is temporarily removed.
        return state;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        return stack.getItem() instanceof FishingNetItem ? ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    static boolean removeLayer(Level level, BlockPos pos, BlockState state)
    {
        int layers = state.getValue(LAYERS);
        return level.setBlockAndUpdate(pos, layers == 1 ? Blocks.AIR.defaultBlockState() : state.setValue(LAYERS, layers - 1));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!level.isClientSide && removeLayer(level, pos, state) && !player.isCreative())
        {
            dropResources(state, level, pos, null, player, player.getMainHandItem());
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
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
    }
}
