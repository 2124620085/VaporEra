package com.vaporeora.vaporeoramod.content.smoke;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.recipe.DustKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * In-line settling chamber for the exhaust network.
 *
 * It connects like a pipe on all six faces but is a bulky box, so the player
 * has to plan one into the run instead of treating the flue as a straight line
 * of pipes. The chamber is the required middle link of a valid exhaust network
 * and will be where flue dust accumulates.
 */
public class SmokeDustChamberBlock extends BaseEntityBlock
{
    public static final MapCodec<SmokeDustChamberBlock> CODEC = simpleCodec(SmokeDustChamberBlock::new);

    private static final VoxelShape CORE_SHAPE = Block.box(2, 2, 2, 14, 14, 14);
    private static final VoxelShape[] SHAPES = SmokeConnections.buildShapes(CORE_SHAPE);

    public SmokeDustChamberBlock(Properties properties)
    {
        super(properties);
        registerDefaultState(stateDefinition.any()
            .setValue(SmokeConnections.DOWN, false)
            .setValue(SmokeConnections.UP, false)
            .setValue(SmokeConnections.NORTH, false)
            .setValue(SmokeConnections.SOUTH, false)
            .setValue(SmokeConnections.WEST, false)
            .setValue(SmokeConnections.EAST, false));
    }

    @Override
    public MapCodec<SmokeDustChamberBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder)
    {
        builder.add(SmokeConnections.DOWN, SmokeConnections.UP, SmokeConnections.NORTH,
            SmokeConnections.SOUTH, SmokeConnections.WEST, SmokeConnections.EAST);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context)
    {
        return SmokeConnections.withConnections(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighbourPos)
    {
        return SmokeConnections.update(state, direction, neighbourState);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[SmokeConnections.mask(state)];
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPES[SmokeConnections.mask(state)];
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new SmokeDustChamberBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (level.isClientSide)
        {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof SmokeDustChamberBlockEntity chamber))
        {
            return InteractionResult.PASS;
        }

        // Plain right-click is a safe status read. Sneak-right-click empties the
        // chamber into one NBT dust item and releases its cleaning hazard.
        if (!player.isShiftKeyDown())
        {
            player.displayClientMessage(chamber.getStatus(), true);
            return InteractionResult.CONSUME;
        }

        if (chamber.isEmpty())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.smoke_dust_chamber.no_dust"), true);
            return InteractionResult.CONSUME;
        }

        final int arsenic = chamber.getDust(DustKind.ARSENIC);
        final int zinc = chamber.getDust(DustKind.ZINC);
        final int iron = chamber.getDust(DustKind.IRON);

        DustCleaning.apply(player, arsenic, zinc, iron);

        final ItemStack stack = chamber.createDustStack();
        if (!player.getInventory().add(stack))
        {
            player.drop(stack, false);
        }
        player.displayClientMessage(Component.translatable(
            "message.vaporeora.smoke_dust_chamber.extracted", arsenic, zinc, iron), true);
        return InteractionResult.CONSUME;
    }

}
