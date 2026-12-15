package com.vaporeora.vaporeoramod.content;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class FurnaceExtensionBlock extends Block
{
    private static final IntegerProperty X_OFFSET = IntegerProperty.create("x_offset", 0, 4);
    private static final IntegerProperty Y_OFFSET = IntegerProperty.create("y_offset", 0, 3);
    private static final IntegerProperty Z_OFFSET = IntegerProperty.create("z_offset", 0, 4);

    public FurnaceExtensionBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(X_OFFSET, 2).setValue(Y_OFFSET, 0).setValue(Z_OFFSET, 2));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(X_OFFSET, Y_OFFSET, Z_OFFSET);
    }

    static BlockState stateFor(BlockPos offset)
    {
        return ModBlocks.FURNACE_EXTENSION.get().defaultBlockState()
            .setValue(X_OFFSET, offset.getX() + 2)
            .setValue(Y_OFFSET, offset.getY())
            .setValue(Z_OFFSET, offset.getZ() + 2);
    }

    private static BlockPos corePos(BlockState state, BlockPos pos)
    {
        return pos.offset(2 - state.getValue(X_OFFSET), -state.getValue(Y_OFFSET), 2 - state.getValue(Z_OFFSET));
    }

    static boolean belongsTo(BlockState state, BlockPos pos, BlockPos core)
    {
        return state.is(ModBlocks.FURNACE_EXTENSION.get()) && corePos(state, pos).equals(core);
    }

    @Override
    public boolean isLadder(BlockState state, net.minecraft.world.level.LevelReader level, BlockPos pos,
                            net.minecraft.world.entity.LivingEntity entity)
    {
        BlockPos core = corePos(state, pos);
        if (!level.hasChunkAt(core)) return false;
        BlockState controller = level.getBlockState(core);
        if (FurnaceFootprint.of(controller) != FurnaceFootprint.SMELTING) return false;
        Direction side = controller.getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise();
        return core.relative(side).above(state.getValue(Y_OFFSET)).equals(pos) && state.getValue(Y_OFFSET) < 4;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        BlockPos core = corePos(state, pos);
        BlockState coreState = level.getBlockState(core);
        FurnaceFootprint footprint = FurnaceFootprint.of(coreState);
        return footprint == null ? Shapes.empty()
            : footprint.shape(pos.subtract(core), coreState.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return getShape(state, level, pos, context);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit)
    {
        return openMenu(state, level, pos, player)
            ? ItemInteractionResult.sidedSuccess(level.isClientSide)
            : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        return openMenu(state, level, pos, player)
            ? InteractionResult.sidedSuccess(level.isClientSide) : InteractionResult.PASS;
    }

    private boolean openMenu(BlockState state, Level level, BlockPos pos, Player player)
    {
        if (!(level.getBlockEntity(corePos(state, pos)) instanceof MenuProvider menu)) return false;
        if (!level.isClientSide) player.openMenu(menu);
        return true;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player)
    {
        BlockPos core = corePos(state, pos);
        if (!level.isClientSide && FurnaceFootprint.of(level.getBlockState(core)) != null)
        {
            level.destroyBlock(core, !player.isCreative(), player);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random)
    {
        BlockPos core = corePos(state, pos);
        if (!level.hasChunkAt(core)) return;
        FurnaceFootprint footprint = FurnaceFootprint.of(level.getBlockState(core));
        if (footprint == null || !footprint.contains(pos.subtract(core)))
        {
            level.removeBlock(pos, false);
        }
    }
}
