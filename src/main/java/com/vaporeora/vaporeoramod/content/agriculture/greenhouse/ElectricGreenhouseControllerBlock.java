package com.vaporeora.vaporeoramod.content.agriculture.greenhouse;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Advanced greenhouse controller. It uses the same sealed Firmalife shell as
 * the normal controller but replaces manual heating/cooling with a constant
 * automatic temperature and FE-powered bonuses.
 *
 * <p>Shift-right-click does not toggle a mode; there is nothing to control.</p>
 */
public class ElectricGreenhouseControllerBlock extends GreenhouseControllerBlock
{
    public static final MapCodec<ElectricGreenhouseControllerBlock> CODEC =
        simpleCodec(ElectricGreenhouseControllerBlock::new);

    public ElectricGreenhouseControllerBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec()
    {
        return CODEC;
    }

    @Override
    public boolean isElectric()
    {
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GreenhouseControllerBlockEntity controller)
        {
            controller.scanNowAndReport(player);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult)
    {
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof GreenhouseControllerBlockEntity controller)
        {
            controller.scanNowAndReport(player);
            return ItemInteractionResult.sidedSuccess(false);
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
}
