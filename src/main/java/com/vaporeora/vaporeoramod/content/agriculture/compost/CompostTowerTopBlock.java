package com.vaporeora.vaporeoramod.content.agriculture.compost;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Retains the original registry ID for saved vertical power ports. */
public final class CompostTowerTopBlock extends CompostTowerPartBlock implements EntityBlock
{
    public static final MapCodec<CompostTowerTopBlock> CODEC = simpleCodec(CompostTowerTopBlock::new);

    public CompostTowerTopBlock(Properties properties)
    {
        super(properties);
    }

    @Override
    protected MapCodec<CompostTowerTopBlock> codec()
    {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state)
    {
        return new CompostTowerPowerPort(pos, state);
    }

}
