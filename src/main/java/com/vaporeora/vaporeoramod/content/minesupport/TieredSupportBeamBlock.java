package com.vaporeora.vaporeoramod.content.minesupport;

import net.dries007.tfc.common.blocks.EntityBlockExtension;
import net.dries007.tfc.common.blocks.ExtendedProperties;
import net.dries007.tfc.common.blocks.wood.HorizontalSupportBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A horizontal support beam that carries the actual load / failure logic.
 *
 * <p>The block itself only identifies its tier and whether it is broken. The
 * {@link MineSupportHelper} owns the span, load and collapse calculations, and
 * {@link TieredSupportBeamBlockEntity} receives the server tick.</p>
 */
public class TieredSupportBeamBlock extends HorizontalSupportBlock implements EntityBlockExtension
{
    private final MineSupportTier tier;
    private final boolean broken;

    public TieredSupportBeamBlock(ExtendedProperties properties, MineSupportTier tier, boolean broken)
    {
        super(properties);
        this.tier = tier;
        this.broken = broken;
    }

    public MineSupportTier getTier()
    {
        return tier;
    }

    public boolean isBroken()
    {
        return broken;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (broken && !stack.isEmpty() && MineSupportHelper.isRepairItem(stack, tier))
        {
            if (!level.isClientSide())
            {
                MineSupportHelper.repairSpan(level, pos, player, stack);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide())
        {
            MineSupportHelper.sendStatus(level, pos, player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
