package com.vaporeora.vaporeoramod.content.sawmill;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.stream.IntStream;

public class SawmillPileBlock extends Block implements EntityBlock
{
    static final int MAX_LAYERS = 8;
    static final IntegerProperty LAYERS = BlockStateProperties.LAYERS;
    private static final VoxelShape[] SHAPES = IntStream.rangeClosed(1, MAX_LAYERS)
        .mapToObj(layers -> box(0, 0, 0, 16, 2 * layers, 16)).toArray(VoxelShape[]::new);

    public SawmillPileBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(LAYERS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[state.getValue(LAYERS) - 1];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        int layers = state.getValue(LAYERS);
        return layers == 1 ? Shapes.empty() : SHAPES[layers - 2];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos)
    {
        BlockPos support = pos.below();
        BlockState below = level.getBlockState(support);
        return !(below.getBlock() instanceof SawmillPileBlock) && below.isFaceSturdy(level, support, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
        BlockPos pos, BlockPos neighborPos)
    {
        if (side == Direction.DOWN && !canSurvive(state, level, pos))
        {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return state.is(ModBlocks.STONE_POWDER_PILE.get()) ? new StonePowderPileBlockEntity(pos, state) : null;
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params)
    {
        if (state.is(ModBlocks.WOOD_CHIPS_PILE.get()))
        {
            return List.of(new ItemStack(ModItems.WOOD_CHIPS.get(), state.getValue(LAYERS)));
        }
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof StonePowderPileBlockEntity pile
            ? pile.contents() : List.of();
    }

    boolean add(ServerLevel level, BlockPos pos, ItemStack item)
    {
        BlockState state = level.getBlockState(pos);
        boolean existing = state.is(this);
        if (!existing && !state.isAir()) return false;
        int layers = existing ? state.getValue(LAYERS) : 0;
        if (layers >= MAX_LAYERS || !canSurvive(defaultBlockState(), level, pos)) return false;

        boolean stone = this == ModBlocks.STONE_POWDER_PILE.get();
        if (stone && existing && (!(level.getBlockEntity(pos) instanceof StonePowderPileBlockEntity pile) || pile.size() != layers))
        {
            return false;
        }
        if (!level.setBlock(pos, defaultBlockState().setValue(LAYERS, layers + 1), UPDATE_ALL)) return false;
        if (!stone) return true;
        if (level.getBlockEntity(pos) instanceof StonePowderPileBlockEntity pile && pile.add(item)) return true;
        level.setBlock(pos, state, UPDATE_ALL);
        return false;
    }
}
