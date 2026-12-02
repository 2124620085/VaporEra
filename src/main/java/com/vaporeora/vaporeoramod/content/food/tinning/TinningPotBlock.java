package com.vaporeora.vaporeoramod.content.food.tinning;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The tinning pot. It is a small open ceramic pot with no GUI:
 * <ul>
 *     <li>tin ingots: insert up to four at once;</li>
 *     <li>can body: consume 10 mB of molten tin and return a hot tinned can;</li>
 *     <li>brush + tinned can in the off hand: start wiping;</li>
 *     <li>empty hand: print the tin/temperature status.</li>
 * </ul>
 */
public class TinningPotBlock extends BaseEntityBlock
{
    public static final MapCodec<TinningPotBlock> CODEC = simpleCodec(TinningPotBlock::new);
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 6, 13);

    public TinningPotBlock(BlockBehaviour.Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<TinningPotBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context)
    {
        return SHAPE;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new TinningPotBlockEntity(pos, state);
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
            if (blockEntity instanceof TinningPotBlockEntity pot)
            {
                TinningPotBlockEntity.serverTick(pot);
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!(level.getBlockEntity(pos) instanceof TinningPotBlockEntity pot))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // Wiping uses the vanilla brush animation. Both sides must start using
        // the item so the client shows the brush motion immediately; only the
        // server owns the 32-tick timer in the block entity.
        if (stack.is(Items.BRUSH) && player.getOffhandItem().is(ModItems.TINNED_CAN.get()))
        {
            player.startUsingItem(hand);
            if (!level.isClientSide)
            {
                pot.startWiping(player);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide)
        {
            if (pot.isTinIngot(stack))
            {
                pot.insertTin(stack, player);
            }
            else if (stack.is(ModItems.CAN_BODY.get()))
            {
                pot.tinCan(stack, player);
            }
            else
            {
                pot.showStatus(player);
            }
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hitResult)
    {
        if (level.getBlockEntity(pos) instanceof TinningPotBlockEntity pot)
        {
            if (!level.isClientSide)
            {
                pot.showStatus(player);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        return InteractionResult.PASS;
    }
}
