package com.vaporeora.vaporeoramod.content.fuel;

import com.mojang.serialization.MapCodec;
import com.vaporeora.vaporeoramod.content.tool.PoweredToolHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;
import org.jetbrains.annotations.Nullable;

/**
 * No-GUI wood-tar filling station. It only fills one powered tool at a time:
 * right-click with a tool to insert it, right-click with a tar container to
 * add fuel, sneak-right-click empty-handed to take the tool back.
 */
public class OilFillerBlock extends BaseEntityBlock
{
    public static final MapCodec<OilFillerBlock> CODEC = simpleCodec(OilFillerBlock::new);

    public OilFillerBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    public MapCodec<OilFillerBlock> codec()
    {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state)
    {
        return RenderShape.MODEL;
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new OilFillerBlockEntity(pos, state);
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
            if (blockEntity instanceof OilFillerBlockEntity filler)
            {
                filler.serverTick();
            }
        };
    }

    @Override
    protected ItemInteractionResult useItemOn(
        ItemStack stack,
        BlockState state,
        Level level,
        BlockPos pos,
        Player player,
        InteractionHand hand,
        BlockHitResult hit
    )
    {
        if (!(level.getBlockEntity(pos) instanceof OilFillerBlockEntity filler))
        {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (PoweredToolHelper.isPoweredTool(stack))
        {
            if (!level.isClientSide)
            {
                filler.tryInsertTool(player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }

        if (!level.isClientSide && FluidUtil.interactWithFluidHandler(player, hand, filler.getTank()))
        {
            player.displayClientMessage(filler.getStatus(), true);
            return ItemInteractionResult.sidedSuccess(false);
        }

        if (!level.isClientSide)
        {
            player.displayClientMessage(filler.getStatus(), true);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit)
    {
        if (!(level.getBlockEntity(pos) instanceof OilFillerBlockEntity filler))
        {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide)
        {
            if (player.isShiftKeyDown())
            {
                if (!filler.tryExtractTool(player))
                {
                    player.displayClientMessage(filler.getStatus(), true);
                }
            }
            else
            {
                player.displayClientMessage(filler.getStatus(), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
