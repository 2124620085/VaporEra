package com.vaporeora.vaporeoramod.content.smoke;

import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;

import com.vaporeora.vaporeoramod.recipe.DustKind;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Large dust storage can. It is not part of the pipe network: place it next to
 * a settling chamber and the chamber's dust is pulled in automatically.
 *
 * The can is intentionally only storage. Splitting the mixed dust into useful
 * metal-bearing fractions is the job of a future separation line.
 */
public class AshCanBlock extends BaseEntityBlock
{
    public static final MapCodec<AshCanBlock> CODEC = simpleCodec(AshCanBlock::new);

    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 15, 14);

    public AshCanBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<AshCanBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new AshCanBlockEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type)
    {
        if (level.isClientSide)
        {
            return null;
        }
        return (tickLevel, pos, tickState, blockEntity) ->
        {
            if (blockEntity instanceof AshCanBlockEntity can)
            {
                can.serverTick();
            }
        };
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (level.isClientSide)
        {
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof AshCanBlockEntity can))
        {
            return InteractionResult.PASS;
        }

        if (!player.isShiftKeyDown())
        {
            player.displayClientMessage(can.getStatus(), true);
            return InteractionResult.CONSUME;
        }

        if (can.isEmpty())
        {
            player.displayClientMessage(Component.translatable("message.vaporeora.ash_can.no_dust"), true);
            return InteractionResult.CONSUME;
        }

        final int arsenic = can.getDust(DustKind.ARSENIC);
        final int zinc = can.getDust(DustKind.ZINC);
        final int iron = can.getDust(DustKind.IRON);

        DustCleaning.apply(player, arsenic, zinc, iron);

        final ItemStack stack = can.createDustStack();
        if (!player.getInventory().add(stack))
        {
            player.drop(stack, false);
        }
        player.displayClientMessage(Component.translatable(
            "message.vaporeora.ash_can.extracted", arsenic, zinc, iron), true);
        return InteractionResult.CONSUME;
    }
}
