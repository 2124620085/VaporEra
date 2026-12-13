package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.registry.ModBlockEntities;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.dries007.tfc.common.items.Powder;
import net.dries007.tfc.common.items.TFCItems;
import net.dries007.tfc.common.items.Food;
import net.dries007.tfc.util.data.Fertilizer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

public final class AlgaePondControllerBlock extends BaseEntityBlock
{
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final MapCodec<AlgaePondControllerBlock> CODEC = simpleCodec(AlgaePondControllerBlock::new);

    public AlgaePondControllerBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<AlgaePondControllerBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation)
    {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror)
    {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AlgaePondControllerBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        return level.isClientSide ? null : createTickerHelper(type, ModBlockEntities.ALGAE_POND_CONTROLLER.get(),
            (tickLevel, pos, tickState, pond) -> pond.serverTick());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
        Player player, InteractionHand hand, BlockHitResult hit)
    {
        final PondFishSpecies fish = PondFishSpecies.fromItem(stack);
        final boolean feed = stack.is(ModItems.FISH_FEED.get());
        final boolean starter = stack.is(ModItems.ALGAE_STARTER.get());
        final boolean edible = stack.is(TFCItems.FOOD.get(Food.FRESH_SEAWEED).get());
        final boolean ash = stack.is(TFCItems.POWDERS.get(Powder.WOOD_ASH).get());
        final PondTreatment.Input treatment = AlgaePondControllerBlockEntity.treatmentItem(stack);
        final Fertilizer fertilizer = Fertilizer.get(stack);
        final boolean bucket = stack.getItem() instanceof BucketItem;
        if (fish == null && !feed && !starter && !edible && !ash && treatment == null && fertilizer == null
            && !bucket && FluidUtil.getFluidHandler(stack).isEmpty())
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (!level.isClientSide && level.getBlockEntity(pos) instanceof AlgaePondControllerBlockEntity pond)
        {
            if (fish != null) pond.stockFish(player, hand, stack, fish);
            else if (feed) pond.feedFish(player, stack);
            else if (ash) pond.applyWoodAsh(player, stack);
            else if (starter || edible) pond.seed(player, stack, edible);
            else if (treatment != null) pond.treat(player, hand, stack, treatment);
            else if (fertilizer != null) pond.fertilize(player, stack, fertilizer);
            else if (!pond.collectAlgaeLiquor(player, hand, stack) && bucket) pond.refill(player, hand, stack);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof AlgaePondControllerBlockEntity pond)
        {
            if (player.isShiftKeyDown()) pond.requestStop(player);
            else server.openMenu(new SimpleMenuProvider((id, inventory, viewer) -> new AlgaePondMenu(id, inventory, pond),
                Component.translatable("block.vaporeora.algae_pond_controller")));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
