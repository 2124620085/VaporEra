package com.vaporeora.vaporeoramod.content.sawmill;

import com.vaporeora.vaporeoramod.registry.ModBlocks;
import com.vaporeora.vaporeoramod.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;

final class SawmillResidue
{
    static void scatter(ServerLevel level, BlockPos origin, ItemStack residue)
    {
        if (residue.isEmpty()) return;
        SawmillPileBlock pile = residue.is(ModItems.WOOD_CHIPS.get()) ? ModBlocks.WOOD_CHIPS_PILE.get()
            : residue.is(ModItems.STONE_POWDER.get()) || residue.is(StonePowderPileBlockEntity.fluxItem())
                ? ModBlocks.STONE_POWDER_PILE.get() : null;
        if (pile != null)
        {
            List<BlockPos> candidates = new ArrayList<>(27);
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, -1, -1), origin.offset(1, 1, 1)))
            {
                if (level.isInWorldBounds(pos) && level.hasChunkAt(pos)) candidates.add(pos.immutable());
            }
            while (!candidates.isEmpty() && !residue.isEmpty())
            {
                BlockPos pos = candidates.remove(level.random.nextInt(candidates.size()));
                if (pile.add(level, pos, residue)) residue.shrink(1);
            }
        }
        if (!residue.isEmpty()) Block.popResource(level, origin.above(2), residue);
    }

    private SawmillResidue() {}
}
