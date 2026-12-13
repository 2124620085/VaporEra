package com.vaporeora.vaporeoramod.content.agriculture.pond;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class PondFishRoeItem extends Item
{
    private final PondFishSpecies species;

    public PondFishRoeItem(PondFishSpecies species, Properties properties)
    {
        super(properties);
        this.species = species;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        final var level = context.getLevel();
        final var player = context.getPlayer();
        final var roe = ModBlocks.POND_ROE.get();
        final BlockPos clicked = context.getClickedPos();
        final BlockPos pos = level.getBlockState(clicked).is(roe) ? clicked : clicked.relative(context.getClickedFace());
        final BlockState state = level.getBlockState(pos);
        if (player == null || !level.mayInteract(player, pos)
            || !player.mayUseItemAt(pos, context.getClickedFace(), context.getItemInHand())) return InteractionResult.FAIL;
        final BlockState next;
        if (state.is(roe))
        {
            if (state.getValue(PondRoeBlock.SPECIES) != species || state.getValue(PondRoeBlock.EGGS) >= 4)
                return InteractionResult.FAIL;
            next = state.cycle(PondRoeBlock.EGGS);
        }
        else
        {
            final var fluid = state.getFluidState();
            if (!(state.getBlock() instanceof LiquidBlock) || !fluid.isSource()
                || PondScan.water(fluid) != species.water() || !roe.getFluidProperty().canContain(fluid.getType()))
                return InteractionResult.FAIL;
            next = roe.placeIn(fluid, species);
        }
        if (!level.isClientSide)
        {
            if (!level.setBlockAndUpdate(pos, next)) return InteractionResult.FAIL;
            if (!player.isCreative()) context.getItemInHand().shrink(1);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public Component getName(ItemStack stack)
    {
        return Component.translatable("item.vaporeora.fish_roe", species.displayName());
    }
}
